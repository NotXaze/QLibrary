package com.example.qlibrary.util

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import com.example.qlibrary.data.repository.BookRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

data class DiscoveredPeer(
    val serviceName: String,
    val displayName: String,
    val host: String,
    val port: Int
)

data class WifiSyncState(
    val isRunning: Boolean = false,
    val isSyncing: Boolean = false,
    val localServiceName: String? = null,
    val discoveredPeers: List<DiscoveredPeer> = emptyList(),
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

/**
 * Simple length-prefixed UTF-8 TCP protocol for two-way CSV exchange.
 */
object WifiSyncProtocol {
    const val MAGIC = "QLIBSYNC1"
    const val STATUS_OK = "OK"
    const val MAX_PAYLOAD_BYTES = 20 * 1024 * 1024 // 20 MB safety limit

    fun writeRequest(out: DataOutputStream, csvUtf8: String) {
        out.writeUTF(MAGIC)
        writePayload(out, csvUtf8)
        out.flush()
    }

    fun readRequest(input: DataInputStream): String {
        val magic = input.readUTF()
        if (magic != MAGIC) {
            throw IOException("Protocole de synchronisation incompatible.")
        }
        return readPayload(input)
    }

    fun writeResponse(out: DataOutputStream, csvUtf8: String) {
        out.writeUTF(STATUS_OK)
        writePayload(out, csvUtf8)
        out.flush()
    }

    fun readResponse(input: DataInputStream): String {
        val status = input.readUTF()
        if (status != STATUS_OK) {
            throw IOException("L'appareil distant a refusé la synchronisation.")
        }
        return readPayload(input)
    }

    private fun writePayload(out: DataOutputStream, text: String) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        if (bytes.size > MAX_PAYLOAD_BYTES) {
            throw IOException("Bibliothèque trop volumineuse pour le transfert.")
        }
        out.writeInt(bytes.size)
        out.write(bytes)
    }

    private fun readPayload(input: DataInputStream): String {
        val length = input.readInt()
        if (length < 0 || length > MAX_PAYLOAD_BYTES) {
            throw IOException("Taille de données invalide ($length octets).")
        }
        val bytes = ByteArray(length)
        input.readFully(bytes)
        return String(bytes, Charsets.UTF_8)
    }
}

class WifiSyncManager(
    context: Context,
    private val bookRepository: BookRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val nsdManager: NsdManager? =
        context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val rootJob = SupervisorJob()
    private val scope = CoroutineScope(rootJob + ioDispatcher)

    private val _state = MutableStateFlow(WifiSyncState())
    val state: StateFlow<WifiSyncState> = _state.asStateFlow()

    private val stateLock = Any()
    private val sessionId = AtomicLong(0L)
    private val syncInProgress = AtomicBoolean(false)
    private val activeSockets: MutableSet<Socket> = ConcurrentHashMap.newKeySet()
    private val pendingResolves = ConcurrentLinkedQueue<Pair<Long, NsdServiceInfo>>()
    private val isResolving = AtomicBoolean(false)

    private var sessionJob: Job? = null
    private var serverSocket: ServerSocket? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var registeredServiceName: String? = null
    private var requestedServiceName: String? = null
    private var localPort: Int = -1
    private var isServiceRegistered = false
    private var isDiscovering = false

    companion object {
        private const val SERVICE_TYPE = "_qlibrary._tcp."
        private const val SERVICE_PREFIX = "QLibrary-"
        private const val CONNECT_TIMEOUT_MS = 5_000
        private const val SOCKET_TIMEOUT_MS = 15_000
    }

    fun start() {
        synchronized(stateLock) {
            if (_state.value.isRunning) return
            val manager = nsdManager
            if (manager == null) {
                _state.update {
                    it.copy(
                        isRunning = false,
                        errorMessage = "Service de découverte réseau (NSD) indisponible sur cet appareil."
                    )
                }
                return
            }

            val currentSession = sessionId.incrementAndGet()
            try {
                val socket = ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(0))
                }
                serverSocket = socket
                val port = socket.localPort
                localPort = port

                val childJob = SupervisorJob(rootJob)
                sessionJob = childJob
                val sessionScope = CoroutineScope(childJob + ioDispatcher)

                _state.update {
                    it.copy(
                        isRunning = true,
                        discoveredPeers = emptyList(),
                        errorMessage = null,
                        statusMessage = "Démarrage de la détection Wi-Fi…"
                    )
                }

                sessionScope.launch {
                    listenForIncomingSync(socket, sessionScope, currentSession)
                }

                registerNsdServiceLocked(manager, port, currentSession)
                startNsdDiscoveryLocked(manager, currentSession)
            } catch (e: Exception) {
                stopLocked()
                _state.update {
                    it.copy(
                        isRunning = false,
                        errorMessage = "Impossible de démarrer la synchro Wi-Fi : ${e.message ?: "erreur inconnue"}"
                    )
                }
            }
        }
    }

    fun stop() {
        synchronized(stateLock) {
            stopLocked()
        }
    }

    private fun stopLocked() {
        // Invalidate any in-flight NSD callbacks from the stopping session
        sessionId.incrementAndGet()

        val socketToClose = serverSocket
        serverSocket = null
        runCatching { socketToClose?.close() }

        activeSockets.forEach { sock ->
            runCatching { sock.close() }
        }
        activeSockets.clear()

        sessionJob?.cancel()
        sessionJob = null

        pendingResolves.clear()
        isResolving.set(false)

        val manager = nsdManager
        val currentDiscoveryListener = discoveryListener
        if (manager != null && isDiscovering && currentDiscoveryListener != null) {
            runCatching { manager.stopServiceDiscovery(currentDiscoveryListener) }
        }
        isDiscovering = false
        discoveryListener = null

        val currentRegistrationListener = registrationListener
        if (manager != null && isServiceRegistered && currentRegistrationListener != null) {
            runCatching { manager.unregisterService(currentRegistrationListener) }
        }
        isServiceRegistered = false
        registrationListener = null
        registeredServiceName = null
        requestedServiceName = null
        localPort = -1
        syncInProgress.set(false)

        _state.update {
            WifiSyncState(
                isRunning = false,
                statusMessage = null,
                errorMessage = null
            )
        }
    }

    fun syncWithPeer(peer: DiscoveredPeer) {
        if (peer.host.isBlank() || peer.port !in 1..65535) {
            _state.update {
                it.copy(errorMessage = "Adresse distante invalide pour ${peer.displayName}.")
            }
            return
        }
        if (!syncInProgress.compareAndSet(false, true)) return

        val parentJob = synchronized(stateLock) { sessionJob }
        val targetScope = if (parentJob != null && parentJob.isActive) {
            CoroutineScope(parentJob + ioDispatcher)
        } else {
            scope
        }

        targetScope.launch {
            _state.update {
                it.copy(
                    isSyncing = true,
                    errorMessage = null,
                    statusMessage = "Synchronisation avec ${peer.displayName}…"
                )
            }
            try {
                val (localCsv, localCount) = bookRepository.exportLibraryToCsv()

                val remoteCsv = withContext(ioDispatcher) {
                    Socket().use { socket ->
                        activeSockets.add(socket)
                        try {
                            socket.soTimeout = SOCKET_TIMEOUT_MS
                            socket.connect(InetSocketAddress(peer.host, peer.port), CONNECT_TIMEOUT_MS)
                            val out = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
                            val input = DataInputStream(BufferedInputStream(socket.getInputStream()))

                            WifiSyncProtocol.writeRequest(out, localCsv)
                            WifiSyncProtocol.readResponse(input)
                        } finally {
                            activeSockets.remove(socket)
                        }
                    }
                }

                val importResult = bookRepository.importLibraryFromCsv(remoteCsv)
                val summary = buildString {
                    append("Synchro réussie avec ${peer.displayName} : ")
                    append("$localCount envoyé(s), ${importResult.importedCount} ajouté(s)")
                    if (importResult.skippedDuplicatesCount > 0) {
                        append(", ${importResult.skippedDuplicatesCount} déjà présent(s)")
                    }
                    append(".")
                }
                _state.update {
                    it.copy(
                        isSyncing = false,
                        statusMessage = summary
                    )
                }
            } catch (e: CancellationException) {
                _state.update { it.copy(isSyncing = false) }
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isSyncing = false,
                        errorMessage = "Échec de la synchro avec ${peer.displayName} : ${e.message ?: "erreur réseau"}"
                    )
                }
            } finally {
                syncInProgress.set(false)
                _state.update { if (it.isSyncing) it.copy(isSyncing = false) else it }
            }
        }
    }

    fun clearMessages() {
        _state.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    private suspend fun listenForIncomingSync(
        server: ServerSocket,
        sessionScope: CoroutineScope,
        currentSession: Long
    ) {
        try {
            while (sessionScope.isActive && sessionId.get() == currentSession && !server.isClosed) {
                try {
                    val client = server.accept()
                    sessionScope.launch {
                        handleIncomingClient(client, currentSession)
                    }
                } catch (_: IOException) {
                    // Server socket was closed during stop()
                    break
                }
            }
        } finally {
            runCatching { server.close() }
        }
    }

    private suspend fun handleIncomingClient(client: Socket, currentSession: Long) {
        activeSockets.add(client)
        try {
            client.use { socket ->
                socket.soTimeout = SOCKET_TIMEOUT_MS
                val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
                val out = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))

                val incomingCsv = WifiSyncProtocol.readRequest(input)
                val importResult = bookRepository.importLibraryFromCsv(incomingCsv)

                // Re-export after import so the initiator receives the merged library
                val (mergedCsv, _) = bookRepository.exportLibraryToCsv()
                WifiSyncProtocol.writeResponse(out, mergedCsv)

                if (sessionId.get() == currentSession) {
                    _state.update {
                        it.copy(
                            statusMessage = buildString {
                                append("Synchronisation reçue : ${importResult.importedCount} livre(s) ajouté(s)")
                                if (importResult.skippedDuplicatesCount > 0) {
                                    append(", ${importResult.skippedDuplicatesCount} déjà présent(s)")
                                }
                                append(".")
                            }
                        )
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (sessionId.get() == currentSession) {
                _state.update {
                    it.copy(errorMessage = "Erreur lors d'une synchro entrante : ${e.message ?: "inconnue"}")
                }
            }
        } finally {
            activeSockets.remove(client)
            runCatching { client.close() }
        }
    }

    private fun isLocalServiceNameLocked(serviceName: String): Boolean {
        return serviceName == registeredServiceName ||
            (registeredServiceName == null && serviceName == requestedServiceName)
    }

    private fun registerNsdServiceLocked(manager: NsdManager, port: Int, currentSession: Long) {
        val rawModel = Build.MODEL?.replace(Regex("[^a-zA-Z0-9_-]"), "_")?.take(24) ?: "Appareil"
        val desiredName = "$SERVICE_PREFIX$rawModel"
        requestedServiceName = desiredName
        val serviceInfo = NsdServiceInfo().apply {
            serviceName = desiredName
            serviceType = SERVICE_TYPE
            setPort(port)
        }

        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {
                val shouldUnregisterStale = synchronized(stateLock) {
                    if (sessionId.get() != currentSession) {
                        true
                    } else {
                        registeredServiceName = info.serviceName
                        isServiceRegistered = true
                        false
                    }
                }
                if (shouldUnregisterStale) {
                    runCatching { manager.unregisterService(this) }
                    return
                }
                val displayName = info.serviceName.removePrefix(SERVICE_PREFIX)
                _state.update {
                    it.copy(
                        localServiceName = displayName,
                        discoveredPeers = it.discoveredPeers.filterNot { peer ->
                            peer.serviceName == info.serviceName
                        },
                        statusMessage = "Visible sur le Wi-Fi en tant que « $displayName »."
                    )
                }
            }

            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                val isCurrent = synchronized(stateLock) {
                    if (sessionId.get() == currentSession) {
                        isServiceRegistered = false
                        true
                    } else {
                        false
                    }
                }
                if (isCurrent) {
                    _state.update {
                        it.copy(errorMessage = "Échec de l'annonce NSD (code $errorCode).")
                    }
                }
            }

            override fun onServiceUnregistered(arg0: NsdServiceInfo) {
                synchronized(stateLock) {
                    if (sessionId.get() == currentSession) {
                        isServiceRegistered = false
                    }
                }
            }

            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                synchronized(stateLock) {
                    if (sessionId.get() == currentSession) {
                        isServiceRegistered = false
                    }
                }
            }
        }

        registrationListener = listener
        manager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, listener)
    }

    private fun startNsdDiscoveryLocked(manager: NsdManager, currentSession: Long) {
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {
                val shouldStopStale = synchronized(stateLock) {
                    if (sessionId.get() != currentSession) {
                        true
                    } else {
                        isDiscovering = true
                        false
                    }
                }
                if (shouldStopStale) {
                    runCatching { manager.stopServiceDiscovery(this) }
                }
            }

            override fun onServiceFound(service: NsdServiceInfo) {
                if (sessionId.get() != currentSession) return
                if (service.serviceType != SERVICE_TYPE && !service.serviceType.startsWith("_qlibrary._tcp")) {
                    return
                }
                val isSelf = synchronized(stateLock) { isLocalServiceNameLocked(service.serviceName) }
                if (isSelf) return
                enqueueResolve(currentSession, service)
            }

            override fun onServiceLost(service: NsdServiceInfo) {
                if (sessionId.get() != currentSession) return
                _state.update { current ->
                    current.copy(
                        discoveredPeers = current.discoveredPeers.filterNot {
                            it.serviceName == service.serviceName
                        }
                    )
                }
            }

            override fun onDiscoveryStopped(serviceType: String) {
                synchronized(stateLock) {
                    if (sessionId.get() == currentSession) {
                        isDiscovering = false
                    }
                }
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                val isCurrent = synchronized(stateLock) {
                    if (sessionId.get() == currentSession) {
                        isDiscovering = false
                        true
                    } else {
                        false
                    }
                }
                if (isCurrent) {
                    _state.update {
                        it.copy(errorMessage = "Échec de la recherche Wi-Fi (code $errorCode).")
                    }
                }
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                synchronized(stateLock) {
                    if (sessionId.get() == currentSession) {
                        isDiscovering = false
                    }
                }
            }
        }

        discoveryListener = listener
        manager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
    }

    private fun enqueueResolve(currentSession: Long, service: NsdServiceInfo) {
        pendingResolves.offer(currentSession to service)
        drainResolveQueue()
    }

    @Suppress("DEPRECATION")
    private fun drainResolveQueue() {
        val manager = nsdManager ?: return
        if (!isResolving.compareAndSet(false, true)) return

        val next = pendingResolves.poll()
        if (next == null) {
            isResolving.set(false)
            return
        }
        val (entrySession, service) = next
        if (sessionId.get() != entrySession) {
            isResolving.set(false)
            drainResolveQueue()
            return
        }

        val resolveListener = object : NsdManager.ResolveListener {
            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                isResolving.set(false)
                drainResolveQueue()
            }

            override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                try {
                    if (sessionId.get() != entrySession) return
                    val (isSelf, currentPort) = synchronized(stateLock) {
                        isLocalServiceNameLocked(serviceInfo.serviceName) to localPort
                    }
                    if (isSelf) return

                    val host = serviceInfo.host ?: return
                    val hostAddress = host.hostAddress ?: return
                    if (serviceInfo.port !in 1..65535) return
                    if (serviceInfo.port == currentPort && (host.isLoopbackAddress || host.isAnyLocalAddress)) {
                        return
                    }

                    val peer = DiscoveredPeer(
                        serviceName = serviceInfo.serviceName,
                        displayName = serviceInfo.serviceName.removePrefix(SERVICE_PREFIX),
                        host = hostAddress,
                        port = serviceInfo.port
                    )
                    _state.update { current ->
                        val updated = current.discoveredPeers
                            .filterNot { it.serviceName == peer.serviceName } + peer
                        current.copy(discoveredPeers = updated.sortedBy { it.displayName.lowercase() })
                    }
                } finally {
                    isResolving.set(false)
                    drainResolveQueue()
                }
            }
        }

        try {
            manager.resolveService(service, resolveListener)
        } catch (_: Exception) {
            isResolving.set(false)
            drainResolveQueue()
        }
    }
}

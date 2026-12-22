package com.example.qlibrary.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.qlibrary.BuildConfig
import com.example.qlibrary.data.preferences.UserPreferencesRepository
import com.example.qlibrary.data.remote.api.GitHubApiService
import com.example.qlibrary.data.remote.model.GitHubReleaseAsset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.HttpException
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

data class AppUpdateInfo(
    val versionName: String,
    val tagName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long,
    val htmlUrl: String?
)

sealed interface AppUpdateState {
    data object Idle : AppUpdateState

    data class Checking(val isManual: Boolean) : AppUpdateState

    data class UpToDate(
        val currentVersion: String,
        val isManual: Boolean
    ) : AppUpdateState

    data class Available(
        val release: AppUpdateInfo,
        val showDialog: Boolean = true
    ) : AppUpdateState

    data class Downloading(
        val release: AppUpdateInfo,
        val progress: Float?,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val showDialog: Boolean = true
    ) : AppUpdateState

    data class ReadyToInstall(
        val release: AppUpdateInfo,
        val apkFile: File,
        val showDialog: Boolean = true
    ) : AppUpdateState

    data class Error(
        val message: String,
        val isManual: Boolean,
        val release: AppUpdateInfo? = null,
        val showDialog: Boolean = false
    ) : AppUpdateState
}

class AppUpdateManager(
    private val context: Context?,
    private val gitHubApi: GitHubApiService,
    private val downloadClient: OkHttpClient,
    private val preferencesRepository: UserPreferencesRepository,
    private val githubRepo: String = BuildConfig.GITHUB_REPO,
    private val currentVersion: String = BuildConfig.VERSION_NAME,
    private val updatesCacheDirProvider: () -> File = {
        File(requireNotNull(context).cacheDir, UPDATES_DIR_NAME)
    },
    private val clockMillis: () -> Long = System::currentTimeMillis,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    mainDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate
) {
    private val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    private val _state = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val state: StateFlow<AppUpdateState> = _state.asStateFlow()

    fun checkForUpdates(manual: Boolean) {
        val current = _state.value
        if (current is AppUpdateState.Checking || current is AppUpdateState.Downloading) {
            return
        }
        checkJob?.cancel()
        checkJob = scope.launch {
            performUpdateCheck(manual)
        }
    }

    internal suspend fun performUpdateCheck(manual: Boolean) {
        if (!manual) {
            val lastCheck = runCatching {
                preferencesRepository.userPreferences.first().lastUpdateCheckMillis
            }.getOrDefault(0L)
            val now = clockMillis()
            if (lastCheck > 0L && (now - lastCheck) < AUTO_CHECK_INTERVAL_MILLIS) {
                return
            }
        }

        val (owner, repo) = parseOwnerAndRepo(githubRepo) ?: run {
            if (manual) {
                _state.value = AppUpdateState.Error(
                    message = "Dépôt GitHub non configuré.",
                    isManual = true
                )
            }
            return
        }

        _state.value = AppUpdateState.Checking(isManual = manual)

        try {
            val release = withContext(ioDispatcher) {
                gitHubApi.getLatestRelease(owner = owner, repo = repo)
            }
            runCatching { preferencesRepository.setLastUpdateCheckMillis(clockMillis()) }

            if (release.draft) {
                _state.value = AppUpdateState.UpToDate(
                    currentVersion = currentVersion,
                    isManual = manual
                )
                return
            }

            if (!AppVersionComparator.isNewer(remote = release.tagName, current = currentVersion)) {
                _state.value = AppUpdateState.UpToDate(
                    currentVersion = currentVersion,
                    isManual = manual
                )
                return
            }

            val apkAsset = selectApkAsset(release.assets)
            if (apkAsset == null) {
                _state.value = if (manual) {
                    AppUpdateState.Error(
                        message = "Une nouvelle version (${release.tagName}) existe, mais aucun fichier APK n'y est attaché.",
                        isManual = true
                    )
                } else {
                    AppUpdateState.Idle
                }
                return
            }

            val info = AppUpdateInfo(
                versionName = AppVersionComparator.normalize(release.tagName),
                tagName = release.tagName,
                releaseNotes = release.body?.trim().orEmpty(),
                apkDownloadUrl = apkAsset.browserDownloadUrl,
                apkFileName = sanitizeFileName(apkAsset.name),
                apkSizeBytes = apkAsset.size,
                htmlUrl = release.htmlUrl
            )
            _state.value = AppUpdateState.Available(
                release = info,
                showDialog = true
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            if (e.code() == 404) {
                runCatching { preferencesRepository.setLastUpdateCheckMillis(clockMillis()) }
                _state.value = if (manual) {
                    AppUpdateState.UpToDate(
                        currentVersion = currentVersion,
                        isManual = true
                    )
                } else {
                    AppUpdateState.Idle
                }
            } else if (manual) {
                val message = when (e.code()) {
                    403 -> "Limite de requêtes GitHub atteinte. Réessayez plus tard."
                    else -> "Erreur serveur GitHub (HTTP ${e.code()})."
                }
                _state.value = AppUpdateState.Error(message = message, isManual = true)
            } else {
                _state.value = AppUpdateState.Idle
            }
        } catch (e: UnknownHostException) {
            _state.value = if (manual) {
                AppUpdateState.Error(
                    message = "Aucune connexion Internet détectée.",
                    isManual = true
                )
            } else {
                AppUpdateState.Idle
            }
        } catch (e: SocketTimeoutException) {
            _state.value = if (manual) {
                AppUpdateState.Error(
                    message = "Délai d'attente dépassé lors de la vérification.",
                    isManual = true
                )
            } else {
                AppUpdateState.Idle
            }
        } catch (e: IOException) {
            _state.value = if (manual) {
                AppUpdateState.Error(
                    message = "Impossible de joindre GitHub pour vérifier les mises à jour.",
                    isManual = true
                )
            } else {
                AppUpdateState.Idle
            }
        } catch (e: Exception) {
            _state.value = if (manual) {
                AppUpdateState.Error(
                    message = "Erreur inattendue lors de la vérification : ${e.message ?: "inconnue"}.",
                    isManual = true
                )
            } else {
                AppUpdateState.Idle
            }
        }
    }

    fun downloadUpdate(release: AppUpdateInfo) {
        if (_state.value is AppUpdateState.Downloading) return
        downloadJob?.cancel()
        downloadJob = scope.launch {
            performDownload(release)
        }
    }

    private suspend fun performDownload(release: AppUpdateInfo) {
        _state.value = AppUpdateState.Downloading(
            release = release,
            progress = null,
            downloadedBytes = 0L,
            totalBytes = release.apkSizeBytes,
            showDialog = true
        )

        var tempFile: File? = null
        try {
            val targetFile = withContext(ioDispatcher) {
                val updatesDir = updatesCacheDirProvider()
                if (!updatesDir.exists()) {
                    updatesDir.mkdirs()
                }
                // Remove previous update files to keep cache clean.
                updatesDir.listFiles()?.forEach { it.delete() }

                val partFile = File(updatesDir, "${release.apkFileName}.part")
                tempFile = partFile
                val finalFile = File(updatesDir, release.apkFileName)

                val request = Request.Builder()
                    .url(release.apkDownloadUrl)
                    .build()

                downloadClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("HTTP ${response.code}")
                    }
                    val body = response.body ?: throw IOException("Réponse vide")
                    val contentLength = body.contentLength().takeIf { it > 0L } ?: release.apkSizeBytes

                    body.byteStream().use { input ->
                        partFile.outputStream().use { output ->
                            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                            var downloaded = 0L
                            var lastEmitMillis = 0L

                            while (true) {
                                if (!isActive) throw CancellationException("Téléchargement annulé")
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read

                                val now = clockMillis()
                                if (now - lastEmitMillis >= PROGRESS_UPDATE_INTERVAL_MILLIS ||
                                    (contentLength > 0L && downloaded >= contentLength)
                                ) {
                                    lastEmitMillis = now
                                    val progress = if (contentLength > 0L) {
                                        (downloaded.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f)
                                    } else {
                                        null
                                    }
                                    val showDialog = (_state.value as? AppUpdateState.Downloading)?.showDialog ?: true
                                    _state.value = AppUpdateState.Downloading(
                                        release = release,
                                        progress = progress,
                                        downloadedBytes = downloaded,
                                        totalBytes = contentLength,
                                        showDialog = showDialog
                                    )
                                }
                            }
                            output.flush()
                        }
                    }
                }

                if (finalFile.exists()) finalFile.delete()
                if (!partFile.renameTo(finalFile)) {
                    partFile.copyTo(finalFile, overwrite = true)
                    partFile.delete()
                }
                finalFile
            }

            _state.value = AppUpdateState.ReadyToInstall(
                release = release,
                apkFile = targetFile,
                showDialog = true
            )
        } catch (e: CancellationException) {
            tempFile?.delete()
            _state.value = AppUpdateState.Available(release = release, showDialog = false)
            throw e
        } catch (e: Exception) {
            tempFile?.delete()
            _state.value = AppUpdateState.Error(
                message = "Échec du téléchargement de la mise à jour : ${e.message ?: "erreur réseau"}.",
                isManual = true,
                release = release,
                showDialog = true
            )
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
    }

    fun dismissDialog() {
        _state.value = when (val current = _state.value) {
            is AppUpdateState.Available -> current.copy(showDialog = false)
            is AppUpdateState.Downloading -> current.copy(showDialog = false)
            is AppUpdateState.ReadyToInstall -> current.copy(showDialog = false)
            is AppUpdateState.Error -> current.copy(showDialog = false)
            else -> current
        }
    }

    fun showUpdateDialog() {
        _state.value = when (val current = _state.value) {
            is AppUpdateState.Available -> current.copy(showDialog = true)
            is AppUpdateState.Downloading -> current.copy(showDialog = true)
            is AppUpdateState.ReadyToInstall -> current.copy(showDialog = true)
            is AppUpdateState.Error -> if (current.release != null) {
                current.copy(showDialog = true)
            } else {
                current
            }
            else -> current
        }
    }

    fun stop() {
        checkJob?.cancel()
        downloadJob?.cancel()
    }

    companion object {
        internal const val AUTO_CHECK_INTERVAL_MILLIS = 24L * 60L * 60L * 1000L
        private const val PROGRESS_UPDATE_INTERVAL_MILLIS = 100L
        private const val UPDATES_DIR_NAME = "updates"
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"

        internal fun parseOwnerAndRepo(raw: String): Pair<String, String>? {
            val parts = raw.trim().split('/').filter { it.isNotBlank() }
            if (parts.size != 2) return null
            if (parts[0].startsWith("[") || parts[1].endsWith("]")) return null
            return parts[0] to parts[1]
        }

        internal fun selectApkAsset(assets: List<GitHubReleaseAsset>): GitHubReleaseAsset? {
            return assets.firstOrNull { asset ->
                asset.name.endsWith(".apk", ignoreCase = true)
            } ?: assets.firstOrNull { asset ->
                asset.contentType.equals(APK_MIME_TYPE, ignoreCase = true)
            }
        }

        private fun sanitizeFileName(raw: String): String {
            val base = raw.substringAfterLast('/').substringAfterLast('\\')
            val cleaned = base.replace(Regex("[^A-Za-z0-9._-]"), "_")
            return if (cleaned.endsWith(".apk", ignoreCase = true)) cleaned else "QLibrary-update.apk"
        }

        fun canRequestPackageInstalls(context: Context): Boolean {
            return context.packageManager.canRequestPackageInstalls()
        }

        fun createUnknownSourcesSettingsIntent(context: Context): Intent {
            return Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
        }

        fun createInstallIntent(context: Context, apkFile: File): Intent {
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            return Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, APK_MIME_TYPE)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }
}

package com.example.qlibrary.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.qlibrary.BuildConfig
import com.example.qlibrary.util.AppUpdateInfo
import com.example.qlibrary.util.AppUpdateManager
import com.example.qlibrary.util.AppUpdateState
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AppUpdateDialog(
    updateState: AppUpdateState,
    onDownload: (AppUpdateInfo) -> Unit,
    onCancelDownload: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var pendingInstallFile by remember { mutableStateOf<File?>(null) }
    var permissionNotice by remember { mutableStateOf<String?>(null) }

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        val apkFile = pendingInstallFile
        pendingInstallFile = null
        if (apkFile != null && apkFile.exists()) {
            if (AppUpdateManager.canRequestPackageInstalls(context)) {
                permissionNotice = null
                runCatching {
                    context.startActivity(AppUpdateManager.createInstallIntent(context, apkFile))
                }.onFailure {
                    permissionNotice = "Impossible de lancer l'installateur Android."
                }
            } else {
                permissionNotice = "L'autorisation d'installer des applications inconnues est requise pour poursuivre."
            }
        }
    }

    fun requestInstall(apkFile: File) {
        if (!apkFile.exists()) {
            permissionNotice = "Le fichier téléchargé est introuvable. Veuillez réessayer."
            return
        }
        if (!AppUpdateManager.canRequestPackageInstalls(context)) {
            pendingInstallFile = apkFile
            permissionNotice = "Autorisez QLibrary à installer des applications, puis revenez ici."
            runCatching {
                unknownSourcesLauncher.launch(AppUpdateManager.createUnknownSourcesSettingsIntent(context))
            }.onFailure {
                pendingInstallFile = null
                permissionNotice = "Impossible d'ouvrir les paramètres système d'installation."
            }
            return
        }
        permissionNotice = null
        runCatching {
            context.startActivity(AppUpdateManager.createInstallIntent(context, apkFile))
        }.onFailure {
            permissionNotice = "Impossible de lancer l'installateur Android."
        }
    }

    val shouldShow = when (updateState) {
        is AppUpdateState.Available -> updateState.showDialog
        is AppUpdateState.Downloading -> updateState.showDialog
        is AppUpdateState.ReadyToInstall -> updateState.showDialog
        is AppUpdateState.Error -> updateState.showDialog && updateState.release != null
        else -> false
    }
    if (!shouldShow) return

    val release: AppUpdateInfo = when (updateState) {
        is AppUpdateState.Available -> updateState.release
        is AppUpdateState.Downloading -> updateState.release
        is AppUpdateState.ReadyToInstall -> updateState.release
        is AppUpdateState.Error -> updateState.release ?: return
        else -> return
    }

    val title = when (updateState) {
        is AppUpdateState.Available -> "Nouvelle version disponible"
        is AppUpdateState.Downloading -> "Téléchargement en cours"
        is AppUpdateState.ReadyToInstall -> "Mise à jour prête à installer"
        is AppUpdateState.Error -> "Échec du téléchargement"
        else -> ""
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = title,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Version ${release.versionName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = buildString {
                            append("Actuelle : ${BuildConfig.VERSION_NAME}")
                            if (release.apkSizeBytes > 0L) {
                                append(" • ${formatBytes(release.apkSizeBytes)}")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "Notes de version",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = release.releaseNotes.ifBlank { "Aucune note de version fournie." },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                when (updateState) {
                    is AppUpdateState.Downloading -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (updateState.progress != null) {
                                LinearProgressIndicator(
                                    progress = { updateState.progress },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (updateState.totalBytes > 0L) {
                                        "${formatBytes(updateState.downloadedBytes)} / ${formatBytes(updateState.totalBytes)}"
                                    } else {
                                        formatBytes(updateState.downloadedBytes)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                updateState.progress?.let { p ->
                                    Text(
                                        text = "${(p * 100f).roundToInt()} %",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    is AppUpdateState.Error -> {
                        Text(
                            text = updateState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    else -> Unit
                }

                permissionNotice?.let { notice ->
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        },
        confirmButton = {
            when (updateState) {
                is AppUpdateState.Available -> {
                    Button(onClick = { onDownload(release) }) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(ButtonDefaults.IconSize)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Télécharger")
                    }
                }

                is AppUpdateState.Downloading -> {
                    TextButton(onClick = onDismiss) {
                        Text("Masquer")
                    }
                }

                is AppUpdateState.ReadyToInstall -> {
                    Button(onClick = { requestInstall(updateState.apkFile) }) {
                        Icon(
                            imageVector = Icons.Rounded.InstallMobile,
                            contentDescription = null,
                            modifier = Modifier.size(ButtonDefaults.IconSize)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Installer")
                    }
                }

                is AppUpdateState.Error -> {
                    Button(onClick = { onDownload(release) }) {
                        Text("Réessayer")
                    }
                }

                else -> Unit
            }
        },
        dismissButton = {
            when (updateState) {
                is AppUpdateState.Downloading -> {
                    TextButton(onClick = onCancelDownload) {
                        Text("Annuler")
                    }
                }

                else -> {
                    TextButton(onClick = onDismiss) {
                        Text("Plus tard")
                    }
                }
            }
        }
    )
}

internal fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 o"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.FRANCE, "%.0f Ko", kb)
    val mb = kb / 1024.0
    return String.format(Locale.FRANCE, "%.1f Mo", mb)
}

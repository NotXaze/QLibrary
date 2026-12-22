package com.example.qlibrary.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.example.qlibrary.util.CoverImageStorage
import kotlinx.coroutines.launch
import java.io.File

class CoverImagePickerState(
    val isProcessing: Boolean,
    val takePhoto: () -> Unit,
    val pickFromGallery: () -> Unit
)

@Composable
fun rememberCoverImagePicker(
    onCoverSaved: (String) -> Unit
): CoverImagePickerState {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnCoverSaved by rememberUpdatedState(onCoverSaved)

    var isProcessing by remember { mutableStateOf(false) }
    var pendingTempFile by remember { mutableStateOf<File?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    fun importUri(uri: Uri, tempFileToClean: File? = null) {
        isProcessing = true
        scope.launch {
            val savedUrl = CoverImageStorage.saveFromUri(context, uri)
            CoverImageStorage.deleteTempFile(tempFileToClean)
            isProcessing = false
            if (savedUrl != null) {
                currentOnCoverSaved(savedUrl)
            } else {
                Toast.makeText(
                    context,
                    "Impossible d'enregistrer cette image.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        val tempFile = pendingTempFile
        pendingCameraUri = null
        pendingTempFile = null
        if (success && uri != null) {
            importUri(uri, tempFileToClean = tempFile)
        } else {
            CoverImageStorage.deleteTempFile(tempFile)
        }
    }

    val launchCamera = {
        runCatching {
            val (file, uri) = CoverImageStorage.createTempCameraUri(context)
            pendingTempFile = file
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        }.onFailure {
            CoverImageStorage.deleteTempFile(pendingTempFile)
            pendingTempFile = null
            pendingCameraUri = null
            Toast.makeText(
                context,
                "Impossible d'ouvrir l'appareil photo.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCamera()
        } else {
            Toast.makeText(
                context,
                "L'autorisation d'accès à la caméra est requise.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val pickMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            importUri(uri)
        }
    }

    val takePhotoAction = {
        if (!isProcessing) {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPermission) {
                launchCamera()
            } else {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }

    val pickFromGalleryAction = {
        if (!isProcessing) {
            pickMediaLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
    }

    return remember(isProcessing) {
        CoverImagePickerState(
            isProcessing = isProcessing,
            takePhoto = takePhotoAction,
            pickFromGallery = pickFromGalleryAction
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoverSourceBottomSheet(
    hasExistingCover: Boolean,
    onDismiss: () -> Unit,
    onTakePhoto: () -> Unit,
    onPickFromGallery: () -> Unit,
    onRemoveCover: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Couverture du livre",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
            ListItem(
                headlineContent = {
                    Text(
                        text = "Prendre une photo",
                        style = MaterialTheme.typography.titleSmall
                    )
                },
                supportingContent = { Text("Utiliser l'appareil photo pour capturer la couverture") },
                leadingContent = {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoCamera,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .clip(MaterialTheme.shapes.medium)
                    .clickable {
                        onDismiss()
                        onTakePhoto()
                    }
            )
            ListItem(
                headlineContent = {
                    Text(
                        text = "Importer une image",
                        style = MaterialTheme.typography.titleSmall
                    )
                },
                supportingContent = { Text("Choisir une photo depuis votre galerie") },
                leadingContent = {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .clip(MaterialTheme.shapes.medium)
                    .clickable {
                        onDismiss()
                        onPickFromGallery()
                    }
            )
            if (hasExistingCover && onRemoveCover != null) {
                ListItem(
                    headlineContent = {
                        Text(
                            text = "Supprimer la couverture",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    },
                    leadingContent = {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.medium)
                        .clickable {
                            onDismiss()
                            onRemoveCover()
                        }
                )
            }
        }
    }
}

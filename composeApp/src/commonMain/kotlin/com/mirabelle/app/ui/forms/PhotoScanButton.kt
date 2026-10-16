package com.mirabelle.app.ui.forms

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.mirabelle.app.images.PickedImage
import com.mirabelle.app.images.rememberImagePickerLauncher
import mirabelle.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
fun PhotoScanButton(
    title: String,
    help: String,
    scanning: Boolean,
    enabled: Boolean,
    onPicked: (PickedImage) -> Unit,
    onCancel: () -> Unit,
) {
    val picker = rememberImagePickerLauncher(onImagePicked = onPicked)
    var chooseSource by remember { mutableStateOf(false) }
    PhotoActionChip(
        label = if (scanning) stringResource(Res.string.action_scanning) else title,
        icon = Icons.Outlined.AutoAwesome,
        onClick = { chooseSource = true },
        enabled = enabled && !scanning,
        accent = true,
        loading = scanning,
    )
    if (scanning) TextButton(onClick = onCancel) { Text(stringResource(Res.string.action_cancel)) }
    if (chooseSource)
        AlertDialog(
            onDismissRequest = { chooseSource = false },
            title = { Text(title) },
            text = { Text(help) },
            confirmButton = {
                TextButton(
                    onClick = {
                        chooseSource = false
                        picker.takePhoto()
                    }
                ) {
                    Text(stringResource(Res.string.action_take_photo))
                }
            },
            dismissButton = {
                Column {
                    TextButton(
                        onClick = {
                            chooseSource = false
                            picker.pickFromLibrary()
                        }
                    ) {
                        Text(stringResource(Res.string.action_choose_image))
                    }
                    TextButton(onClick = { chooseSource = false }) {
                        Text(stringResource(Res.string.action_cancel))
                    }
                }
            },
        )
}

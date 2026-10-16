package com.mirabelle.app.ui.forms

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mirabelle.app.images.PickedImage
import com.mirabelle.app.images.rememberImagePickerLauncher
import com.mirabelle.app.theme.*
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
        PhotoScanSourceDialog(
            title = title,
            help = help,
            onDismiss = { chooseSource = false },
            onTakePhoto = {
                chooseSource = false
                picker.takePhoto()
            },
            onChooseImage = {
                chooseSource = false
                picker.pickFromLibrary()
            },
        )
}

@Composable
private fun PhotoScanSourceDialog(
    title: String,
    help: String,
    onDismiss: () -> Unit,
    onTakePhoto: () -> Unit,
    onChooseImage: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.padding(20.dp).widthIn(max = 440.dp).fillMaxWidth(),
            shape = RoundedCornerShape(MirabelleRadius.panelCompact),
            color = CardBackground,
            contentColor = InkPrimary,
            border = BorderStroke(1.dp, BorderRule),
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
                Surface(shape = CircleShape, color = AccentLight, modifier = Modifier.size(48.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = Accent,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontSize = 26.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkPrimary,
                )
                Spacer(Modifier.height(8.dp))
                Text(help, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = onTakePhoto,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = RoundedCornerShape(MirabelleRadius.field),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = Accent,
                            contentColor = Color.White,
                        ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Icon(Icons.Outlined.PhotoCamera, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        stringResource(Res.string.action_take_photo),
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onChooseImage,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = RoundedCornerShape(MirabelleRadius.field),
                    border = BorderStroke(1.dp, BorderRule),
                    colors =
                        ButtonDefaults.outlinedButtonColors(
                            containerColor = CreamBackground,
                            contentColor = InkPrimary,
                        ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        stringResource(Res.string.action_choose_image),
                        color = InkPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = InkSecondary),
                ) {
                    Text(stringResource(Res.string.action_cancel), color = InkSecondary)
                }
            }
        }
    }
}

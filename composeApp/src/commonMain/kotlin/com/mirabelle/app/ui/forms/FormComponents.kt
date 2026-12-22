package com.mirabelle.app.ui.forms

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.mirabelle.app.i18n.UiText
import com.mirabelle.app.i18n.asString
import com.mirabelle.app.images.EditableImage
import com.mirabelle.app.images.ImageUrlImportDialog
import com.mirabelle.app.images.PickedImage
import com.mirabelle.app.images.rememberImagePickerLauncher
import com.mirabelle.app.theme.Accent
import com.mirabelle.app.theme.BorderRule
import com.mirabelle.app.theme.CardBackground
import com.mirabelle.app.theme.CreamBackground
import com.mirabelle.app.theme.InkPrimary
import com.mirabelle.app.theme.InkSecondary
import com.mirabelle.app.theme.InkTertiary
import com.mirabelle.app.theme.MirabelleRadius
import com.mirabelle.app.theme.MirabelleSize
import com.mirabelle.app.theme.WineRed
import com.mirabelle.app.ui.components.MirabelleResponsiveSurface
import com.mirabelle.app.ui.components.PickedImagePreview
import com.mirabelle.app.ui.components.RemoteImage
import com.mirabelle.app.ui.components.SectionBand
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.action_cancel
import mirabelle.composeapp.generated.resources.action_choose_image
import mirabelle.composeapp.generated.resources.action_delete
import mirabelle.composeapp.generated.resources.action_remove_image
import mirabelle.composeapp.generated.resources.action_take_photo
import mirabelle.composeapp.generated.resources.action_use_image_url
import mirabelle.composeapp.generated.resources.image_existing
import mirabelle.composeapp.generated.resources.image_pending_upload
import mirabelle.composeapp.generated.resources.section_image
import org.jetbrains.compose.resources.stringResource

@Composable
fun EditorialFormScaffold(
    title: String,
    saveLabel: String,
    compactMaxWidth: Dp = MirabelleSize.formMaxWidth,
    isEditing: Boolean,
    isLoading: Boolean,
    isSaving: Boolean,
    saved: Boolean,
    deleted: Boolean = false,
    error: UiText?,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onSavedHandled: () -> Unit,
    onDeletedHandled: () -> Unit = {},
    onDeleted: () -> Unit = {},
    onDelete: (() -> Unit)? = null,
    deleteTitle: String = stringResource(Res.string.action_delete),
    deleteBody: String = "This cannot be undone.",
    saveModifier: Modifier = Modifier,
    content: @Composable ColumnScope.(compact: Boolean) -> Unit,
) {
    var confirmingDelete by remember { mutableStateOf(false) }

    LaunchedEffect(saved) {
        if (saved) {
            onSavedHandled()
            onBack()
        }
    }

    LaunchedEffect(deleted) {
        if (deleted) {
            onDeletedHandled()
            onDeleted()
        }
    }

    if (confirmingDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(deleteTitle) },
            text = { Text(deleteBody) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmingDelete = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WineRed),
                ) {
                    Text(stringResource(Res.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) {
                    Text(stringResource(Res.string.action_cancel))
                }
            },
        )
    }

    MirabelleResponsiveSurface(maxContentWidth = compactMaxWidth) { compact ->
        Column(
            modifier =
                Modifier.fillMaxSize()
                    .imePadding()
                    .padding(
                        horizontal = if (compact) 18.dp else 28.dp,
                        vertical = if (compact) 20.dp else 22.dp,
                    ),
            verticalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 18.dp),
        ) {
            EditorialFormHeader(
                title = title,
                saveLabel = saveLabel,
                saveModifier = saveModifier,
                compact = compact,
                isSaving = isSaving,
                onBack = onBack,
                onSave = onSave,
                onDelete =
                    if (isEditing && onDelete != null) ({ confirmingDelete = true }) else null,
            )

            if (isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Accent)
                }
                return@Column
            }

            error?.let { EditorialErrorText(it) }

            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 18.dp),
            ) {
                content(compact)
            }
        }
    }
}

@Composable
fun EditorialErrorText(error: UiText, modifier: Modifier = Modifier) {
    Text(error.asString(), modifier = modifier, color = WineRed, fontSize = 13.sp)
}

@Composable
fun EditorialTextField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    error: UiText? = null,
    errorText: String? = null,
    enabled: Boolean = true,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    containerColor: androidx.compose.ui.graphics.Color = CardBackground,
    inputModifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    Column(modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            label = { Text(label) },
            enabled = enabled,
            isError = error != null || errorText != null,
            minLines = minLines,
            keyboardOptions = keyboardOptions,
            shape = RoundedCornerShape(MirabelleRadius.field),
            colors =
                OutlinedTextFieldDefaults.colors(
                    focusedTextColor = InkPrimary,
                    unfocusedTextColor = InkPrimary,
                    disabledTextColor = InkSecondary,
                    cursorColor = Accent,
                    focusedBorderColor = Accent,
                    unfocusedBorderColor = BorderRule,
                    disabledBorderColor = BorderRule,
                    focusedContainerColor = containerColor,
                    unfocusedContainerColor = containerColor,
                    disabledContainerColor = CreamBackground,
                ),
            modifier = inputModifier.fillMaxWidth().moveFocusOnTab(focusManager),
        )
        FormError(error)
        errorText?.let { Text(it, color = WineRed, fontSize = 11.sp) }
    }
}

@Composable
fun FormTextField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    error: UiText? = null,
    modifier: Modifier = Modifier.fillMaxWidth(),
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    inputModifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    Column(modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            label = { Text(label) },
            isError = error != null,
            minLines = minLines,
            keyboardOptions = keyboardOptions,
            modifier = inputModifier.fillMaxWidth().moveFocusOnTab(focusManager),
        )
        FormError(error)
    }
}

private fun Modifier.moveFocusOnTab(focusManager: FocusManager): Modifier =
    onPreviewKeyEvent { event ->
        if (event.key != Key.Tab) return@onPreviewKeyEvent false
        if (event.type == KeyEventType.KeyDown) {
            focusManager.moveFocus(
                if (event.isShiftPressed) FocusDirection.Previous else FocusDirection.Next
            )
        }
        true
    }

@Composable
fun FormError(text: UiText?) {
    text?.let { Text(it.asString(), color = WineRed, fontSize = 11.sp) }
}

@Composable
fun FormImageEditor(
    image: EditableImage?,
    onPicked: (PickedImage) -> Unit,
    onRemove: () -> Unit,
    compact: Boolean = false,
    accentColor: Color = Accent,
    placeholderIcon: ImageVector = Icons.Outlined.Image,
    scanAction: (@Composable () -> Unit)? = null,
) {
    val picker = rememberImagePickerLauncher(onImagePicked = onPicked)
    var showUrlDialog by remember { mutableStateOf(false) }
    if (showUrlDialog) {
        ImageUrlImportDialog(onDismiss = { showUrlDialog = false }, onPicked = onPicked)
    }
    SectionBand(
        title = stringResource(Res.string.section_image),
        compact = compact,
        containerColor = CreamBackground,
    ) {
        val previewHeight =
            when {
                image != null && compact -> 220.dp
                image != null -> 260.dp
                compact -> 150.dp
                else -> 172.dp
            }
        EditableImagePreview(
            image = image,
            modifier = Modifier.fillMaxWidth().height(previewHeight),
            accentColor = accentColor,
            placeholderIcon = placeholderIcon,
            onRemove = onRemove,
        )
        image?.let {
            Text(
                text =
                    if (it.picked != null) stringResource(Res.string.image_pending_upload)
                    else stringResource(Res.string.image_existing),
                fontSize = 12.sp,
                color = InkTertiary,
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            scanAction?.invoke()
            ImageActionChip(
                label = stringResource(Res.string.action_choose_image),
                onClick = picker::pickFromLibrary,
                icon = Icons.Outlined.Image,
            )
            ImageActionChip(
                label = stringResource(Res.string.action_take_photo),
                onClick = picker::takePhoto,
                icon = Icons.Filled.PhotoCamera,
                accentColor = accentColor,
                accent = true,
            )
            ImageActionChip(
                label = stringResource(Res.string.action_use_image_url),
                onClick = { showUrlDialog = true },
                icon = Icons.Filled.ContentPaste,
            )
            if (image != null) {
                ImageActionChip(
                    label = stringResource(Res.string.action_remove_image),
                    onClick = onRemove,
                    icon = Icons.Filled.Close,
                )
            }
        }
    }
}

@Composable
fun EditableImagePreview(
    image: EditableImage?,
    modifier: Modifier,
    accentColor: Color = Accent,
    placeholderIcon: ImageVector = Icons.Outlined.Image,
    onRemove: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(22.dp)
    Surface(
        modifier = modifier,
        shape = shape,
        color = accentColor.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, BorderRule),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            when {
                image?.picked != null ->
                    PickedImagePreview(
                        image = image.picked,
                        modifier = Modifier.fillMaxSize().clip(shape),
                        contentScale = ContentScale.Fit,
                    )
                image?.existing != null ->
                    RemoteImage(
                        image = image.existing,
                        modifier = Modifier.fillMaxSize().clip(shape),
                        contentScale = ContentScale.Fit,
                    )
                else ->
                    Surface(shape = CircleShape, color = accentColor) {
                        Icon(
                            placeholderIcon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.padding(18.dp).size(34.dp),
                        )
                    }
            }
            if (image != null && onRemove != null) {
                ImageRemoveOverlayButton(
                    onClick = onRemove,
                    modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                )
            }
        }
    }
}

@Composable
fun ImageRemoveOverlayButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.size(40.dp).zIndex(1f),
        shape = CircleShape,
        color = WineRed,
        border = BorderStroke(2.dp, Color.White),
        shadowElevation = 3.dp,
    ) {
        IconButton(onClick = onClick, modifier = Modifier.fillMaxSize()) {
            Icon(
                Icons.Filled.Close,
                contentDescription = stringResource(Res.string.action_remove_image),
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun ImageActionChip(
    label: String,
    onClick: () -> Unit,
    icon: ImageVector,
    accentColor: Color = Accent,
    accent: Boolean = false,
) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(MirabelleRadius.pill),
        color = if (accent) accentColor else CardBackground,
        border = BorderStroke(1.dp, if (accent) accentColor else BorderRule),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = if (accent) Color.White else InkPrimary)
            Text(
                label,
                color = if (accent) Color.White else InkPrimary,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

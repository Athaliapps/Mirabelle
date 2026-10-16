package com.mirabelle.app.ui.drinks

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mirabelle.app.i18n.asString
import com.mirabelle.app.images.PickedImage
import com.mirabelle.app.images.rememberImagePickerLauncher
import com.mirabelle.app.ui.forms.PhotoActionChip
import com.mirabelle.shared.dto.DrinkPhotoRecognitionCandidateDto
import mirabelle.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun DrinkScanButton(
    state: DrinkFormState,
    onPicked: (PickedImage) -> Unit,
    onCancel: () -> Unit,
) {
    val picker = rememberImagePickerLauncher(onImagePicked = onPicked)
    var chooseSource by remember { mutableStateOf(false) }
    PhotoActionChip(
        label =
            stringResource(
                if (state.isPhotoScanning) Res.string.action_scanning
                else Res.string.action_scan_bottle
            ),
        icon = Icons.Outlined.AutoAwesome,
        onClick = { chooseSource = true },
        enabled = !state.isPhotoScanning && !state.isSaving && !state.isLoading && !state.saved,
        accent = true,
        loading = state.isPhotoScanning,
    )
    if (state.isPhotoScanning)
        TextButton(onClick = onCancel) { Text(stringResource(Res.string.action_cancel)) }
    if (chooseSource)
        AlertDialog(
            onDismissRequest = { chooseSource = false },
            title = { Text(stringResource(Res.string.action_scan_bottle)) },
            text = { Text(stringResource(Res.string.drink_scan_help)) },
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

@Composable
internal fun DrinkScanFeedback(state: DrinkFormState, onRetry: () -> Unit) {
    state.photoScanError?.let {
        Text(it.asString(), color = MaterialTheme.colorScheme.error)
        TextButton(onClick = onRetry, enabled = !state.isPhotoScanning && !state.isSaving) {
            Text(stringResource(Res.string.drink_scan_retry))
        }
    }
    state.photoScanMessage?.let { Text(it.asString()) }
    state.photoScanWarnings.forEach { Text(it) }
    state.errors["form"]?.let { Text(it.asString(), color = MaterialTheme.colorScheme.error) }
}

@Composable
internal fun DrinkScanCandidates(
    candidates: List<DrinkPhotoRecognitionCandidateDto>,
    onAdd: (DrinkPhotoRecognitionCandidateDto) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.drink_scan_candidates)) },
        text = {
            Column(
                Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                candidates.forEach { candidate ->
                    Card {
                        Column(
                            Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                candidate.label?.takeIf { it.isNotBlank() }
                                    ?: candidate.name.orEmpty(),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                listOfNotNull(
                                        candidate.producer,
                                        candidate.category?.let { categoryLabel(it) },
                                        candidate.origin,
                                        candidate.abv?.let { "$it%" },
                                    )
                                    .joinToString(" · ")
                            )
                            candidate.confidence?.let {
                                Text(
                                    stringResource(
                                        Res.string.wine_photo_candidate_confidence,
                                        (it * 100).toInt().toString(),
                                    )
                                )
                            }
                            candidate.evidence.forEach { Text(it) }
                            candidate.warnings.forEach { Text(it) }
                            TextButton(onClick = { onAdd(candidate) }) {
                                Text(stringResource(Res.string.drink_scan_add))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
        },
    )
}

package com.mirabelle.app.ui.recipes

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.mirabelle.app.i18n.asString
import com.mirabelle.app.images.rememberMultipleImagePickerLauncher
import com.mirabelle.app.theme.Accent
import com.mirabelle.app.ui.components.PickedImagePreview
import com.mirabelle.app.ui.forms.PhotoActionChip
import com.mirabelle.app.ui.forms.PhotoScanSourceDialog
import com.mirabelle.shared.dto.MAX_RECIPE_PHOTOS
import mirabelle.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun RecipeScanControls(
    state: RecipeFormState,
    viewModel: RecipeFormViewModel,
    language: String,
) {
    var chooseSource by remember { mutableStateOf(false) }
    val enabled = !state.isSaving && !state.isLoading && !state.isImporting && !state.saved
    val picker =
        rememberMultipleImagePickerLauncher(
            maxImages = MAX_RECIPE_PHOTOS - state.scanPhotos.size,
            onImagesPicked = viewModel::addScanPhotos,
            onError = viewModel::failScanPhotoSelection,
        )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PhotoActionChip(
            label =
                stringResource(
                    if (state.scanPhotos.isEmpty()) Res.string.recipe_scan_action
                    else Res.string.recipe_scan_add
                ),
            icon = Icons.Outlined.AddPhotoAlternate,
            onClick = { chooseSource = true },
            enabled =
                enabled && !state.isPhotoScanning && state.scanPhotos.size < MAX_RECIPE_PHOTOS,
            accent = state.scanPhotos.isEmpty(),
        )
        if (state.scanPhotos.isNotEmpty()) {
            Text(
                stringResource(
                    Res.string.recipe_scan_count,
                    state.scanPhotos.size,
                    MAX_RECIPE_PHOTOS,
                ),
                style = MaterialTheme.typography.titleSmall,
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                itemsIndexed(state.scanPhotos, key = { _, photo -> photo.uploadKey }) { index, photo
                    ->
                    Column(
                        modifier = Modifier.width(184.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        PickedImagePreview(
                            photo,
                            Modifier.fillMaxWidth().height(160.dp),
                            contentScale = ContentScale.Fit,
                        )
                        Text(
                            stringResource(Res.string.recipe_scan_photo_number, index + 1),
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            IconButton(
                                onClick = { viewModel.moveScanPhoto(photo.uploadKey, -1) },
                                enabled = enabled && !state.isPhotoScanning && index > 0,
                            ) {
                                Icon(
                                    Icons.Outlined.ArrowBack,
                                    stringResource(Res.string.recipe_scan_move_earlier),
                                )
                            }
                            IconButton(
                                onClick = { viewModel.moveScanPhoto(photo.uploadKey, 1) },
                                enabled =
                                    enabled &&
                                        !state.isPhotoScanning &&
                                        index < state.scanPhotos.lastIndex,
                            ) {
                                Icon(
                                    Icons.Outlined.ArrowForward,
                                    stringResource(Res.string.recipe_scan_move_later),
                                )
                            }
                            IconButton(
                                onClick = { viewModel.removeScanPhoto(photo.uploadKey) },
                                enabled = enabled && !state.isPhotoScanning,
                            ) {
                                Icon(
                                    Icons.Outlined.Close,
                                    stringResource(Res.string.action_remove_image),
                                )
                            }
                        }
                    }
                }
            }
            Text(
                stringResource(Res.string.recipe_scan_temporary),
                style = MaterialTheme.typography.bodySmall,
            )
            Button(
                onClick = { viewModel.scanRecipePhotos(language) },
                enabled = enabled && !state.isPhotoScanning,
                colors =
                    ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.White),
            ) {
                if (state.isPhotoScanning) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    stringResource(
                        if (state.isPhotoScanning) Res.string.action_scanning
                        else Res.string.recipe_scan_start
                    ),
                    color = Color.White,
                )
            }
        }
        if (state.isPhotoScanning)
            TextButton(onClick = viewModel::cancelPhotoScan) {
                Text(stringResource(Res.string.action_cancel))
            }
        state.photoSelectionError?.let {
            Text(it.asString(), color = MaterialTheme.colorScheme.error)
        }
        state.photoScanError?.let {
            Text(it.asString(), color = MaterialTheme.colorScheme.error)
            TextButton(
                onClick = { viewModel.retryPhotoScan(language) },
                enabled = enabled && !state.isPhotoScanning,
            ) {
                Text(stringResource(Res.string.recipe_scan_retry))
            }
        }
        state.photoScanMessage?.let { Text(it.asString()) }
        state.photoScanWarnings.forEach { Text(it) }
    }
    if (chooseSource)
        PhotoScanSourceDialog(
            title = stringResource(Res.string.recipe_scan_action),
            help = stringResource(Res.string.recipe_scan_help),
            onDismiss = { chooseSource = false },
            onTakePhoto = {
                chooseSource = false
                viewModel.beginScanPhotoSelection()?.let(picker::takePhoto)
            },
            onChooseImage = {
                chooseSource = false
                viewModel.beginScanPhotoSelection()?.let(picker::pickFromLibrary)
            },
            chooseImageLabel = stringResource(Res.string.recipe_scan_choose_photos),
        )
}

package com.mirabelle.app.ui.recipes

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.mirabelle.app.i18n.asString
import com.mirabelle.app.ui.components.PickedImagePreview
import com.mirabelle.app.ui.forms.PhotoScanButton
import mirabelle.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun RecipeScanControls(
    state: RecipeFormState,
    viewModel: RecipeFormViewModel,
    language: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PhotoScanButton(
            title = stringResource(Res.string.recipe_scan_action),
            help = stringResource(Res.string.recipe_scan_help),
            scanning = state.isPhotoScanning,
            enabled = !state.isSaving && !state.isLoading && !state.isImporting && !state.saved,
            onPicked = { viewModel.scanRecipePhoto(it, language) },
            onCancel = viewModel::cancelPhotoScan,
        )
        state.scanPhoto?.let {
            PickedImagePreview(
                image = it,
                modifier = Modifier.fillMaxWidth().height(220.dp),
                contentScale = ContentScale.Fit,
            )
            Text(
                stringResource(Res.string.recipe_scan_temporary),
                style = MaterialTheme.typography.bodySmall,
            )
            TextButton(onClick = viewModel::removeScanPhoto, enabled = !state.isSaving) {
                Text(stringResource(Res.string.action_remove_image))
            }
        }
        state.photoScanError?.let {
            Text(it.asString(), color = MaterialTheme.colorScheme.error)
            TextButton(
                onClick = { viewModel.retryPhotoScan(language) },
                enabled = !state.isSaving && !state.isPhotoScanning,
            ) {
                Text(stringResource(Res.string.recipe_scan_retry))
            }
        }
        state.photoScanMessage?.let { Text(it.asString()) }
        state.photoScanWarnings.forEach { Text(it) }
    }
}

package com.mirabelle.app.ui.recipes

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirabelle.app.theme.*
import com.mirabelle.app.ui.forms.EditorialTextField
import com.mirabelle.app.ui.forms.PhotoActionChip
import com.mirabelle.app.video.rememberVideoPicker
import com.mirabelle.shared.dto.VideoImportJobDto
import com.mirabelle.shared.dto.VideoRecipeDraftDto
import com.mirabelle.shared.repository.VideoImportRepository
import mirabelle.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun VideoImportPanel(vm: RecipeFormViewModel, url: String, language: String) {
    val controller = vm.videoImport
    val state by controller.state.collectAsState()
    val form by vm.state.collectAsState()
    LaunchedEffect(language) { controller.language = language }
    val socialLink = VideoImportRepository.isVideoUrl(url)
    if (url.isNotBlank() && !socialLink) return
    if (socialLink && state.enabled == false && state.error == null) {
        Text(
            stringResource(Res.string.video_not_configured),
            color = InkSecondary,
            fontSize = 13.sp,
        )
    }
    if (state.busy) VideoImportProgress(state, controller::cancelPending)
    if (!state.busy && !state.review && (state.enabled != false || state.error != null)) {
        val picker = rememberVideoPicker { vm.importVideo(it) }
        val allowed = !form.isSaving && !form.isPhotoScanning && !form.isImporting
        val showText =
            state.showText || (socialLink && picker == null) || state.pastedText.isNotBlank()
        if (
            state.error == "source_required" ||
                socialLink &&
                    state.error == null &&
                    !state.hasVideoEvidence &&
                    state.pastedText.isBlank()
        ) {
            Text(
                stringResource(
                    if (picker == null) Res.string.video_link_web else Res.string.video_link_mobile
                ),
                color = InkSecondary,
                fontSize = 13.sp,
            )
        }
        state.error
            ?.takeUnless { it == "source_required" }
            ?.let { Text(stringResource(videoError(it)), color = WineRed, fontSize = 13.sp) }
        if (showText) {
            EditorialTextField(
                value = state.pastedText,
                onChange = controller::text,
                label = stringResource(Res.string.video_paste_text),
                enabled = allowed,
                minLines = 3,
                modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp),
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (picker != null) {
                if (state.hasVideoEvidence) {
                    PhotoActionChip(
                        label = stringResource(Res.string.video_remove),
                        icon = Icons.Filled.Close,
                        onClick = controller::removeVideo,
                        enabled = allowed,
                    )
                } else {
                    PhotoActionChip(
                        label = stringResource(Res.string.video_select),
                        icon = Icons.Outlined.VideoLibrary,
                        onClick = picker,
                        enabled = allowed,
                    )
                }
            }
            if (!socialLink || picker != null) {
                PhotoActionChip(
                    label =
                        stringResource(
                            if (showText) Res.string.video_remove_text
                            else Res.string.video_add_text
                        ),
                    icon = if (showText) Icons.Filled.Close else Icons.Outlined.ContentPaste,
                    onClick = controller::toggleText,
                    enabled = allowed,
                )
            }
        }
    }
    val job = state.job ?: return
    val result = job.result ?: return
    if (!state.review) return
    VideoRecipeChoice(result.recipes, state.selectedRecipeIndex, controller::selectRecipe)
    val selected = result.recipes.getOrNull(state.selectedRecipeIndex ?: -1) ?: return
    VideoImportSummary(form.ingredients.count { it.quantityNeedsReview })
    VideoSourceDetails(
        job,
        selected,
        state.selectedRecipeIndex,
        result.warnings + selected.warnings,
        url,
    )
}

@Composable
private fun VideoImportProgress(state: VideoImportUiState, onCancel: () -> Unit) {
    val progress = state.localProgress
    if (progress != null) {
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth(),
            color = Accent,
            trackColor = AccentLight,
        )
    } else {
        LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth(),
            color = Accent,
            trackColor = AccentLight,
        )
    }
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(
                if (state.fetching) Res.string.video_progress_fetch
                else if (progress != null) Res.string.video_progress_transcribe
                else Res.string.video_progress_extract
            ),
            modifier = Modifier.weight(1f),
            color = InkPrimary,
            fontWeight = FontWeight.Medium,
        )
        PhotoActionChip(
            label = stringResource(Res.string.action_cancel),
            icon = Icons.Filled.Close,
            onClick = onCancel,
        )
    }
}

@Composable
private fun VideoRecipeChoice(
    recipes: List<VideoRecipeDraftDto>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
) {
    if (recipes.size > 1) {
        Text(
            stringResource(Res.string.video_choose_recipe),
            color = InkPrimary,
            fontWeight = FontWeight.Bold,
        )
        Text(stringResource(Res.string.video_choose_hint), color = InkSecondary, fontSize = 13.sp)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            recipes.forEachIndexed { index, recipe ->
                PhotoActionChip(
                    label = recipe.name,
                    maxLines = 3,
                    icon =
                        if (index == selectedIndex) Icons.Outlined.CheckCircle
                        else Icons.Outlined.RestaurantMenu,
                    accent = index == selectedIndex,
                    onClick = { onSelect(index) },
                )
            }
        }
    }
}

@Composable
private fun VideoImportSummary(missing: Int) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Outlined.CheckCircle,
            contentDescription = null,
            tint = Accent,
            modifier = Modifier.size(24.dp),
        )
        Text(
            stringResource(Res.string.video_edit_before_save),
            color = InkPrimary,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
        )
    }
    if (missing > 0) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = WineRed,
                modifier = Modifier.size(20.dp),
            )
            Text(
                stringResource(Res.string.video_quantities_to_check, missing),
                color = WineRed,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun VideoSourceDetails(
    job: VideoImportJobDto,
    selected: VideoRecipeDraftDto,
    selectedIndex: Int?,
    warnings: List<String>,
    url: String,
) {
    val attribution =
        listOfNotNull(job.source?.title, job.source?.author)
            .filter(String::isNotBlank)
            .joinToString(" · ")
            .ifBlank { job.source?.url?.ifBlank { null } ?: url }
    if (attribution.isNotBlank()) Text(attribution, color = InkSecondary, fontSize = 12.sp)
    if ("description_only" in warnings) {
        Text(stringResource(Res.string.video_caption_only), color = InkSecondary, fontSize = 12.sp)
    }
    var expanded by remember(job.id, selectedIndex) { mutableStateOf(false) }
    PhotoActionChip(
        label =
            stringResource(
                if (expanded) Res.string.video_hide_source else Res.string.video_show_source
            ),
        icon = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
        onClick = { expanded = !expanded },
    )
    if (expanded) {
        HorizontalDivider(color = BorderRule)
        warnings
            .distinct()
            .filterNot { it == "description_only" }
            .forEach { Text(videoWarning(it), color = InkSecondary, fontSize = 13.sp) }
        selected.evidence
            .distinctBy { it.offsetMs to it.quote }
            .forEach { evidence ->
                Text(
                    "${evidence.offsetMs?.let { "${it / 1000}s · " }.orEmpty()}${evidence.quote}",
                    color = InkSecondary,
                    fontSize = 12.sp,
                )
            }
    }
}

@Composable
private fun videoWarning(code: String): String =
    when {
        code == "sampled_frames_only" -> stringResource(Res.string.video_warning_frames)
        code == "text_and_speech_only" -> stringResource(Res.string.video_warning_speech)
        code == "missing_time" -> stringResource(Res.string.video_warning_time)
        code == "missing_servings" -> stringResource(Res.string.video_warning_servings)
        code.startsWith("missing_quantity:") ->
            stringResource(Res.string.video_warning_quantity, code.substringAfter(':').trim())
        code.startsWith("unsupported_measurement:") ->
            stringResource(Res.string.video_warning_measurement, code.substringAfter(':').trim())
        code.startsWith("unsupported_") -> stringResource(Res.string.video_warning_unsupported)
        code == "incomplete_recipe" -> stringResource(Res.string.video_warning_incomplete)
        else -> code
    }

private fun videoError(code: String) =
    when (code) {
        "concurrency_limit" -> Res.string.video_error_busy
        "quota_exhausted",
        "video_budget_exhausted" -> Res.string.video_error_quota
        "access_required" -> Res.string.video_error_access
        "video_too_long" -> Res.string.video_error_long
        "duration_unavailable" -> Res.string.video_error_duration
        "insufficient_content",
        "transcript_unavailable",
        "partial_transcript" -> Res.string.video_error_content
        "video_unavailable" -> Res.string.video_error_unavailable
        "not_configured",
        "provider_not_configured" -> Res.string.video_not_configured
        "update_required" -> Res.string.video_update_required
        "processing_failed" -> Res.string.video_processing_failed
        "connection_failed" -> Res.string.video_error_connection
        "deadline_exceeded" -> Res.string.video_error_timeout
        "source_too_large" -> Res.string.video_error_large
        else -> Res.string.video_error_generic
    }

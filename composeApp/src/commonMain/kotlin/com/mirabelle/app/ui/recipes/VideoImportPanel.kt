package com.mirabelle.app.ui.recipes

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RestaurantMenu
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
    if (!VideoImportRepository.isVideoUrl(url)) return
    val fr = language == "fr"
    fun label(en: String, french: String) = if (fr) french else en
    if (state.enabled == false) {
        Text(
            label(
                "Video import is not configured on this server.",
                "L’import vidéo n’est pas configuré sur ce serveur.",
            ),
            color = InkSecondary,
            fontSize = 13.sp,
        )
    }
    if (state.busy) VideoImportProgress(state, controller::cancelPending, fr)
    state.error?.let {
        VideoImportRetry(it, state.pastedText, controller::text, { controller.start(url) }, fr)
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
        fr,
    )
}

@Composable
private fun VideoImportProgress(state: VideoImportUiState, onCancel: () -> Unit, fr: Boolean) {
    fun label(en: String, french: String) = if (fr) french else en
    LinearProgressIndicator(
        modifier = Modifier.fillMaxWidth(),
        color = Accent,
        trackColor = AccentLight,
    )
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            when (state.job?.stage) {
                "transcribing" -> label("Transcribing…", "Transcription…")
                "extracting" -> label("Extracting recipe…", "Extraction de la recette…")
                else -> label("Fetching source…", "Récupération de la source…")
            },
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
private fun VideoImportRetry(
    error: String,
    text: String,
    onText: (String) -> Unit,
    onRetry: () -> Unit,
    fr: Boolean,
) {
    fun label(en: String, french: String) = if (fr) french else en
    Text(videoError(error, fr), color = WineRed, fontSize = 13.sp)
    EditorialTextField(
        value = text,
        onChange = onText,
        label = label("Paste recipe text as a fallback", "Coller le texte de la recette"),
        minLines = 3,
    )
    PhotoActionChip(
        label = label("Extract pasted text / retry", "Extraire le texte collé / réessayer"),
        icon = Icons.Outlined.Refresh,
        accent = true,
        maxLines = 2,
        onClick = onRetry,
    )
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
    fr: Boolean,
) {
    Text(
        listOfNotNull(job.source?.title, job.source?.author)
            .filter(String::isNotBlank)
            .joinToString(" · ")
            .ifBlank { url },
        color = InkSecondary,
        fontSize = 12.sp,
    )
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
        Text(stringResource(Res.string.video_source_limit), color = InkSecondary, fontSize = 13.sp)
        warnings.distinct().forEach {
            Text(videoWarning(it, fr), color = InkSecondary, fontSize = 13.sp)
        }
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

private fun videoWarning(code: String, fr: Boolean): String =
    when {
        code == "description_only" ->
            if (fr) "Recette extraite de la description. La vidéo n’a pas été analysée."
            else "Recipe extracted from the description. The video was not analyzed."
        code == "sampled_frames_only" ->
            if (fr) "Seules des images sélectionnées ont été analysées : vérifiez les quantités."
            else "Only selected frames were analyzed: check the quantities."
        code == "text_and_speech_only" ->
            if (fr) "Les détails visuels peuvent manquer." else "Visual details may be missing."
        code == "missing_time" ->
            if (fr) "Durée inconnue : à renseigner." else "Time unknown: please fill it in."
        code == "missing_servings" ->
            if (fr) "Nombre de portions inconnu : à renseigner."
            else "Servings unknown: please fill them in."
        code.startsWith("missing_quantity:") ->
            (if (fr) "Quantité inconnue : " else "Unknown quantity: ") + code.substringAfter(':')
        code.startsWith("unsupported_measurement:") ->
            (if (fr) "Quantité ou unité non confirmée : "
            else "Amount or unit could not be verified: ") + code.substringAfter(':')
        code.startsWith("unsupported_") ->
            if (fr) "Un détail non confirmé par la source a été retiré."
            else "A detail without source evidence was removed."
        code == "incomplete_recipe" ->
            if (fr) "Recette incomplète : vérifiez les ingrédients et les étapes."
            else "Incomplete recipe: check ingredients and steps."
        else -> code
    }

private fun videoError(code: String, fr: Boolean): String =
    when (code) {
        "concurrency_limit" ->
            if (fr) "Deux imports sont déjà en cours. Réessayez dans un instant."
            else "Two imports are already running. Please try again shortly."
        "quota_exhausted",
        "video_budget_exhausted" ->
            if (fr) "Le quota d’import est atteint." else "The import allowance has been reached."
        "access_required" ->
            if (fr) "Cette fonction nécessite un accès IA actif."
            else "This feature requires active AI access."
        "video_too_long" ->
            if (fr) "La vidéo dépasse 20 minutes." else "The video exceeds 20 minutes."
        "duration_unavailable" ->
            if (fr) "Durée non vérifiable. Collez le texte de la recette."
            else "Cannot verify the duration. Paste the recipe text instead."
        "insufficient_content",
        "transcript_unavailable",
        "partial_transcript" ->
            if (fr) "Contenu insuffisant. Collez le texte de la recette."
            else "Not enough recipe content. Paste recipe text instead."
        "video_unavailable" ->
            if (fr) "Vidéo privée, supprimée ou inaccessible."
            else "The video is private, deleted, or unavailable."
        "not_configured",
        "provider_not_configured" ->
            if (fr) "L’import vidéo n’est pas configuré." else "Video import is not configured."
        else ->
            if (fr) "L’extraction n’a pas abouti. Réessayez ou collez le texte de la recette."
            else "Extraction could not finish. Retry or paste recipe text."
    }

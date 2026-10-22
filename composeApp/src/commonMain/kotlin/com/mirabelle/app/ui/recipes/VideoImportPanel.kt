package com.mirabelle.app.ui.recipes

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mirabelle.app.ui.forms.EditorialTextField
import com.mirabelle.shared.repository.VideoImportRepository

@Composable
internal fun VideoImportPanel(vm: RecipeFormViewModel, url: String, language: String) {
    val controller = vm.videoImport
    val state by controller.state.collectAsState()
    LaunchedEffect(language) { controller.language = language }
    if (!VideoImportRepository.isVideoUrl(url)) return
    val fr = language == "fr"
    fun label(en: String, french: String) = if (fr) french else en
    val limitation =
        label(
            "Uses the description, speech, and selected video frames. Some details between frames may be missed.",
            "Utilise la description, la parole et des images sélectionnées de la vidéo. Certains détails entre les images peuvent manquer.",
        )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(limitation)
        if (state.enabled == false)
            Text(
                label(
                    "Video import is not configured on this server.",
                    "L’import vidéo n’est pas configuré sur ce serveur.",
                )
            )
        if (state.busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(
                when (state.job?.stage) {
                    "transcribing" -> label("Transcribing…", "Transcription…")
                    "extracting" -> label("Extracting recipe…", "Extraction de la recette…")
                    else -> label("Fetching source…", "Récupération de la source…")
                }
            )
        }
        if (state.error != null) {
            Text(videoError(state.error!!, fr), color = MaterialTheme.colorScheme.error)
            EditorialTextField(
                value = state.pastedText,
                onChange = controller::text,
                label = label("Paste recipe text as a fallback", "Coller le texte de la recette"),
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(onClick = { controller.start(url) }, enabled = !state.busy) {
                Text(
                    label("Try again / extract pasted text", "Réessayer / extraire le texte collé")
                )
            }
        }
    }
    val job = state.job
    if (state.review && job?.result != null) {
        AlertDialog(
            onDismissRequest = controller::dismiss,
            title = { Text(label("Review extracted recipes", "Vérifier les recettes extraites")) },
            text = {
                Column(
                    Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(limitation)
                    Text(
                        listOfNotNull(job.source?.title, job.source?.author)
                            .filter { it.isNotBlank() }
                            .joinToString(" — ")
                    )
                    Text(
                        label(
                            "Applying a draft replaces recipe fields in this form. Review and edit it before saving.",
                            "Appliquer un brouillon remplace les champs de ce formulaire. Vérifiez-le avant d’enregistrer.",
                        )
                    )
                    job.result!!.recipes.forEach { recipe ->
                        Text(recipe.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            recipe.ingredients.joinToString("\n") {
                                "${it.qty ?: "?"} ${it.unit} ${it.name}"
                            }
                        )
                        Text(
                            recipe.steps
                                .mapIndexed { i, step -> "${i+1}. $step" }
                                .joinToString("\n")
                        )
                        (job.result!!.warnings + recipe.warnings).forEach {
                            Text(videoWarning(it, fr))
                        }
                        recipe.evidence.forEach { e ->
                            Text(
                                "${e.offsetMs?.let { "${it / 1000}s · " }.orEmpty()}${e.quote}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Button(
                            onClick = {
                                vm.applyVideoDraft(recipe, job.source?.url ?: url)
                                controller.dismiss()
                            }
                        ) {
                            Text(label("Use this recipe", "Utiliser cette recette"))
                        }
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = controller::dismiss) { Text(label("Cancel", "Annuler")) }
            },
        )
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

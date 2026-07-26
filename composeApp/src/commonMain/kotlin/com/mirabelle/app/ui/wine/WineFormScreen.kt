package com.mirabelle.app.ui.wine

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.WineBar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirabelle.app.i18n.LanguageState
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
import com.mirabelle.app.theme.RoseDisplay
import com.mirabelle.app.theme.WineRed
import com.mirabelle.app.ui.components.EditorialFormSection
import com.mirabelle.app.ui.components.PickedImagePreview
import com.mirabelle.app.ui.components.RatingPicker
import com.mirabelle.app.ui.components.RemoteImage
import com.mirabelle.app.ui.components.SectionBand
import com.mirabelle.app.ui.forms.EditorialFormScaffold
import com.mirabelle.app.ui.forms.EditorialTextField
import com.mirabelle.app.ui.forms.ImageRemoveOverlayButton
import com.mirabelle.app.ui.forms.rememberFormViewModelKey
import com.mirabelle.shared.dto.WineEnrichmentResponseDto
import com.mirabelle.shared.dto.WinePhotoRecognitionCandidateDto
import kotlin.math.roundToInt
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.action_add_this_wine
import mirabelle.composeapp.generated.resources.action_apply_suggestions
import mirabelle.composeapp.generated.resources.action_ask_your_ai
import mirabelle.composeapp.generated.resources.action_cancel
import mirabelle.composeapp.generated.resources.action_choose_image
import mirabelle.composeapp.generated.resources.action_copy_prompt
import mirabelle.composeapp.generated.resources.action_fill_with_ai
import mirabelle.composeapp.generated.resources.action_filling
import mirabelle.composeapp.generated.resources.action_remove_image
import mirabelle.composeapp.generated.resources.action_review_json
import mirabelle.composeapp.generated.resources.action_save_wine
import mirabelle.composeapp.generated.resources.action_saving
import mirabelle.composeapp.generated.resources.action_scan_bottle
import mirabelle.composeapp.generated.resources.action_scanning
import mirabelle.composeapp.generated.resources.action_take_photo
import mirabelle.composeapp.generated.resources.action_use_image_url
import mirabelle.composeapp.generated.resources.field_country
import mirabelle.composeapp.generated.resources.field_hex
import mirabelle.composeapp.generated.resources.field_name
import mirabelle.composeapp.generated.resources.field_nose
import mirabelle.composeapp.generated.resources.field_notes
import mirabelle.composeapp.generated.resources.field_pairings
import mirabelle.composeapp.generated.resources.field_palate
import mirabelle.composeapp.generated.resources.field_producer
import mirabelle.composeapp.generated.resources.field_region
import mirabelle.composeapp.generated.resources.field_vintage
import mirabelle.composeapp.generated.resources.profile_acidity
import mirabelle.composeapp.generated.resources.profile_body
import mirabelle.composeapp.generated.resources.profile_finish
import mirabelle.composeapp.generated.resources.profile_fruit
import mirabelle.composeapp.generated.resources.profile_tannin
import mirabelle.composeapp.generated.resources.section_organoleptic_profile
import mirabelle.composeapp.generated.resources.section_tasting_notes
import mirabelle.composeapp.generated.resources.section_wine_information
import mirabelle.composeapp.generated.resources.sort_type
import mirabelle.composeapp.generated.resources.title_edit_wine
import mirabelle.composeapp.generated.resources.title_new_wine
import mirabelle.composeapp.generated.resources.wine_delete_body
import mirabelle.composeapp.generated.resources.wine_delete_title
import mirabelle.composeapp.generated.resources.wine_enrich_no_changes
import mirabelle.composeapp.generated.resources.wine_enrich_review_confidence
import mirabelle.composeapp.generated.resources.wine_enrich_review_title
import mirabelle.composeapp.generated.resources.wine_enrich_review_warnings
import mirabelle.composeapp.generated.resources.wine_manual_ai_json_label
import mirabelle.composeapp.generated.resources.wine_manual_ai_prompt
import mirabelle.composeapp.generated.resources.wine_manual_ai_prompt_copied
import mirabelle.composeapp.generated.resources.wine_manual_ai_title
import mirabelle.composeapp.generated.resources.wine_photo_candidate_confidence
import mirabelle.composeapp.generated.resources.wine_photo_candidate_evidence
import mirabelle.composeapp.generated.resources.wine_photo_candidate_unknown
import mirabelle.composeapp.generated.resources.wine_photo_candidate_warnings
import mirabelle.composeapp.generated.resources.wine_photo_candidates_body
import mirabelle.composeapp.generated.resources.wine_photo_candidates_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun WineFormScreen(wineId: String?, onDone: () -> Unit, onDeleted: () -> Unit = onDone) {
    val viewModelKey = rememberFormViewModelKey(prefix = "wine-form", entityId = wineId)
    val viewModel: WineFormViewModel =
        koinViewModel(key = viewModelKey, parameters = { parametersOf(wineId) })
    val state by viewModel.state.collectAsState()
    val languageCode = LanguageState.current.code
    @Suppress("DEPRECATION") val clipboard = LocalClipboardManager.current
    val manualAiPrompt =
        stringResource(
            Res.string.wine_manual_ai_prompt,
            viewModel.manualAiRequestJson(languageCode),
            ManualAiExpectedJsonShape,
        )
    var showManualAiDialog by remember { mutableStateOf(false) }
    var manualAiJsonDraft by remember { mutableStateOf("") }

    fun copyManualAiPrompt() {
        clipboard.setText(AnnotatedString(manualAiPrompt))
    }

    LaunchedEffect(wineId) { viewModel.reload() }

    state.enrichmentPreview?.let { suggestion ->
        WineEnrichmentReviewDialog(
            state = state,
            suggestion = suggestion,
            onApply = { viewModel.applyEnrichment(suggestion) },
            onDismiss = viewModel::dismissEnrichmentPreview,
        )
    }

    if (state.photoScanCandidates.isNotEmpty()) {
        WinePhotoCandidateDialog(
            candidates = state.photoScanCandidates,
            onAdd = viewModel::addPhotoCandidate,
            onDismiss = viewModel::dismissPhotoCandidates,
        )
    }

    if (showManualAiDialog) {
        ManualAiDialog(
            jsonDraft = manualAiJsonDraft,
            onJsonChange = { manualAiJsonDraft = it },
            onCopyPrompt = ::copyManualAiPrompt,
            onDismiss = { showManualAiDialog = false },
            onReviewJson = {
                if (viewModel.importManualAiJson(manualAiJsonDraft)) {
                    showManualAiDialog = false
                    manualAiJsonDraft = ""
                }
            },
        )
    }

    val isEditing = wineId != null
    val fallbackTitle =
        stringResource(if (isEditing) Res.string.title_edit_wine else Res.string.title_new_wine)
    EditorialFormScaffold(
        title = fallbackTitle,
        saveLabel =
            stringResource(
                if (state.isSaving) Res.string.action_saving else Res.string.action_save_wine
            ),
        isEditing = isEditing,
        isLoading = state.isLoading,
        isSaving = state.isSaving,
        saved = state.saved,
        deleted = state.deleted,
        error = state.error,
        onBack = onDone,
        onSave = viewModel::save,
        onSavedHandled = viewModel::markSavedHandled,
        onDeletedHandled = viewModel::markDeletedHandled,
        onDeleted = onDeleted,
        onDelete = viewModel::delete,
        deleteTitle = stringResource(Res.string.wine_delete_title),
        deleteBody =
            stringResource(Res.string.wine_delete_body, state.name.ifBlank { fallbackTitle }),
    ) { compact ->
        WineFormContent(
            state = state,
            viewModel = viewModel,
            compact = compact,
            languageCode = languageCode,
            canScanBottle = wineId == null,
            onAskYourAi = {
                copyManualAiPrompt()
                showManualAiDialog = true
            },
        )
    }
}

@Composable
private fun WineFormContent(
    state: WineFormState,
    viewModel: WineFormViewModel,
    compact: Boolean,
    languageCode: String,
    canScanBottle: Boolean,
    onAskYourAi: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 18.dp),
    ) {
        WineHeroPhotoEditor(
            state = state,
            compact = compact,
            canScan = canScanBottle,
            isScanning = state.isPhotoScanning,
            onPicked = viewModel::updateImage,
            onScanPicked = { viewModel.scanBottlePhoto(it, languageCode) },
            onRemove = viewModel::removeImage,
        )

        state.photoScanError?.let {
            ScanNotice(
                text = it.asString(),
                color = WineRed,
                onDismiss = viewModel::dismissPhotoScanError,
            )
        }
        state.photoScanMessage?.let {
            ScanNotice(
                text = it.asString(),
                color = InkSecondary,
                onDismiss = viewModel::dismissPhotoScanMessage,
            )
        }

        WineInformationSection(
            state = state,
            viewModel = viewModel,
            compact = compact,
            languageCode = languageCode,
            onAskYourAi = onAskYourAi,
        )
        ProfileSection(state = state, viewModel = viewModel, compact = compact)
        TastingNotesSection(state = state, viewModel = viewModel, compact = compact)

        Spacer(Modifier.height(if (compact) 18.dp else 28.dp))
    }
}

@Composable
private fun AiFillButton(isLoading: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.heightIn(min = 42.dp).clip(RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = Accent,
        border = BorderStroke(1.dp, Accent),
    ) {
        TextButton(
            onClick = onClick,
            enabled = !isLoading,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = Color.White,
                    strokeWidth = 2.dp,
                )
            } else {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Color.White)
            }
            Spacer(Modifier.width(7.dp))
            Text(
                stringResource(
                    if (isLoading) Res.string.action_filling else Res.string.action_fill_with_ai
                ),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AskYourAiButton(onClick: () -> Unit) {
    Surface(
        modifier = Modifier.heightIn(min = 42.dp).clip(RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = CardBackground.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, BorderRule),
    ) {
        TextButton(
            onClick = onClick,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = InkPrimary)
            Spacer(Modifier.width(7.dp))
            Text(
                stringResource(Res.string.action_ask_your_ai),
                color = InkPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ManualAiDialog(
    jsonDraft: String,
    onJsonChange: (String) -> Unit,
    onCopyPrompt: () -> Unit,
    onDismiss: () -> Unit,
    onReviewJson: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBackground,
        titleContentColor = InkPrimary,
        textContentColor = InkSecondary,
        title = {
            Text(
                stringResource(Res.string.wine_manual_ai_title),
                fontWeight = FontWeight.Bold,
                color = InkPrimary,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(Res.string.wine_manual_ai_prompt_copied),
                    color = InkSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
                OutlinedTextField(
                    value = jsonDraft,
                    onValueChange = onJsonChange,
                    label = {
                        Text(
                            stringResource(Res.string.wine_manual_ai_json_label),
                            color = InkSecondary,
                        )
                    },
                    minLines = 7,
                    maxLines = 12,
                    shape = RoundedCornerShape(16.dp),
                    colors =
                        OutlinedTextFieldDefaults.colors(
                            focusedTextColor = InkPrimary,
                            unfocusedTextColor = InkPrimary,
                            cursorColor = Accent,
                            focusedBorderColor = Accent,
                            unfocusedBorderColor = BorderRule,
                            focusedLabelColor = Accent,
                            unfocusedLabelColor = InkSecondary,
                            focusedContainerColor = CreamBackground,
                            unfocusedContainerColor = CreamBackground,
                        ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onReviewJson,
                enabled = jsonDraft.isNotBlank(),
                colors =
                    ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.White),
            ) {
                Icon(Icons.Filled.ContentPaste, contentDescription = null, tint = Color.White)
                Spacer(Modifier.width(7.dp))
                Text(stringResource(Res.string.action_review_json), color = Color.White)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = onCopyPrompt,
                    colors = ButtonDefaults.textButtonColors(contentColor = InkPrimary),
                ) {
                    Text(stringResource(Res.string.action_copy_prompt), color = InkPrimary)
                }
                TextButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.textButtonColors(contentColor = InkSecondary),
                ) {
                    Text(stringResource(Res.string.action_cancel), color = InkSecondary)
                }
            }
        },
    )
}

@Composable
private fun ScanNotice(text: String, color: Color, onDismiss: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = CardBackground,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = text,
                modifier = Modifier.weight(1f),
                color = color,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
            TextButton(onClick = onDismiss, contentPadding = PaddingValues(horizontal = 6.dp)) {
                Icon(Icons.Filled.Close, contentDescription = null, tint = InkSecondary)
            }
        }
    }
}

@Composable
private fun WinePhotoCandidateDialog(
    candidates: List<WinePhotoRecognitionCandidateDto>,
    onAdd: (WinePhotoRecognitionCandidateDto) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBackground,
        titleContentColor = InkPrimary,
        textContentColor = InkSecondary,
        title = {
            Text(
                stringResource(Res.string.wine_photo_candidates_title),
                fontWeight = FontWeight.Bold,
                color = InkPrimary,
            )
        },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    stringResource(Res.string.wine_photo_candidates_body),
                    color = InkSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
                candidates.forEach { candidate ->
                    WinePhotoCandidateCard(candidate = candidate, onAdd = { onAdd(candidate) })
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = InkSecondary),
            ) {
                Text(stringResource(Res.string.action_cancel), color = InkSecondary)
            }
        },
    )
}

@Composable
private fun WinePhotoCandidateCard(candidate: WinePhotoRecognitionCandidateDto, onAdd: () -> Unit) {
    val title =
        candidate.label?.takeIf { it.isNotBlank() }
            ?: candidate.name?.takeIf { it.isNotBlank() }
            ?: stringResource(Res.string.wine_photo_candidate_unknown)
    val typeLabel = candidate.type?.takeIf { it.isNotBlank() }?.let { wineTypeLabel(it) }
    val meta =
        listOfNotNull(
                candidate.producer?.takeIf { it.isNotBlank() },
                candidate.country?.takeIf { it.isNotBlank() },
                candidate.region?.takeIf { it.isNotBlank() },
                candidate.vintage?.takeIf { it.isNotBlank() },
                typeLabel,
            )
            .joinToString(" / ")

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = CreamBackground,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, color = InkPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            if (meta.isNotBlank()) {
                Text(meta, color = InkSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            }
            candidate.confidence?.let {
                Text(
                    stringResource(
                        Res.string.wine_photo_candidate_confidence,
                        "${(it * 100).roundToInt()}%",
                    ),
                    color = InkSecondary,
                    fontSize = 13.sp,
                )
            }
            CandidateTextList(
                title = stringResource(Res.string.wine_photo_candidate_evidence),
                items = candidate.evidence,
            )
            CandidateTextList(
                title = stringResource(Res.string.wine_photo_candidate_warnings),
                items = candidate.warnings,
            )
            Button(
                onClick = onAdd,
                colors =
                    ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.White),
            ) {
                Text(stringResource(Res.string.action_add_this_wine), color = Color.White)
            }
        }
    }
}

@Composable
private fun CandidateTextList(title: String, items: List<String>) {
    if (items.isEmpty()) return
    Text(title, color = InkPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    items.take(3).forEach { item ->
        Text(item, color = InkSecondary, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

@Composable
private fun WineEnrichmentReviewDialog(
    state: WineFormState,
    suggestion: WineEnrichmentResponseDto,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
) {
    val changes = enrichmentChanges(state, suggestion)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBackground,
        titleContentColor = InkPrimary,
        textContentColor = InkSecondary,
        title = {
            Text(
                stringResource(Res.string.wine_enrich_review_title),
                fontWeight = FontWeight.Bold,
                color = InkPrimary,
            )
        },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                suggestion.confidence?.let {
                    Text(
                        stringResource(
                            Res.string.wine_enrich_review_confidence,
                            "${(it * 100).roundToInt()}%",
                        ),
                        color = InkSecondary,
                        fontSize = 14.sp,
                    )
                }
                if (changes.isEmpty()) {
                    Text(stringResource(Res.string.wine_enrich_no_changes), color = InkSecondary)
                } else {
                    changes.forEach { change -> EnrichmentChangeRow(change) }
                }
                if (suggestion.warnings.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(Res.string.wine_enrich_review_warnings),
                        fontWeight = FontWeight.Bold,
                        color = InkPrimary,
                    )
                    suggestion.warnings.forEach { warning ->
                        Text(warning, color = InkSecondary, fontSize = 14.sp, lineHeight = 20.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onApply,
                enabled = changes.isNotEmpty(),
                colors =
                    ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.White),
            ) {
                Text(stringResource(Res.string.action_apply_suggestions), color = Color.White)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = InkSecondary),
            ) {
                Text(stringResource(Res.string.action_cancel), color = InkSecondary)
            }
        },
    )
}

@Composable
private fun EnrichmentChangeRow(change: EnrichmentChange) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = CreamBackground,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(change.label, fontWeight = FontWeight.Bold, color = InkPrimary, fontSize = 14.sp)
            Spacer(Modifier.height(4.dp))
            Text(
                change.current,
                color = InkSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                maxLines = 3,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                change.suggested,
                color = InkPrimary,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                maxLines = 5,
            )
        }
    }
}

private data class EnrichmentChange(val label: String, val current: String, val suggested: String)

@Composable
private fun enrichmentChanges(
    state: WineFormState,
    suggestion: WineEnrichmentResponseDto,
): List<EnrichmentChange> {
    val changes = mutableListOf<EnrichmentChange>()
    fun addText(label: String, current: String, suggested: String?) {
        val cleaned = suggested?.trim()?.takeIf { it.isNotBlank() } ?: return
        if (cleaned != current.trim()) {
            changes += EnrichmentChange(label, current.displayValue(), cleaned)
        }
    }
    fun addNumber(label: String, current: Int, suggested: Int?) {
        val value = suggested ?: return
        if (value != current) {
            changes += EnrichmentChange(label, current.toString(), value.toString())
        }
    }

    addText(stringResource(Res.string.field_name), state.name, suggestion.name)
    addText(stringResource(Res.string.field_producer), state.producer, suggestion.producer)
    addText(stringResource(Res.string.field_region), state.region, suggestion.region)
    addText(stringResource(Res.string.field_country), state.country, suggestion.country)
    suggestion.type
        ?.takeIf { it in wineTypeCodes && it != state.type }
        ?.let {
            changes +=
                EnrichmentChange(
                    label = stringResource(Res.string.sort_type),
                    current = wineTypeLabel(state.type),
                    suggested = wineTypeLabel(it),
                )
        }
    addText(stringResource(Res.string.field_vintage), state.vintage, suggestion.vintage)
    addNumber(stringResource(Res.string.profile_acidity), state.acidity, suggestion.organo?.acidity)
    addNumber(stringResource(Res.string.profile_tannin), state.tannin, suggestion.organo?.tannin)
    addNumber(stringResource(Res.string.profile_body), state.body, suggestion.organo?.body)
    addNumber(stringResource(Res.string.profile_fruit), state.fruit, suggestion.organo?.fruit)
    addNumber(stringResource(Res.string.profile_finish), state.finish, suggestion.organo?.finish)
    addText(stringResource(Res.string.field_nose), state.nose, suggestion.nose)
    addText(stringResource(Res.string.field_palate), state.palate, suggestion.palate)
    addText(stringResource(Res.string.field_pairings), state.pairings, suggestion.pairings)
    addText(stringResource(Res.string.field_notes), state.notes, suggestion.notes)
    return changes
}

private fun String.displayValue(): String = ifBlank { "-" }

@Composable
private fun WineHeroPhotoEditor(
    state: WineFormState,
    compact: Boolean,
    canScan: Boolean,
    isScanning: Boolean,
    onPicked: (PickedImage) -> Unit,
    onScanPicked: (PickedImage) -> Unit,
    onRemove: () -> Unit,
) {
    var pendingScan by remember { mutableStateOf(false) }
    val picker = rememberImagePickerLauncher { image ->
        if (pendingScan) {
            pendingScan = false
            onScanPicked(image)
        } else {
            onPicked(image)
        }
    }
    var showUrlDialog by remember { mutableStateOf(false) }

    if (showUrlDialog) {
        ImageUrlImportDialog(onDismiss = { showUrlDialog = false }, onPicked = onPicked)
    }

    val hasImage = state.image != null
    val height =
        when {
            hasImage && compact -> 230.dp
            hasImage -> 310.dp
            compact -> 150.dp
            else -> 172.dp
        }
    Surface(
        modifier = Modifier.fillMaxWidth().height(height),
        shape = RoundedCornerShape(if (compact) 24.dp else 30.dp),
        color = CreamBackground,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        Box(Modifier.fillMaxSize()) {
            EditableWineHeroImage(
                image = state.image,
                type = state.type,
                color = state.color,
                modifier = Modifier.fillMaxSize(),
                onRemove = onRemove,
            )
            if (state.image != null) {
                ImageRemoveOverlayButton(
                    onClick = onRemove,
                    modifier =
                        Modifier.align(Alignment.TopEnd).padding(if (compact) 10.dp else 14.dp),
                )
            }
            Row(
                modifier =
                    Modifier.align(Alignment.BottomStart)
                        .padding(if (compact) 12.dp else 16.dp)
                        .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ImageActionChip(
                    label = stringResource(Res.string.action_choose_image),
                    icon = Icons.Outlined.Image,
                    onClick = {
                        pendingScan = false
                        picker.pickFromLibrary()
                    },
                )
                ImageActionChip(
                    label = stringResource(Res.string.action_take_photo),
                    icon = Icons.Filled.PhotoCamera,
                    onClick = {
                        pendingScan = false
                        picker.takePhoto()
                    },
                )
                if (canScan) {
                    ImageActionChip(
                        label =
                            stringResource(
                                if (isScanning) Res.string.action_scanning
                                else Res.string.action_scan_bottle
                            ),
                        icon = Icons.Outlined.AutoAwesome,
                        onClick = {
                            pendingScan = true
                            picker.takePhoto()
                        },
                        accent = true,
                        enabled = !isScanning,
                        loading = isScanning,
                    )
                }
                ImageActionChip(
                    label = stringResource(Res.string.action_use_image_url),
                    icon = Icons.Filled.ContentPaste,
                    onClick = { showUrlDialog = true },
                )
                if (state.image != null) {
                    ImageActionChip(
                        label = stringResource(Res.string.action_remove_image),
                        icon = Icons.Filled.Close,
                        onClick = onRemove,
                    )
                }
            }
        }
    }
}

@Composable
private fun EditableWineHeroImage(
    image: EditableImage?,
    type: String,
    color: String,
    modifier: Modifier,
    onRemove: (() -> Unit)? = null,
) {
    when {
        image?.picked != null ->
            PickedImagePreview(
                image = image.picked,
                modifier = modifier,
                contentScale = ContentScale.Fit,
                onRemove = onRemove,
            )
        image?.existing != null ->
            RemoteImage(
                image = image.existing,
                modifier = modifier,
                contentScale = ContentScale.Fit,
                onRemove = onRemove,
            )
        else -> WineHeroPlaceholder(type = type, color = color, modifier = modifier)
    }
}

@Composable
private fun WineHeroPlaceholder(type: String, color: String, modifier: Modifier = Modifier) {
    val displayColor = wineFormDisplayColor(type, color)
    Box(
        modifier = modifier.background(displayColor.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier.size(72.dp).clip(CircleShape).background(displayColor.copy(alpha = 0.92f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.WineBar,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(36.dp),
            )
        }
    }
}

@Composable
private fun ImageActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    accent: Boolean = false,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    Surface(
        modifier = Modifier.heightIn(min = 42.dp).clip(RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = if (accent) Accent else CardBackground.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, if (accent) Accent else BorderRule),
    ) {
        TextButton(
            onClick = onClick,
            enabled = enabled,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = if (accent) Color.White else Accent,
                    strokeWidth = 2.dp,
                )
            } else {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (accent) Color.White else InkPrimary,
                )
            }
            Spacer(Modifier.width(7.dp))
            Text(
                label,
                color = if (accent) Color.White else InkPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun WineInformationSection(
    state: WineFormState,
    viewModel: WineFormViewModel,
    compact: Boolean,
    languageCode: String,
    onAskYourAi: () -> Unit,
) {
    SectionBand(
        title = stringResource(Res.string.section_wine_information),
        compact = compact,
        containerColor = CreamBackground,
        action = {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AskYourAiButton(onClick = onAskYourAi)
                AiFillButton(
                    isLoading = state.isEnriching,
                    onClick = { viewModel.enrich(languageCode) },
                )
            }
        },
    ) {
        state.enrichmentError?.let { Text(it.asString(), color = WineRed, fontSize = 13.sp) }
        EditorialTextField(
            value = state.name,
            onChange = { viewModel.update { copy(name = it) } },
            label = stringResource(Res.string.field_name),
            error = state.errors["name"],
        )
        Spacer(Modifier.height(12.dp))
        EditorialTextField(
            value = state.producer,
            onChange = { viewModel.update { copy(producer = it) } },
            label = stringResource(Res.string.field_producer),
            error = state.errors["producer"],
        )
        Spacer(Modifier.height(12.dp))
        if (compact) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EditorialTextField(
                    value = state.region,
                    onChange = { viewModel.update { copy(region = it) } },
                    label = stringResource(Res.string.field_region),
                    error = state.errors["region"],
                )
                EditorialTextField(
                    value = state.country,
                    onChange = { viewModel.update { copy(country = it) } },
                    label = stringResource(Res.string.field_country),
                    error = state.errors["country"],
                )
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                EditorialTextField(
                    value = state.region,
                    onChange = { viewModel.update { copy(region = it) } },
                    label = stringResource(Res.string.field_region),
                    error = state.errors["region"],
                    modifier = Modifier.weight(1f),
                )
                EditorialTextField(
                    value = state.country,
                    onChange = { viewModel.update { copy(country = it) } },
                    label = stringResource(Res.string.field_country),
                    error = state.errors["country"],
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        TypePicker(state = state, viewModel = viewModel)
        Spacer(Modifier.height(14.dp))
        if (compact) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EditorialTextField(
                    value = state.vintage,
                    onChange = { viewModel.update { copy(vintage = it) } },
                    label = stringResource(Res.string.field_vintage),
                )
                RatingPicker(
                    rating = state.rating,
                    onRating = { viewModel.update { copy(rating = it) } },
                )
                ColorPicker(state = state, viewModel = viewModel)
            }
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                EditorialTextField(
                    value = state.vintage,
                    onChange = { viewModel.update { copy(vintage = it) } },
                    label = stringResource(Res.string.field_vintage),
                    modifier = Modifier.weight(0.8f),
                )
                Box(Modifier.weight(0.9f).padding(top = 6.dp)) {
                    RatingPicker(
                        rating = state.rating,
                        onRating = { viewModel.update { copy(rating = it) } },
                    )
                }
                ColorPicker(state = state, viewModel = viewModel, modifier = Modifier.weight(1.8f))
            }
        }
    }
}

@Composable
private fun TypePicker(state: WineFormState, viewModel: WineFormViewModel) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        wineTypeCodes.forEach { type ->
            val selected = type == state.type
            val label = wineTypeLabel(type)
            Surface(
                modifier =
                    Modifier.clickable {
                        viewModel.update { copy(type = type, color = presetColors(type).first()) }
                    },
                shape = CircleShape,
                color = if (selected) Accent else CreamBackground,
                border = if (selected) null else BorderStroke(1.dp, BorderRule),
            ) {
                Text(
                    label,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    color = if (selected) Color.White else InkTertiary,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ColorPicker(
    state: WineFormState,
    viewModel: WineFormViewModel,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            presetColors(state.type).forEach { color ->
                Box(
                    modifier =
                        Modifier.size(30.dp)
                            .clip(CircleShape)
                            .background(parseHexColor(color))
                            .clickable { viewModel.update { copy(color = color) } }
                )
            }
            Box(
                Modifier.size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(wineFormDisplayColor(state.type, state.color))
            )
        }
        EditorialTextField(
            value = state.color,
            onChange = { viewModel.update { copy(color = it) } },
            label = stringResource(Res.string.field_hex),
            error = state.errors["color"],
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ProfileSection(state: WineFormState, viewModel: WineFormViewModel, compact: Boolean) {
    EditorialFormSection(
        title = stringResource(Res.string.section_organoleptic_profile),
        compact = compact,
    ) {
        SliderRow(stringResource(Res.string.profile_acidity), state.acidity) {
            viewModel.update { copy(acidity = it) }
        }
        SliderRow(stringResource(Res.string.profile_tannin), state.tannin) {
            viewModel.update { copy(tannin = it) }
        }
        SliderRow(stringResource(Res.string.profile_body), state.body) {
            viewModel.update { copy(body = it) }
        }
        SliderRow(stringResource(Res.string.profile_fruit), state.fruit) {
            viewModel.update { copy(fruit = it) }
        }
        SliderRow(stringResource(Res.string.profile_finish), state.finish) {
            viewModel.update { copy(finish = it) }
        }
    }
}

@Composable
private fun SliderRow(label: String, value: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(0.8f), fontSize = 13.sp, color = InkTertiary)
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt().coerceIn(0, 5)) },
            valueRange = 0f..5f,
            steps = 4,
            modifier = Modifier.weight(1.8f),
        )
        Text(
            "$value",
            modifier = Modifier.weight(0.2f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = InkPrimary,
        )
    }
}

@Composable
private fun TastingNotesSection(
    state: WineFormState,
    viewModel: WineFormViewModel,
    compact: Boolean,
) {
    EditorialFormSection(
        title = stringResource(Res.string.section_tasting_notes),
        compact = compact,
    ) {
        EditorialTextField(
            value = state.nose,
            onChange = { viewModel.update { copy(nose = it) } },
            label = stringResource(Res.string.field_nose),
        )
        Spacer(Modifier.height(12.dp))
        EditorialTextField(
            value = state.palate,
            onChange = { viewModel.update { copy(palate = it) } },
            label = stringResource(Res.string.field_palate),
        )
        Spacer(Modifier.height(12.dp))
        EditorialTextField(
            value = state.pairings,
            onChange = { viewModel.update { copy(pairings = it) } },
            label = stringResource(Res.string.field_pairings),
        )
        Spacer(Modifier.height(12.dp))
        EditorialTextField(
            value = state.notes,
            onChange = { viewModel.update { copy(notes = it) } },
            label = stringResource(Res.string.field_notes),
            minLines = 3,
        )
    }
}

private fun wineFormDisplayColor(type: String, color: String): Color =
    if (type == "rose") RoseDisplay else parseHexColor(color)

private fun presetColors(type: String): List<String> =
    when (type) {
        "white" -> listOf("#c9a961", "#d4b45c", "#c9b35c")
        "rose" -> listOf("#d85c94", "#f08bb6", "#c94682")
        "sparkling" -> listOf("#e0c882", "#c9a961")
        else -> listOf("#7a1818", "#8b2232", "#6b1a1a")
    }

package com.mirabelle.app.ui.recipes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mirabelle.app.i18n.LanguageState
import com.mirabelle.app.theme.*
import com.mirabelle.app.ui.components.EditorialPageScaffold
import com.mirabelle.app.ui.components.MirabellePrimaryActionButton
import com.mirabelle.app.ui.components.RemoteImage
import com.mirabelle.shared.dto.ImageDto
import com.mirabelle.shared.dto.RecipeImageCandidateDto
import mirabelle.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun RecipeImageSearchScreen(
    onDone: () -> Unit,
    viewModel: RecipeImageSearchViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val language = LanguageState.current.code
    LaunchedEffect(language, state.searching, state.saving) { viewModel.load(language) }
    EditorialPageScaffold { compact ->
        Text(
            stringResource(Res.string.recipe_images_title),
            style = MaterialTheme.typography.headlineMedium,
            fontFamily = FontFamily.Serif,
            color = InkPrimary,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(Res.string.recipe_images_hint),
            color = InkSecondary,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(16.dp))
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MirabellePrimaryActionButton(
                label = stringResource(Res.string.recipe_images_search),
                icon = Icons.Outlined.Search,
                enabled =
                    !state.loading &&
                        !state.searching &&
                        state.available &&
                        state.rows.any {
                            !it.finished &&
                                !it.searched &&
                                it.savingCandidate == null &&
                                it.query.isNotBlank()
                        },
                onClick = { viewModel.search() },
            )
            TextButton(
                enabled = !state.saving,
                onClick = {
                    viewModel.close()
                    onDone()
                },
            ) {
                Text(stringResource(Res.string.recipe_images_close))
            }
            if (state.searching)
                TextButton(onClick = viewModel::cancel) {
                    Text(stringResource(Res.string.recipe_images_stop))
                }
        }
        Spacer(Modifier.height(12.dp))
        if (state.loading || state.searching)
            LinearProgressIndicator(Modifier.fillMaxWidth(), color = Accent)
        Text(
            stringResource(
                Res.string.recipe_images_progress,
                state.rows.count { it.searched }.toString(),
                state.rows.size.toString(),
                state.rows.count { it.recipe.image != null }.toString(),
            ),
            style = MaterialTheme.typography.labelMedium,
            color = InkSecondary,
        )
        state.error?.let {
            ImageSearchMessage(it)
            if (state.rows.isEmpty() && !state.loading)
                TextButton(onClick = { viewModel.load(language) }) {
                    Text(stringResource(Res.string.action_retry))
                }
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (state.rows.isEmpty() && !state.loading && state.error == null)
                item { Text(stringResource(Res.string.recipe_images_empty)) }
            items(state.rows, key = { it.recipe.id }) { row ->
                val changeFocus = remember { FocusRequester() }
                LaunchedEffect(row.focusChange) {
                    if (row.focusChange) {
                        changeFocus.requestFocus()
                        viewModel.focusHandled(row.recipe.id)
                    }
                }
                Surface(
                    Modifier.fillMaxWidth(),
                    color = CardBackground,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, BorderRule),
                ) {
                    Column(
                        Modifier.padding(if (compact) 12.dp else 20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            row.recipe.name,
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = FontFamily.Serif,
                            color = InkPrimary,
                        )
                        if (row.recipe.image != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                RemoteImage(
                                    row.recipe.image,
                                    Modifier.size(80.dp).clip(RoundedCornerShape(12.dp)),
                                    contentDescription = row.recipe.name,
                                    contentScale = ContentScale.Crop,
                                )
                                Column(Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            Icons.Outlined.Check,
                                            null,
                                            tint = Accent,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            stringResource(Res.string.recipe_images_current),
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                    if (row.outcome == "saved") ImageSearchMessage("saved")
                                    TextButton(
                                        modifier = Modifier.focusRequester(changeFocus),
                                        enabled =
                                            !row.searching &&
                                                row.savingCandidate == null &&
                                                row.outcome !in
                                                    setOf("recipe_deleted", "cover_refresh_failed"),
                                        onClick = {
                                            viewModel.changePhoto(row.recipe.id, !row.editing)
                                        },
                                    ) {
                                        Text(
                                            stringResource(
                                                if (row.editing) Res.string.recipe_images_keep
                                                else Res.string.recipe_images_change
                                            )
                                        )
                                    }
                                }
                            }
                        }
                        if (row.outcome != null && row.outcome != "saved")
                            ImageSearchMessage(row.outcome)
                        if (row.recipe.image == null || row.editing) {
                            if (!row.finished) {
                                BoxWithConstraints {
                                    val field: @Composable (Modifier) -> Unit = { modifier ->
                                        OutlinedTextField(
                                            row.query,
                                            { viewModel.query(row.recipe.id, it) },
                                            modifier = modifier,
                                            enabled =
                                                !state.loading &&
                                                    !row.searching &&
                                                    row.savingCandidate == null,
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            label = {
                                                Text(stringResource(Res.string.recipe_images_query))
                                            },
                                        )
                                    }
                                    val search: @Composable () -> Unit = {
                                        MirabellePrimaryActionButton(
                                            label =
                                                stringResource(Res.string.recipe_images_search_one),
                                            icon = Icons.Outlined.Search,
                                            enabled =
                                                !state.loading &&
                                                    !state.searching &&
                                                    state.available &&
                                                    row.savingCandidate == null &&
                                                    row.query.isNotBlank(),
                                            onClick = { viewModel.search(row.recipe.id) },
                                        )
                                    }
                                    if (maxWidth < 600.dp)
                                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                            field(Modifier.fillMaxWidth())
                                            search()
                                        }
                                    else
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            field(Modifier.weight(1f))
                                            search()
                                        }
                                }
                            }
                            if (row.searching)
                                LinearProgressIndicator(Modifier.fillMaxWidth(), color = Accent)
                            if (!row.finished && row.candidates.isNotEmpty()) {
                                BoxWithConstraints {
                                    val columns =
                                        if (maxWidth < 280.dp) 1
                                        else (maxWidth.value / 200).toInt().coerceIn(2, 4)
                                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                        row.candidates.chunked(columns).forEach { candidates ->
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                candidates.forEach { candidate ->
                                                    ImageCandidate(
                                                        candidate,
                                                        row.recipe.name,
                                                        saving =
                                                            row.savingCandidate == candidate.id,
                                                        current =
                                                            row.savedCandidate == candidate.id,
                                                        enabled =
                                                            !state.loading &&
                                                                !row.searching &&
                                                                row.savingCandidate == null &&
                                                                row.outcome !=
                                                                    "candidate_expired" &&
                                                                row.savedCandidate != candidate.id,
                                                        modifier = Modifier.weight(1f),
                                                        onSave = {
                                                            viewModel.save(
                                                                row.recipe.id,
                                                                candidate.id,
                                                            )
                                                        },
                                                    )
                                                }
                                                repeat(columns - candidates.size) {
                                                    Spacer(Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (state.remaining > 0)
                item {
                    TextButton(
                        enabled = !state.loading && !state.searching && !state.saving,
                        onClick = { viewModel.load(language, next = true) },
                    ) {
                        Text(
                            stringResource(
                                Res.string.recipe_images_next,
                                state.remaining.toString(),
                            )
                        )
                    }
                }
        }
    }
}

@Composable
private fun ImageCandidate(
    candidate: RecipeImageCandidateDto,
    recipeName: String,
    saving: Boolean,
    current: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onSave: () -> Unit,
) {
    val uri = LocalUriHandler.current
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val hovered by interactions.collectIsHoveredAsState()
    val shape = RoundedCornerShape(12.dp)
    val saveLabel = stringResource(Res.string.recipe_images_save_photo, recipeName, candidate.title)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier.fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(shape)
                .border(
                    if (saving || current || focused || hovered) 3.dp else 1.dp,
                    if (saving || current || focused || hovered) Accent else BorderRule,
                    shape,
                )
                .hoverable(interactions, enabled)
                .clickable(
                    interactionSource = interactions,
                    indication = androidx.compose.foundation.LocalIndication.current,
                    enabled = enabled,
                    role = Role.Button,
                    onClickLabel = saveLabel,
                    onClick = onSave,
                )
        ) {
            RemoteImage(
                ImageDto(candidate.id, candidate.previewUrl),
                Modifier.fillMaxSize(),
                contentDescription = saveLabel,
                contentScale = ContentScale.Crop,
            )
            if (saving || current)
                Surface(
                    Modifier.align(Alignment.BottomCenter).padding(8.dp),
                    color = CardBackground,
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (saving)
                            CircularProgressIndicator(
                                Modifier.size(16.dp),
                                color = Accent,
                                strokeWidth = 2.dp,
                            )
                        else Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = Accent)
                        Text(
                            stringResource(
                                if (saving) Res.string.recipe_images_saving
                                else Res.string.recipe_images_current
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
        }
        Text(
            candidate.title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall,
            color = InkSecondary,
        )
        TextButton(
            onClick = { runCatching { uri.openUri(candidate.sourceUrl) } },
            contentPadding = PaddingValues(horizontal = 0.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                candidate.sourceUrl.substringAfter("://").substringBefore("/").removePrefix("www."),
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium,
            )
            Icon(
                Icons.AutoMirrored.Outlined.OpenInNew,
                stringResource(Res.string.recipe_images_source),
                Modifier.padding(start = 4.dp).size(14.dp),
            )
        }
    }
}

@Composable
private fun ImageSearchMessage(code: String) {
    val resource =
        when (code) {
            "saved" -> Res.string.recipe_images_saved
            "no_results" -> Res.string.recipe_images_no_results
            "image_already_present" -> Res.string.recipe_images_already_present
            "recipe_deleted" -> Res.string.recipe_images_deleted
            "cover_changed" -> Res.string.recipe_images_cover_changed
            "cover_refresh_failed" -> Res.string.recipe_images_cover_refresh_failed
            "budget_exhausted" -> Res.string.recipe_images_budget
            "rate_limited" -> Res.string.recipe_images_rate
            "candidate_expired" -> Res.string.recipe_images_expired
            "not_configured",
            "disabled",
            "storage_rights_required" -> Res.string.recipe_images_disabled
            else -> Res.string.recipe_images_failed
        }
    Text(
        stringResource(resource),
        color = InkSecondary,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

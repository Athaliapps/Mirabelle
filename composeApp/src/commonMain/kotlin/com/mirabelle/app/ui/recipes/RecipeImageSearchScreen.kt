package com.mirabelle.app.ui.recipes

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.mirabelle.app.i18n.LanguageState
import com.mirabelle.app.theme.BorderRule
import com.mirabelle.app.theme.CreamBackground
import com.mirabelle.app.ui.components.EditorialPageScaffold
import com.mirabelle.app.ui.components.RemoteImage
import com.mirabelle.shared.dto.ImageDto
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
    val uri = LocalUriHandler.current
    LaunchedEffect(language) { viewModel.load(language) }
    EditorialPageScaffold { _ ->
        Text(
            stringResource(Res.string.recipe_images_title),
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(stringResource(Res.string.recipe_images_hint))
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TextButton(
                onClick = {
                    viewModel.close()
                    onDone()
                }
            ) {
                Text(stringResource(Res.string.recipe_images_close))
            }
            com.mirabelle.app.ui.components.MirabellePrimaryActionButton(
                label = stringResource(Res.string.recipe_images_search),
                icon = androidx.compose.material.icons.Icons.Outlined.Search,
                enabled = !state.busy && state.available && state.rows.isNotEmpty(),
                onClick = { viewModel.search() },
            )
            com.mirabelle.app.ui.components.MirabellePrimaryActionButton(
                label = stringResource(Res.string.recipe_images_apply),
                icon = androidx.compose.material.icons.Icons.Outlined.Check,
                enabled = !state.busy && state.rows.any { it.selected != null },
                onClick = viewModel::apply,
            )
            if (state.busy)
                TextButton(onClick = viewModel::cancel) {
                    Text(stringResource(Res.string.recipe_images_stop))
                }
        }
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(
            stringResource(
                Res.string.recipe_images_progress,
                state.rows.count { it.searched }.toString(),
                state.rows.size.toString(),
                state.rows.count { it.outcome == "saved" }.toString(),
            )
        )
        state.error?.let { ImageSearchMessage(it) }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (state.rows.isEmpty() && !state.busy)
                item { Text(stringResource(Res.string.recipe_images_empty)) }
            items(state.rows, key = { it.recipe.id }) { row ->
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CreamBackground),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderRule),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
                ) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(row.recipe.name, style = MaterialTheme.typography.titleLarge)
                        if (state.activeId == row.recipe.id)
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        if (row.outcome != "saved") {
                            OutlinedTextField(
                                row.query,
                                { viewModel.query(row.recipe.id, it) },
                                enabled = !state.busy,
                                label = { Text(stringResource(Res.string.recipe_images_query)) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(
                                    enabled =
                                        !state.busy && state.available && row.query.isNotBlank(),
                                    onClick = { viewModel.search(row.recipe.id) },
                                ) {
                                    Text(stringResource(Res.string.recipe_images_search_one))
                                }
                                TextButton(
                                    enabled = !state.busy,
                                    onClick = { viewModel.select(row.recipe.id, null) },
                                ) {
                                    Text(stringResource(Res.string.recipe_images_skip))
                                }
                            }
                        }
                        row.outcome?.let { ImageSearchMessage(it) }
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            row.candidates.forEach { candidate ->
                                Column(Modifier.width(220.dp)) {
                                    RemoteImage(
                                        ImageDto(candidate.id, candidate.previewUrl),
                                        modifier = Modifier.width(220.dp).height(150.dp),
                                        contentDescription = candidate.title,
                                    )
                                    Text(candidate.title, maxLines = 2)
                                    Text(
                                        candidate.sourceUrl
                                            .substringAfter("://")
                                            .substringBefore("/"),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                    )
                                    TextButton(
                                        onClick = {
                                            runCatching { uri.openUri(candidate.sourceUrl) }
                                        }
                                    ) {
                                        Text(stringResource(Res.string.recipe_images_source))
                                    }
                                    Row {
                                        RadioButton(
                                            selected = row.selected == candidate.id,
                                            enabled = !state.busy,
                                            onClick = {
                                                viewModel.select(row.recipe.id, candidate.id)
                                            },
                                        )
                                        TextButton(
                                            enabled = !state.busy,
                                            onClick = {
                                                viewModel.select(row.recipe.id, candidate.id)
                                            },
                                        ) {
                                            Text(stringResource(Res.string.recipe_images_select))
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
                        enabled = !state.busy && state.rows.none { it.selected != null },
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
private fun ImageSearchMessage(code: String) {
    val resource =
        when (code) {
            "saved" -> Res.string.recipe_images_saved
            "skipped" -> Res.string.recipe_images_skipped
            "no_results" -> Res.string.recipe_images_no_results
            "image_already_present" -> Res.string.recipe_images_already_present
            "recipe_deleted" -> Res.string.recipe_images_deleted
            "budget_exhausted" -> Res.string.recipe_images_budget
            "rate_limited" -> Res.string.recipe_images_rate
            "candidate_expired" -> Res.string.recipe_images_expired
            "not_configured",
            "disabled",
            "storage_rights_required" -> Res.string.recipe_images_disabled
            else -> Res.string.recipe_images_failed
        }
    Text(stringResource(resource))
}

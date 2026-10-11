package com.mirabelle.app.ui.recipes

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mirabelle.app.i18n.asString
import com.mirabelle.app.platform.supportsPullToRefresh
import com.mirabelle.app.theme.*
import com.mirabelle.app.ui.components.ConfirmDeleteDialog
import com.mirabelle.app.ui.components.EditorialPageScaffold
import com.mirabelle.app.ui.components.EmptyState
import com.mirabelle.app.ui.components.ErrorCard
import com.mirabelle.app.ui.components.MirabelleGrid
import com.mirabelle.app.ui.components.MirabelleListHeader
import com.mirabelle.app.ui.components.MirabellePrimaryActionButton
import com.mirabelle.app.ui.components.MirabelleSearchField
import com.mirabelle.shared.dto.RecipeDto
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.action_new_recipe
import mirabelle.composeapp.generated.resources.empty_recipes
import mirabelle.composeapp.generated.resources.nav_recipes
import mirabelle.composeapp.generated.resources.recipe_delete_body
import mirabelle.composeapp.generated.resources.recipe_delete_title
import mirabelle.composeapp.generated.resources.recipe_images_action
import mirabelle.composeapp.generated.resources.recipe_search_placeholder
import mirabelle.composeapp.generated.resources.recipes_empty_hint
import mirabelle.composeapp.generated.resources.recipes_empty_title
import mirabelle.composeapp.generated.resources.recipes_no_results_hint
import mirabelle.composeapp.generated.resources.recipes_no_results_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun RecipeListScreen(
    refreshKey: Int,
    onRecipeTap: (String) -> Unit,
    onNewRecipe: () -> Unit,
    onFindImages: () -> Unit,
    onEdit: (String) -> Unit,
    viewModel: RecipeListViewModel = koinViewModel(),
) {
    val uiState by viewModel.state.collectAsState()

    LaunchedEffect(refreshKey) {
        if (refreshKey > 0) {
            viewModel.retry()
        }
    }

    val content: @Composable () -> Unit = {
        RecipesColumnList(uiState, viewModel, onRecipeTap, onNewRecipe, onFindImages, onEdit)
    }

    if (supportsPullToRefresh) {
        PullToRefreshBox(
            isRefreshing = uiState.isLoading,
            onRefresh = viewModel::retry,
            modifier = Modifier.fillMaxSize(),
        ) {
            content()
        }
    } else {
        Box(modifier = Modifier.fillMaxSize()) { content() }
    }
}

@Composable
fun RecipesColumnList(
    uiState: RecipeListUiState,
    viewModel: RecipeListViewModel,
    onRecipeTap: (String) -> Unit,
    onNewRecipe: () -> Unit,
    onFindImages: () -> Unit,
    onEdit: (String) -> Unit,
) {
    var recipeToDelete by remember { mutableStateOf<RecipeDto?>(null) }

    recipeToDelete?.let { recipe ->
        ConfirmDeleteDialog(
            title = stringResource(Res.string.recipe_delete_title),
            body = stringResource(Res.string.recipe_delete_body, recipe.name),
            onConfirm = {
                viewModel.deleteRecipe(recipe.id)
                recipeToDelete = null
            },
            onDismiss = { recipeToDelete = null },
        )
    }

    EditorialPageScaffold { compact ->
        val columns = if (compact) 1 else 2
        val surfacePadding = if (compact) 18.dp else 28.dp

        RecipeListHeader(
            query = uiState.searchQuery,
            onQueryChange = viewModel::onSearchQueryChanged,
            onNewRecipe = onNewRecipe,
            compact = compact,
        )

        TextButton(onClick = onFindImages, enabled = uiState.missingImageCount > 0) {
            Text(
                stringResource(
                    Res.string.recipe_images_action,
                    uiState.missingImageCount.toString(),
                )
            )
        }
        Spacer(Modifier.height(if (compact) 18.dp else 24.dp))

        when {
            uiState.isLoading -> {
                MirabelleGrid(
                    columns = columns,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalSpacing = 24.dp,
                ) {
                    items(6) { RecipeCardSkeleton(compact = compact) }
                }
            }

            uiState.error != null -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(1),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = surfacePadding),
                ) {
                    item {
                        ErrorCard(
                            message = uiState.error.asString(),
                            onRetry = viewModel::retry,
                            modifier = Modifier.fillMaxWidth().height(420.dp),
                        )
                    }
                }
            }

            uiState.recipes.isEmpty() -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(1),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = surfacePadding),
                ) {
                    item {
                        val isEmptySearch = uiState.searchQuery.isBlank()
                        EmptyState(
                            title =
                                if (isEmptySearch) stringResource(Res.string.recipes_empty_title)
                                else
                                    stringResource(
                                        Res.string.recipes_no_results_title,
                                        uiState.searchQuery,
                                    ),
                            hint =
                                if (isEmptySearch) stringResource(Res.string.recipes_empty_hint)
                                else stringResource(Res.string.recipes_no_results_hint),
                            modifier = Modifier.fillMaxWidth().height(420.dp),
                            image = if (isEmptySearch) Res.drawable.empty_recipes else null,
                            icon =
                                if (isEmptySearch) Icons.Outlined.RestaurantMenu
                                else Icons.Outlined.Search,
                        )
                    }
                }
            }

            else -> {
                MirabelleGrid(
                    columns = columns,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalSpacing = 24.dp,
                ) {
                    items(uiState.recipes, key = { it.id }) { recipe ->
                        RecipeCard(
                            recipe = recipe,
                            onClick = { onRecipeTap(recipe.id) },
                            onEdit = { onEdit(recipe.id) },
                            onDelete = { recipeToDelete = recipe },
                            compact = compact,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecipeListHeader(
    query: String,
    onQueryChange: (String) -> Unit,
    onNewRecipe: () -> Unit,
    compact: Boolean,
) {
    MirabelleListHeader(
        title = stringResource(Res.string.nav_recipes),
        compact = compact,
        controlMaxWidth = 460.dp,
        control = { modifier ->
            MirabelleSearchField(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = stringResource(Res.string.recipe_search_placeholder),
                modifier = modifier,
            )
        },
        action = { modifier ->
            MirabellePrimaryActionButton(
                label = stringResource(Res.string.action_new_recipe),
                onClick = onNewRecipe,
                modifier = modifier,
            )
        },
    )
}

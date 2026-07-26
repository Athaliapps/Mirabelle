package com.mirabelle.app.ui.shopping

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.LocalBar
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.WineBar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirabelle.app.i18n.asString
import com.mirabelle.app.theme.Accent
import com.mirabelle.app.theme.AccentLight
import com.mirabelle.app.theme.Background
import com.mirabelle.app.theme.BorderRule
import com.mirabelle.app.theme.CardBackground
import com.mirabelle.app.theme.CreamBackground
import com.mirabelle.app.theme.GreenCheck
import com.mirabelle.app.theme.InkPrimary
import com.mirabelle.app.theme.InkSecondary
import com.mirabelle.app.theme.InkTertiary
import com.mirabelle.app.theme.ShoppingDarkBorder
import com.mirabelle.app.theme.ShoppingDarkPanel
import com.mirabelle.app.ui.components.ActionDock
import com.mirabelle.app.ui.components.CompactMetric
import com.mirabelle.app.ui.components.EmptyState
import com.mirabelle.app.ui.components.ErrorCard
import com.mirabelle.app.ui.components.MirabelleListHeader
import com.mirabelle.app.ui.components.MirabellePrimaryActionButton
import com.mirabelle.app.ui.components.MirabelleSecondaryActionButton
import com.mirabelle.app.ui.components.MirabelleStepper
import com.mirabelle.app.ui.components.RitualCheckRow
import com.mirabelle.app.ui.components.RitualModeScaffold
import com.mirabelle.app.ui.components.SectionBand
import com.mirabelle.app.ui.components.capitalizeFirstLetterForDisplay
import com.mirabelle.app.ui.wine.joinWineParts
import com.mirabelle.shared.dto.CocktailDto
import com.mirabelle.shared.dto.ExtraItemDto
import com.mirabelle.shared.dto.MergedShoppingListDto
import com.mirabelle.shared.dto.RecipeDto
import com.mirabelle.shared.dto.SelectedCocktailDto
import com.mirabelle.shared.dto.SelectedRecipeDto
import com.mirabelle.shared.dto.SelectedWineDto
import com.mirabelle.shared.dto.ShoppingItemDto
import com.mirabelle.shared.dto.ShoppingListModeDto
import com.mirabelle.shared.dto.ShoppingWineItemDto
import com.mirabelle.shared.dto.WineDto
import com.mirabelle.shared.usecase.ScaleIngredientsUseCase
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.action_add
import mirabelle.composeapp.generated.resources.action_clear_bought
import mirabelle.composeapp.generated.resources.action_clear_shopping_list
import mirabelle.composeapp.generated.resources.action_done
import mirabelle.composeapp.generated.resources.action_edit
import mirabelle.composeapp.generated.resources.empty_shopping
import mirabelle.composeapp.generated.resources.error_generic
import mirabelle.composeapp.generated.resources.section_extra
import mirabelle.composeapp.generated.resources.section_from_cocktails
import mirabelle.composeapp.generated.resources.section_from_recipes
import mirabelle.composeapp.generated.resources.section_from_wines
import mirabelle.composeapp.generated.resources.shopping_add_item_placeholder
import mirabelle.composeapp.generated.resources.shopping_empty_hint
import mirabelle.composeapp.generated.resources.shopping_empty_title
import mirabelle.composeapp.generated.resources.shopping_grouped_by_ingredient
import mirabelle.composeapp.generated.resources.shopping_grouped_by_source
import mirabelle.composeapp.generated.resources.shopping_mode_by_ingredient
import mirabelle.composeapp.generated.resources.shopping_mode_by_recipe
import mirabelle.composeapp.generated.resources.shopping_no_cocktails_selected
import mirabelle.composeapp.generated.resources.shopping_no_recipes_selected
import mirabelle.composeapp.generated.resources.shopping_no_wines_selected
import mirabelle.composeapp.generated.resources.shopping_progress
import mirabelle.composeapp.generated.resources.shopping_setup_title
import mirabelle.composeapp.generated.resources.shopping_summary_bought
import mirabelle.composeapp.generated.resources.shopping_summary_cocktails
import mirabelle.composeapp.generated.resources.shopping_summary_items
import mirabelle.composeapp.generated.resources.shopping_summary_recipes
import mirabelle.composeapp.generated.resources.shopping_summary_wines
import mirabelle.composeapp.generated.resources.shopping_title
import mirabelle.composeapp.generated.resources.shopping_wines_for_dinner
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ShoppingListScreen(refreshKey: Int = 0, viewModel: ShoppingListViewModel = koinViewModel()) {
    val uiState by viewModel.state.collectAsState()

    LaunchedEffect(refreshKey) {
        if (refreshKey > 0) {
            viewModel.retry()
        }
    }

    when {
        uiState.isLoading -> {
            Box(
                Modifier.fillMaxSize().background(Background),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = Accent)
            }
        }
        uiState.error != null && uiState.allRecipes.isEmpty() -> {
            Box(
                Modifier.fillMaxSize().background(Background),
                contentAlignment = Alignment.Center,
            ) {
                ErrorCard(
                    message = uiState.error?.asString() ?: stringResource(Res.string.error_generic),
                    onRetry = viewModel::retry,
                )
            }
        }
        else -> ShoppingListContent(uiState = uiState, viewModel = viewModel)
    }
}

@Composable
private fun ShoppingListContent(uiState: ShoppingListUiState, viewModel: ShoppingListViewModel) {
    val mergedList = uiState.mergedList
    val visibleKeys = visibleShoppingKeys(uiState, mergedList)
    val checkedRecipeItems = visibleKeys.count { itemKey -> itemKey in uiState.checkedItems }
    val checkedExtras = uiState.extraItems.count { it.checked }
    val checkedTotal = checkedRecipeItems + checkedExtras
    val visibleTotal = visibleKeys.size + uiState.extraItems.size
    val hasShoppingContent = mergedList != null || uiState.extraItems.isNotEmpty()
    var isSetupExpanded by remember(hasShoppingContent) { mutableStateOf(!hasShoppingContent) }
    val canClearShoppingList =
        uiState.selectedRecipes.isNotEmpty() ||
            uiState.selectedCocktails.isNotEmpty() ||
            uiState.selectedWines.isNotEmpty() ||
            uiState.extraItems.isNotEmpty() ||
            uiState.removedItems.isNotEmpty()

    RitualModeScaffold(
        header = { compact ->
            ShoppingListHeader(
                checked = checkedTotal,
                canClearShoppingList = canClearShoppingList,
                hasShoppingContent = hasShoppingContent,
                compact = compact,
                onClearBought = viewModel::onClearBought,
                onClearShoppingList = viewModel::onClearShoppingList,
            )
        },
        dock = { compact ->
            if (hasShoppingContent) {
                ShoppingRitualDock(
                    checked = checkedTotal,
                    total = visibleTotal,
                    compact = compact,
                    canClearShoppingList = canClearShoppingList,
                    onClearBought = viewModel::onClearBought,
                    onClearShoppingList = viewModel::onClearShoppingList,
                )
            }
        },
    ) { compact ->
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 14.dp else 18.dp),
        ) {
            if (uiState.error != null) {
                item(key = "soft-error") {
                    Text(
                        uiState.error.asString(),
                        color = Accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            item(key = "shopping-summary") {
                ShoppingSummaryGrid(
                    total = visibleTotal,
                    checked = checkedTotal,
                    recipes = uiState.selectedRecipes.size,
                    cocktails = uiState.selectedCocktails.size,
                    wines = uiState.selectedWines.size,
                    compact = compact,
                )
            }

            item(key = "setup") {
                ShoppingSetupPanel(
                    compact = compact,
                    isExpanded = isSetupExpanded,
                    onToggleExpanded = { isSetupExpanded = !isSetupExpanded },
                    uiState = uiState,
                    viewModel = viewModel,
                )
            }

            if (mergedList != null) {
                item(key = "mode-toggle") {
                    ShoppingModeToggle(
                        mode = uiState.mode,
                        onModeChanged = viewModel::onModeChanged,
                    )
                }

                if (uiState.mode == ShoppingListModeDto.PerRecipe) {
                    item(key = "grouped-by-recipe") {
                        GroupedByRecipePanel(
                            mergedList = mergedList,
                            selectedRecipes = uiState.selectedRecipes,
                            checkedItems = uiState.checkedItems,
                            removedItems = uiState.removedItems,
                            onItemChecked = viewModel::onItemChecked,
                            onServingsChanged = viewModel::onRecipeServingsChanged,
                        )
                    }
                } else {
                    item(key = "grouped-by-ingredient") {
                        GroupedByIngredientPanel(
                            mergedList = mergedList,
                            checkedItems = uiState.checkedItems,
                            removedItems = uiState.removedItems,
                            onItemChecked = viewModel::onItemChecked,
                        )
                    }
                }

                if (mergedList.wines.isNotEmpty()) {
                    item(key = "wine-panel") {
                        WineShoppingPanel(
                            wines = mergedList.wines,
                            checkedItems = uiState.checkedItems,
                            removedItems = uiState.removedItems,
                            onItemChecked = viewModel::onItemChecked,
                        )
                    }
                }
            }

            if (uiState.extraItems.isNotEmpty()) {
                item(key = "extra-panel") {
                    ShoppingPanel(title = stringResource(Res.string.section_extra)) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            uiState.extraItems.forEachIndexed { index, extra ->
                                ExtraItemRow(
                                    item = extra,
                                    onChecked = { viewModel.onExtraItemChecked(index) },
                                )
                            }
                        }
                    }
                }
            }

            item(key = "add-extra") { AddExtraItemRow(onAdd = viewModel::onAddExtra) }

            if (
                uiState.selectedRecipes.isEmpty() &&
                    uiState.selectedCocktails.isEmpty() &&
                    uiState.selectedWines.isEmpty() &&
                    uiState.extraItems.isEmpty()
            ) {
                item(key = "empty") {
                    EmptyState(
                        title = stringResource(Res.string.shopping_empty_title),
                        hint = stringResource(Res.string.shopping_empty_hint),
                        image = Res.drawable.empty_shopping,
                        icon = Icons.Outlined.ShoppingCart,
                    )
                }
            }
        }
    }
}

@Composable
private fun ShoppingListHeader(
    checked: Int,
    canClearShoppingList: Boolean,
    hasShoppingContent: Boolean,
    compact: Boolean,
    onClearBought: () -> Unit,
    onClearShoppingList: () -> Unit,
) {
    MirabelleListHeader(
        title = stringResource(Res.string.shopping_title),
        compact = compact,
        action = { modifier ->
            if (!hasShoppingContent) {
                ShoppingHeaderActions(
                    checked = checked,
                    canClearShoppingList = canClearShoppingList,
                    compact = compact,
                    modifier = modifier,
                    onClearBought = onClearBought,
                    onClearShoppingList = onClearShoppingList,
                )
            }
        },
    )
}

@Composable
private fun ShoppingHeaderActions(
    checked: Int,
    canClearShoppingList: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier,
    onClearBought: () -> Unit,
    onClearShoppingList: () -> Unit,
) {
    if (!canClearShoppingList) return
    val arrangement = Arrangement.spacedBy(8.dp)
    val buttonModifier = if (compact) Modifier.fillMaxWidth() else Modifier
    if (compact) {
        Column(modifier = modifier, verticalArrangement = arrangement) {
            if (checked > 0) {
                ShoppingHeaderActionButton(
                    label = stringResource(Res.string.action_clear_bought),
                    icon = Icons.Filled.Check,
                    primary = false,
                    modifier = buttonModifier,
                    onClick = onClearBought,
                )
            }
            if (canClearShoppingList) {
                ShoppingHeaderActionButton(
                    label = stringResource(Res.string.action_clear_shopping_list),
                    icon = Icons.Filled.Delete,
                    primary = true,
                    modifier = buttonModifier,
                    onClick = onClearShoppingList,
                )
            }
        }
    } else {
        Row(
            modifier = modifier,
            horizontalArrangement = arrangement,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (checked > 0) {
                ShoppingHeaderActionButton(
                    label = stringResource(Res.string.action_clear_bought),
                    icon = Icons.Filled.Check,
                    primary = false,
                    modifier = buttonModifier,
                    onClick = onClearBought,
                )
            }
            if (canClearShoppingList) {
                ShoppingHeaderActionButton(
                    label = stringResource(Res.string.action_clear_shopping_list),
                    icon = Icons.Filled.Delete,
                    primary = true,
                    modifier = buttonModifier,
                    onClick = onClearShoppingList,
                )
            }
        }
    }
}

@Composable
private fun ShoppingRitualDock(
    checked: Int,
    total: Int,
    compact: Boolean,
    canClearShoppingList: Boolean,
    onClearBought: () -> Unit,
    onClearShoppingList: () -> Unit,
) {
    ActionDock(compact = compact, containerColor = CreamBackground) { dockModifier ->
        if (compact) {
            Column(modifier = dockModifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ProgressSection(checked = checked, total = total)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (checked > 0) {
                        ShoppingHeaderActionButton(
                            label = stringResource(Res.string.action_clear_bought),
                            icon = Icons.Filled.Check,
                            primary = false,
                            modifier = Modifier.weight(1f),
                            onClick = onClearBought,
                        )
                    }
                    if (canClearShoppingList) {
                        ShoppingHeaderActionButton(
                            label = stringResource(Res.string.action_clear_shopping_list),
                            icon = Icons.Filled.Delete,
                            primary = true,
                            modifier = Modifier.weight(1f),
                            onClick = onClearShoppingList,
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = dockModifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(Modifier.weight(1f)) { ProgressSection(checked = checked, total = total) }
                if (checked > 0) {
                    ShoppingHeaderActionButton(
                        label = stringResource(Res.string.action_clear_bought),
                        icon = Icons.Filled.Check,
                        primary = false,
                        onClick = onClearBought,
                    )
                }
                if (canClearShoppingList) {
                    ShoppingHeaderActionButton(
                        label = stringResource(Res.string.action_clear_shopping_list),
                        icon = Icons.Filled.Delete,
                        primary = true,
                        onClick = onClearShoppingList,
                    )
                }
            }
        }
    }
}

@Composable
private fun ShoppingHeaderActionButton(
    label: String,
    icon: ImageVector,
    primary: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    if (primary) {
        MirabellePrimaryActionButton(
            label = label,
            onClick = onClick,
            modifier = modifier,
            icon = icon,
        )
    } else {
        MirabelleSecondaryActionButton(
            label = label,
            onClick = onClick,
            modifier = modifier,
            icon = icon,
        )
    }
}

@Composable
private fun ShoppingSummaryGrid(
    total: Int,
    checked: Int,
    recipes: Int,
    cocktails: Int,
    wines: Int,
    compact: Boolean,
) {
    val cards =
        listOf(
            "$total" to stringResource(Res.string.shopping_summary_items),
            "$checked" to stringResource(Res.string.shopping_summary_bought),
            "$recipes" to stringResource(Res.string.shopping_summary_recipes),
            "$cocktails" to stringResource(Res.string.shopping_summary_cocktails),
            "$wines" to stringResource(Res.string.shopping_summary_wines),
        )
    if (compact) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            cards.chunked(2).forEach { rowCards ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowCards.forEach { (value, label) ->
                        CompactMetric(
                            value = value,
                            label = label,
                            modifier = Modifier.weight(1f),
                            accentColor = GreenCheck,
                        )
                    }
                    if (rowCards.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            cards.forEach { (value, label) ->
                CompactMetric(
                    value = value,
                    label = label,
                    modifier = Modifier.weight(1f),
                    accentColor = GreenCheck,
                )
            }
        }
    }
}

@Composable
private fun ShoppingSetupPanel(
    compact: Boolean,
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    uiState: ShoppingListUiState,
    viewModel: ShoppingListViewModel,
) {
    ShoppingPanel(
        title = stringResource(Res.string.shopping_setup_title),
        action = { SetupCollapseButton(isExpanded = isExpanded, onClick = onToggleExpanded) },
    ) {
        if (!isExpanded) return@ShoppingPanel

        if (compact) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                RecipeSelectorPanel(
                    allRecipes = uiState.allRecipes,
                    selectedRecipes = uiState.selectedRecipes,
                    isEditing = uiState.isEditingRecipes,
                    onToggleEdit = viewModel::onToggleEditMode,
                    onRecipeToggled = viewModel::onRecipeToggled,
                    onServingsChanged = viewModel::onRecipeServingsChanged,
                )
                CocktailSelectorPanel(
                    allCocktails = uiState.allCocktails,
                    selectedCocktails = uiState.selectedCocktails,
                    isEditing = uiState.isEditingCocktails,
                    onToggleEdit = viewModel::onToggleCocktailEditMode,
                    onCocktailToggled = viewModel::onCocktailToggled,
                )
                WineSelectorPanel(
                    allWines = uiState.allWines,
                    selectedWines = uiState.selectedWines,
                    isEditing = uiState.isEditingWines,
                    onToggleEdit = viewModel::onToggleWineEditMode,
                    onWineToggled = viewModel::onWineToggled,
                    onBottlesChanged = viewModel::onWineBottlesChanged,
                )
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.weight(1f)) {
                    RecipeSelectorPanel(
                        allRecipes = uiState.allRecipes,
                        selectedRecipes = uiState.selectedRecipes,
                        isEditing = uiState.isEditingRecipes,
                        onToggleEdit = viewModel::onToggleEditMode,
                        onRecipeToggled = viewModel::onRecipeToggled,
                        onServingsChanged = viewModel::onRecipeServingsChanged,
                    )
                }
                Box(Modifier.weight(1f)) {
                    CocktailSelectorPanel(
                        allCocktails = uiState.allCocktails,
                        selectedCocktails = uiState.selectedCocktails,
                        isEditing = uiState.isEditingCocktails,
                        onToggleEdit = viewModel::onToggleCocktailEditMode,
                        onCocktailToggled = viewModel::onCocktailToggled,
                    )
                }
                Box(Modifier.weight(1f)) {
                    WineSelectorPanel(
                        allWines = uiState.allWines,
                        selectedWines = uiState.selectedWines,
                        isEditing = uiState.isEditingWines,
                        onToggleEdit = viewModel::onToggleWineEditMode,
                        onWineToggled = viewModel::onWineToggled,
                        onBottlesChanged = viewModel::onWineBottlesChanged,
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupCollapseButton(isExpanded: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.size(40.dp).clickable(onClick = onClick),
        shape = CircleShape,
        color = CreamBackground,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector =
                    if (isExpanded) Icons.Filled.KeyboardArrowUp
                    else Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = Accent,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun ShoppingPanel(
    title: String,
    action: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    SectionBand(title = title, action = action, containerColor = CardBackground) { content() }
}

@Composable
private fun GroupedByIngredientPanel(
    mergedList: MergedShoppingListDto,
    checkedItems: Set<String>,
    removedItems: Set<String>,
    onItemChecked: (String) -> Unit,
) {
    ShoppingPanel(title = stringResource(Res.string.shopping_grouped_by_ingredient)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            mergedList.items
                .filterNot { item ->
                    isShoppingItemRemoved(
                        name = item.name,
                        unit = item.unit,
                        scope = "merged",
                        removedItems = removedItems,
                    )
                }
                .forEach { item ->
                    val itemKey = shoppingItemKey(item.name, item.unit, "merged")
                    ShoppingItemRow(
                        item = item,
                        isChecked = itemKey in checkedItems,
                        onChecked = { onItemChecked(itemKey) },
                    )
                }
        }
    }
}

@Composable
private fun GroupedByRecipePanel(
    mergedList: MergedShoppingListDto,
    selectedRecipes: List<SelectedRecipeDto>,
    checkedItems: Set<String>,
    removedItems: Set<String>,
    onItemChecked: (String) -> Unit,
    onServingsChanged: (String, Int) -> Unit,
) {
    val selectionsById = selectedRecipes.associateBy { it.recipeId }
    ShoppingPanel(title = stringResource(Res.string.shopping_grouped_by_source)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            mergedList.recipeGroups.forEach { group ->
                val visibleItems =
                    group.items.filterNot { item ->
                        isShoppingItemRemoved(
                            name = item.name,
                            unit = item.unit,
                            scope = group.recipeId,
                            removedItems = removedItems,
                        )
                    }
                if (visibleItems.isEmpty()) return@forEach
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CreamBackground,
                    border = BorderStroke(1.dp, BorderRule),
                ) {
                    Column(
                        Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                group.recipeName,
                                modifier = Modifier.weight(1f),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = InkPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            selectionsById[group.recipeId]?.let { selection ->
                                ServingsStepper(
                                    servings = selection.servings,
                                    onChange = { onServingsChanged(group.recipeId, it) },
                                )
                            }
                        }
                        visibleItems.forEach { item ->
                            val itemKey = shoppingItemKey(item.name, item.unit, group.recipeId)
                            ShoppingItemRow(
                                item = item,
                                isChecked = itemKey in checkedItems,
                                onChecked = { onItemChecked(itemKey) },
                            )
                        }
                    }
                }
            }
            mergedList.cocktailGroups.forEach { group ->
                val visibleItems =
                    group.items.filterNot { item ->
                        isShoppingItemRemoved(
                            name = item.name,
                            unit = item.unit,
                            scope = group.cocktailId,
                            removedItems = removedItems,
                        )
                    }
                if (visibleItems.isEmpty()) return@forEach
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CreamBackground,
                    border = BorderStroke(1.dp, BorderRule),
                ) {
                    Column(
                        Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                group.cocktailName,
                                modifier = Modifier.weight(1f),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = InkPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        visibleItems.forEach { item ->
                            val itemKey = shoppingItemKey(item.name, item.unit, group.cocktailId)
                            ShoppingItemRow(
                                item = item,
                                isChecked = itemKey in checkedItems,
                                onChecked = { onItemChecked(itemKey) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WineShoppingPanel(
    wines: List<ShoppingWineItemDto>,
    checkedItems: Set<String>,
    removedItems: Set<String>,
    onItemChecked: (String) -> Unit,
) {
    val visibleWines = wines.filterNot { shoppingWineKey(it.wineId) in removedItems }
    if (visibleWines.isEmpty()) return

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = ShoppingDarkPanel,
        border = BorderStroke(1.dp, ShoppingDarkBorder),
    ) {
        Column(
            Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.WineBar,
                    contentDescription = null,
                    tint = AccentLight,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(Res.string.shopping_wines_for_dinner),
                    fontSize = 20.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
            visibleWines.forEach { wine ->
                val itemKey = shoppingWineKey(wine.wineId)
                WineItemRow(
                    item = wine,
                    isChecked = itemKey in checkedItems,
                    onChecked = { onItemChecked(itemKey) },
                )
            }
        }
    }
}

@Composable
private fun RecipeSelectorPanel(
    allRecipes: List<RecipeDto>,
    selectedRecipes: List<SelectedRecipeDto>,
    isEditing: Boolean,
    onToggleEdit: () -> Unit,
    onRecipeToggled: (String) -> Unit,
    onServingsChanged: (String, Int) -> Unit,
) {
    val selectionsById = selectedRecipes.associateBy { it.recipeId }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CreamBackground,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(Res.string.section_from_recipes),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = InkSecondary,
                )
                TextButton(
                    onClick = onToggleEdit,
                    colors = ButtonDefaults.textButtonColors(contentColor = Accent),
                ) {
                    Text(
                        if (isEditing) stringResource(Res.string.action_done)
                        else stringResource(Res.string.action_edit),
                        color = Accent,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            if (isEditing) {
                allRecipes.forEach { recipe ->
                    val selection = selectionsById[recipe.id]
                    RecipeSelectorRow(
                        recipe = recipe,
                        selection = selection,
                        onRecipeToggled = onRecipeToggled,
                        onServingsChanged = onServingsChanged,
                    )
                    Spacer(Modifier.height(6.dp))
                }
            } else if (selectedRecipes.isEmpty()) {
                Text(
                    stringResource(Res.string.shopping_no_recipes_selected),
                    fontSize = 13.sp,
                    color = InkTertiary,
                )
            } else {
                val recipesById = allRecipes.associateBy { it.id }
                selectedRecipes.forEach { selection ->
                    val recipe = recipesById[selection.recipeId] ?: return@forEach
                    SelectedRecipeServingsRow(
                        recipe = recipe,
                        selection = selection,
                        onServingsChanged = onServingsChanged,
                    )
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
private fun CocktailSelectorPanel(
    allCocktails: List<CocktailDto>,
    selectedCocktails: List<SelectedCocktailDto>,
    isEditing: Boolean,
    onToggleEdit: () -> Unit,
    onCocktailToggled: (String) -> Unit,
) {
    val selectionsById = selectedCocktails.associateBy { it.cocktailId }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CreamBackground,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.LocalBar,
                        contentDescription = null,
                        tint = Accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(Res.string.section_from_cocktails),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = InkSecondary,
                    )
                }
                TextButton(
                    onClick = onToggleEdit,
                    colors = ButtonDefaults.textButtonColors(contentColor = Accent),
                ) {
                    Text(
                        if (isEditing) stringResource(Res.string.action_done)
                        else stringResource(Res.string.action_edit),
                        color = Accent,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            if (isEditing) {
                allCocktails.forEach { cocktail ->
                    val selection = selectionsById[cocktail.id]
                    CocktailSelectorRow(
                        cocktail = cocktail,
                        selection = selection,
                        onCocktailToggled = onCocktailToggled,
                    )
                    Spacer(Modifier.height(6.dp))
                }
            } else if (selectedCocktails.isEmpty()) {
                Text(
                    stringResource(Res.string.shopping_no_cocktails_selected),
                    fontSize = 13.sp,
                    color = InkTertiary,
                )
            } else {
                val cocktailsById = allCocktails.associateBy { it.id }
                selectedCocktails.forEach { selection ->
                    val cocktail = cocktailsById[selection.cocktailId] ?: return@forEach
                    SelectedCocktailSelectionRow(cocktail = cocktail)
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
private fun SelectedRecipeServingsRow(
    recipe: RecipeDto,
    selection: SelectedRecipeDto,
    onServingsChanged: (String, Int) -> Unit,
) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(AccentLight)
                .border(width = 1.dp, color = Accent, shape = RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            recipe.name,
            fontSize = 14.sp,
            color = InkPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        ServingsStepper(
            servings = selection.servings,
            onChange = { onServingsChanged(recipe.id, it) },
        )
    }
}

@Composable
private fun SelectedCocktailSelectionRow(cocktail: CocktailDto) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(AccentLight)
                .border(width = 1.dp, color = Accent, shape = RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                cocktail.name,
                fontSize = 14.sp,
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun WineSelectorPanel(
    allWines: List<WineDto>,
    selectedWines: List<SelectedWineDto>,
    isEditing: Boolean,
    onToggleEdit: () -> Unit,
    onWineToggled: (String) -> Unit,
    onBottlesChanged: (String, Int) -> Unit,
) {
    val selectionsById = selectedWines.associateBy { it.wineId }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CreamBackground,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.WineBar,
                        contentDescription = null,
                        tint = Accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(Res.string.section_from_wines),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = InkSecondary,
                    )
                }
                TextButton(
                    onClick = onToggleEdit,
                    colors = ButtonDefaults.textButtonColors(contentColor = Accent),
                ) {
                    Text(
                        if (isEditing) stringResource(Res.string.action_done)
                        else stringResource(Res.string.action_edit),
                        color = Accent,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            if (isEditing) {
                allWines.forEach { wine ->
                    val selection = selectionsById[wine.id]
                    WineSelectorRow(
                        wine = wine,
                        selection = selection,
                        onWineToggled = onWineToggled,
                        onBottlesChanged = onBottlesChanged,
                    )
                    Spacer(Modifier.height(6.dp))
                }
            } else if (selectedWines.isEmpty()) {
                Text(
                    stringResource(Res.string.shopping_no_wines_selected),
                    fontSize = 13.sp,
                    color = InkTertiary,
                )
            } else {
                val winesById = allWines.associateBy { it.id }
                selectedWines.forEach { selection ->
                    val wine = winesById[selection.wineId] ?: return@forEach
                    SelectedWineBottlesRow(
                        wine = wine,
                        selection = selection,
                        onBottlesChanged = onBottlesChanged,
                    )
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
private fun SelectedWineBottlesRow(
    wine: WineDto,
    selection: SelectedWineDto,
    onBottlesChanged: (String, Int) -> Unit,
) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(AccentLight)
                .border(width = 1.dp, color = Accent, shape = RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                wine.name,
                fontSize = 14.sp,
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                joinWineParts(wine.producer, wine.vintage),
                fontSize = 11.sp,
                color = InkTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        ServingsStepper(servings = selection.bottles, onChange = { onBottlesChanged(wine.id, it) })
    }
}

@Composable
private fun WineSelectorRow(
    wine: WineDto,
    selection: SelectedWineDto?,
    onWineToggled: (String) -> Unit,
    onBottlesChanged: (String, Int) -> Unit,
) {
    val isSelected = selection != null
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(if (isSelected) AccentLight else Color.Transparent)
                .border(
                    width = 1.dp,
                    color = if (isSelected) Accent else BorderRule,
                    shape = RoundedCornerShape(10.dp),
                )
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = isSelected,
            onCheckedChange = { onWineToggled(wine.id) },
            colors = CheckboxDefaults.colors(checkedColor = Accent, uncheckedColor = BorderRule),
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f).clickable { onWineToggled(wine.id) }) {
            Text(
                wine.name,
                fontSize = 14.sp,
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                wine.producer,
                fontSize = 11.sp,
                color = InkTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selection != null) {
            ServingsStepper(
                servings = selection.bottles,
                onChange = { onBottlesChanged(wine.id, it) },
            )
        } else {
            if (wine.vintage.isNotBlank()) {
                Text(wine.vintage, fontSize = 12.sp, color = InkTertiary)
            }
        }
    }
}

@Composable
private fun RecipeSelectorRow(
    recipe: RecipeDto,
    selection: SelectedRecipeDto?,
    onRecipeToggled: (String) -> Unit,
    onServingsChanged: (String, Int) -> Unit,
) {
    val isSelected = selection != null
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(if (isSelected) AccentLight else Color.Transparent)
                .border(
                    width = 1.dp,
                    color = if (isSelected) Accent else BorderRule,
                    shape = RoundedCornerShape(10.dp),
                )
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = isSelected,
            onCheckedChange = { onRecipeToggled(recipe.id) },
            colors = CheckboxDefaults.colors(checkedColor = Accent, uncheckedColor = BorderRule),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            recipe.name,
            fontSize = 14.sp,
            color = InkPrimary,
            modifier = Modifier.weight(1f).clickable { onRecipeToggled(recipe.id) },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (selection != null) {
            ServingsStepper(
                servings = selection.servings,
                onChange = { onServingsChanged(recipe.id, it) },
            )
        }
    }
}

@Composable
private fun CocktailSelectorRow(
    cocktail: CocktailDto,
    selection: SelectedCocktailDto?,
    onCocktailToggled: (String) -> Unit,
) {
    val isSelected = selection != null
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(if (isSelected) AccentLight else Color.Transparent)
                .border(
                    width = 1.dp,
                    color = if (isSelected) Accent else BorderRule,
                    shape = RoundedCornerShape(10.dp),
                )
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = isSelected,
            onCheckedChange = { onCocktailToggled(cocktail.id) },
            colors = CheckboxDefaults.colors(checkedColor = Accent, uncheckedColor = BorderRule),
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f).clickable { onCocktailToggled(cocktail.id) }) {
            Text(
                cocktail.name,
                fontSize = 14.sp,
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ServingsStepper(servings: Int, onChange: (Int) -> Unit) {
    MirabelleStepper(value = servings, onChange = onChange)
}

@Composable
private fun ProgressSection(checked: Int, total: Int) {
    Column {
        val progress by
            animateFloatAsState(
                targetValue = if (total > 0) checked.toFloat() / total else 0f,
                animationSpec = tween(300),
            )
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
            color = GreenCheck,
            trackColor = BorderRule,
        )

        Spacer(Modifier.height(6.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                stringResource(Res.string.shopping_progress, "$checked", "$total"),
                fontSize = 12.sp,
                color = InkTertiary,
            )
        }
    }
}

@Composable
private fun ShoppingModeToggle(
    mode: ShoppingListModeDto,
    onModeChanged: (ShoppingListModeDto) -> Unit,
) {
    Surface(shape = CircleShape, color = CreamBackground, border = BorderStroke(1.dp, BorderRule)) {
        Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            ShoppingModeButton(
                label = stringResource(Res.string.shopping_mode_by_recipe),
                isSelected = mode == ShoppingListModeDto.PerRecipe,
                onClick = { onModeChanged(ShoppingListModeDto.PerRecipe) },
            )
            ShoppingModeButton(
                label = stringResource(Res.string.shopping_mode_by_ingredient),
                isSelected = mode == ShoppingListModeDto.Merged,
                onClick = { onModeChanged(ShoppingListModeDto.Merged) },
            )
        }
    }
}

@Composable
private fun ShoppingModeButton(label: String, isSelected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = if (isSelected) Accent else Color.Transparent,
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isSelected) Color.White else InkPrimary,
        )
    }
}

@Composable
private fun WineItemRow(item: ShoppingWineItemDto, isChecked: Boolean, onChecked: () -> Unit) {
    RitualCheckRow(
        checked = isChecked,
        title = item.name,
        subtitle = joinWineParts(item.producer, item.vintage),
        onToggle = onChecked,
        checkedColor = GreenCheck,
        uncheckedContainerColor = Color.White.copy(alpha = 0.06f),
        checkedContainerColor = GreenCheck.copy(alpha = 0.18f),
        borderColor = Color.White.copy(alpha = 0.08f),
        uncheckedCheckBorderColor = Color.White.copy(alpha = 0.35f),
        textColor = Color.White,
        checkedTextColor = Color.White.copy(alpha = 0.55f),
        subtitleColor = Color.White.copy(alpha = 0.62f),
        trailing = { WineQuantityBadge(qty = item.bottles.toDouble(), unit = "btl") },
    )
}

@Composable
private fun ShoppingItemRow(item: ShoppingItemDto, isChecked: Boolean, onChecked: () -> Unit) {
    RitualCheckRow(
        checked = isChecked,
        title = item.name.capitalizeFirstLetterForDisplay(),
        onToggle = onChecked,
        trailing = { QuantityBadge(qty = item.qty, unit = item.unit) },
    )
}

@Composable
private fun ExtraItemRow(item: ExtraItemDto, onChecked: () -> Unit) {
    RitualCheckRow(checked = item.checked, title = item.name, onToggle = onChecked)
}

@Composable
private fun QuantityBadge(qty: Double, unit: String) {
    val qtyText = buildString {
        append(ScaleIngredientsUseCase.formatQuantity(qty))
        if (unit.isNotBlank()) append(" $unit")
    }

    Surface(shape = RoundedCornerShape(6.dp), color = CreamBackground) {
        Text(
            qtyText,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            fontSize = 12.sp,
            color = InkTertiary,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun WineQuantityBadge(qty: Double, unit: String) {
    val qtyText = buildString {
        append(ScaleIngredientsUseCase.formatQuantity(qty))
        if (unit.isNotBlank()) append(" $unit")
    }

    Surface(shape = CircleShape, color = AccentLight.copy(alpha = 0.16f)) {
        Text(
            qtyText,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            fontSize = 12.sp,
            color = Color.White,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun AddExtraItemRow(onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CreamBackground,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                textStyle = TextStyle(fontSize = 14.sp, color = InkPrimary),
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 10.dp),
                decorationBox = { inner ->
                    Box {
                        if (text.isEmpty()) {
                            Text(
                                stringResource(Res.string.shopping_add_item_placeholder),
                                fontSize = 14.sp,
                                color = InkTertiary,
                            )
                        }
                        inner()
                    }
                },
            )
            Button(
                onClick = {
                    onAdd(text)
                    text = ""
                },
                enabled = text.isNotBlank(),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = Accent,
                        contentColor = Color.White,
                    ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                shape = CircleShape,
            ) {
                Text(stringResource(Res.string.action_add), fontSize = 13.sp, color = Color.White)
            }
        }
    }
}

@Composable
private fun visibleShoppingKeys(
    uiState: ShoppingListUiState,
    mergedList: MergedShoppingListDto?,
): List<String> {
    mergedList ?: return emptyList()
    val ingredientKeys =
        if (uiState.mode == ShoppingListModeDto.Merged) {
            mergedList.items
                .filterNot {
                    isShoppingItemRemoved(
                        name = it.name,
                        unit = it.unit,
                        scope = "merged",
                        removedItems = uiState.removedItems,
                    )
                }
                .map { shoppingItemKey(it.name, it.unit, "merged") }
        } else {
            mergedList.recipeGroups.flatMap { group ->
                group.items
                    .filterNot { item ->
                        isShoppingItemRemoved(
                            name = item.name,
                            unit = item.unit,
                            scope = group.recipeId,
                            removedItems = uiState.removedItems,
                        )
                    }
                    .map { item -> shoppingItemKey(item.name, item.unit, group.recipeId) }
            } +
                mergedList.cocktailGroups.flatMap { group ->
                    group.items
                        .filterNot { item ->
                            isShoppingItemRemoved(
                                name = item.name,
                                unit = item.unit,
                                scope = group.cocktailId,
                                removedItems = uiState.removedItems,
                            )
                        }
                        .map { item -> shoppingItemKey(item.name, item.unit, group.cocktailId) }
                }
        }
    val wineKeys =
        mergedList.wines
            .filterNot { shoppingWineKey(it.wineId) in uiState.removedItems }
            .map { shoppingWineKey(it.wineId) }
    return ingredientKeys + wineKeys
}

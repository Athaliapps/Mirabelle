package com.mirabelle.app.ui.dinners

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.LocalBar
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WineBar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirabelle.app.theme.Accent
import com.mirabelle.app.theme.AccentLight
import com.mirabelle.app.theme.BorderRule
import com.mirabelle.app.theme.CardBackground
import com.mirabelle.app.theme.CreamBackground
import com.mirabelle.app.theme.InkPrimary
import com.mirabelle.app.theme.InkTertiary
import com.mirabelle.app.ui.components.CompactMetric
import com.mirabelle.app.ui.components.EditorialFormSection
import com.mirabelle.app.ui.forms.EditorialFormScaffold
import com.mirabelle.app.ui.forms.FormError
import com.mirabelle.app.ui.forms.FormTextField
import com.mirabelle.app.ui.forms.rememberFormViewModelKey
import com.mirabelle.app.ui.wine.joinWineParts
import com.mirabelle.shared.dto.DinnerFreeItemKindDto
import com.mirabelle.shared.dto.DrinkDto
import com.mirabelle.shared.dto.RecipeDto
import com.mirabelle.shared.dto.WineDto
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.action_add_drink_pairing
import mirabelle.composeapp.generated.resources.action_add_wine_pairing
import mirabelle.composeapp.generated.resources.action_cancel
import mirabelle.composeapp.generated.resources.action_done
import mirabelle.composeapp.generated.resources.action_remove_pairing
import mirabelle.composeapp.generated.resources.action_save
import mirabelle.composeapp.generated.resources.action_saving
import mirabelle.composeapp.generated.resources.dinner_form_add_course
import mirabelle.composeapp.generated.resources.dinner_form_add_free_drink
import mirabelle.composeapp.generated.resources.dinner_form_add_free_food
import mirabelle.composeapp.generated.resources.dinner_form_courses_section
import mirabelle.composeapp.generated.resources.dinner_form_drink_pairings_label
import mirabelle.composeapp.generated.resources.dinner_form_free_drink_label
import mirabelle.composeapp.generated.resources.dinner_form_free_drinks_section
import mirabelle.composeapp.generated.resources.dinner_form_free_food_label
import mirabelle.composeapp.generated.resources.dinner_form_name_label
import mirabelle.composeapp.generated.resources.dinner_form_no_pairing
import mirabelle.composeapp.generated.resources.dinner_form_notes_label
import mirabelle.composeapp.generated.resources.dinner_form_servings_label
import mirabelle.composeapp.generated.resources.dinner_form_wine_pairings_label
import mirabelle.composeapp.generated.resources.dinner_summary_pairings_title
import mirabelle.composeapp.generated.resources.dinner_summary_recipes
import mirabelle.composeapp.generated.resources.dinner_summary_servings
import mirabelle.composeapp.generated.resources.dinner_summary_wines
import mirabelle.composeapp.generated.resources.picker_drinks_title
import mirabelle.composeapp.generated.resources.picker_no_results
import mirabelle.composeapp.generated.resources.picker_recipes_title
import mirabelle.composeapp.generated.resources.picker_wines_title
import mirabelle.composeapp.generated.resources.title_dinner_details
import mirabelle.composeapp.generated.resources.title_edit_dinner
import mirabelle.composeapp.generated.resources.title_new_dinner
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun DinnerFormScreen(dinnerId: String?, onDone: () -> Unit, onDeleted: () -> Unit = onDone) {
    val viewModelKey = rememberFormViewModelKey(prefix = "dinner-form", entityId = dinnerId)
    val viewModel: DinnerFormViewModel =
        koinViewModel(key = viewModelKey, parameters = { parametersOf(dinnerId) })
    val state by viewModel.state.collectAsState()

    LaunchedEffect(dinnerId) { viewModel.reload() }

    var showRecipePicker by remember { mutableStateOf(false) }
    var wineEditingIndex by remember { mutableStateOf<Int?>(null) }
    var drinkEditingIndex by remember { mutableStateOf<Int?>(null) }
    if (showRecipePicker) {
        RecipePickerDialog(
            recipes = state.allRecipes,
            onPick = { recipeId ->
                viewModel.addCourse(recipeId)
                showRecipePicker = false
            },
            onDismiss = { showRecipePicker = false },
        )
    }
    wineEditingIndex?.let { index ->
        WinePickerDialog(
            wines = state.allWines,
            currentSelections = state.courses.getOrNull(index)?.wineIds.orEmpty().toSet(),
            onToggle = { wineId -> viewModel.toggleWineForCourse(index, wineId) },
            onDismiss = { wineEditingIndex = null },
        )
    }
    drinkEditingIndex?.let { index ->
        DrinkPickerDialog(
            drinks = state.allDrinks,
            currentSelections = state.courses.getOrNull(index)?.drinkIds.orEmpty().toSet(),
            onToggle = { drinkId -> viewModel.toggleDrinkForCourse(index, drinkId) },
            onDismiss = { drinkEditingIndex = null },
        )
    }

    val isEditing = dinnerId != null
    EditorialFormScaffold(
        title =
            stringResource(
                if (isEditing) Res.string.title_edit_dinner else Res.string.title_new_dinner
            ),
        compactMaxWidth = 1040.dp,
        isEditing = isEditing,
        isLoading = state.isLoading,
        isSaving = state.isSaving,
        saved = state.saved,
        deleted = state.deleted,
        error = state.error,
        saveLabel =
            stringResource(
                if (state.isSaving) Res.string.action_saving else Res.string.action_save
            ),
        onBack = onDone,
        onSave = viewModel::save,
        saveModifier = Modifier.testTag("dinner-save"),
        onSavedHandled = viewModel::markSavedHandled,
        onDeletedHandled = viewModel::markDeletedHandled,
        onDeleted = onDeleted,
        onDelete = viewModel::delete,
    ) { compact ->
        DinnerFormSummary(compact = compact, state = state)

        DinnerFormSection(
            title = stringResource(Res.string.title_dinner_details),
            compact = compact,
        ) {
            if (compact) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    DinnerDetailsFields(state = state, viewModel = viewModel)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DinnerDetailsFields(state = state, viewModel = viewModel)
                }
            }
        }

        CoursesEditor(
            state = state,
            onAddCourse = { showRecipePicker = true },
            onAddFreeItem = viewModel::addFreeItem,
            onPickWine = { wineEditingIndex = it },
            onPickDrink = { drinkEditingIndex = it },
            onRemoveWine = viewModel::removeWineFromCourse,
            onRemoveDrink = viewModel::removeDrinkFromCourse,
            onMoveUp = viewModel::moveCourseUp,
            onMoveDown = viewModel::moveCourseDown,
            onRemoveCourse = viewModel::removeCourse,
            onRemoveFreeItem = viewModel::removeFreeItem,
            compact = compact,
        )
    }
}

@Composable
private fun DinnerFormSection(
    title: String,
    compact: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    EditorialFormSection(title = title, compact = compact, content = content)
}

@Composable
private fun DinnerFormSummary(compact: Boolean, state: DinnerFormState) {
    val pairedDrinks = state.courses.sumOf { it.wineIds.size + it.drinkIds.size }
    val freeFoods = state.freeItems.count { it.kind == DinnerFreeItemKindDto.Food }
    val freeDrinks = state.freeItems.count { it.kind == DinnerFreeItemKindDto.Drink }
    val cards =
        listOf(
            stringResource(Res.string.title_dinner_details) to
                stringResource(Res.string.dinner_summary_servings, state.servings.ifBlank { "0" }),
            stringResource(Res.string.dinner_form_courses_section) to
                stringResource(
                    Res.string.dinner_summary_recipes,
                    "${state.courses.size + freeFoods}",
                ),
            stringResource(Res.string.dinner_summary_pairings_title) to
                stringResource(Res.string.dinner_summary_wines, "${pairedDrinks + freeDrinks}"),
        )
    if (compact) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            cards.forEach { (title, value) ->
                CompactMetric(value = value, label = title, accentColor = Accent)
            }
        }
    } else {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            cards.forEach { (title, value) ->
                CompactMetric(
                    value = value,
                    label = title,
                    modifier = Modifier.weight(1f),
                    accentColor = Accent,
                )
            }
        }
    }
}

@Composable
private fun RowScope.DinnerDetailsFields(state: DinnerFormState, viewModel: DinnerFormViewModel) {
    FormTextField(
        value = state.name,
        inputModifier = Modifier.testTag("dinner-name"),
        onChange = viewModel::updateName,
        label = stringResource(Res.string.dinner_form_name_label),
        error = state.validationErrors["name"],
        modifier = Modifier.weight(1.3f),
    )
    FormTextField(
        value = state.servings,
        onChange = viewModel::updateServings,
        label = stringResource(Res.string.dinner_form_servings_label),
        error = state.validationErrors["servings"],
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.weight(0.7f),
    )
    FormTextField(
        value = state.notes,
        onChange = viewModel::updateNotes,
        label = stringResource(Res.string.dinner_form_notes_label),
        minLines = 2,
        modifier = Modifier.weight(1.2f),
    )
}

@Composable
private fun ColumnScope.DinnerDetailsFields(
    state: DinnerFormState,
    viewModel: DinnerFormViewModel,
) {
    FormTextField(
        value = state.name,
        inputModifier = Modifier.testTag("dinner-name"),
        onChange = viewModel::updateName,
        label = stringResource(Res.string.dinner_form_name_label),
        error = state.validationErrors["name"],
    )
    FormTextField(
        value = state.servings,
        onChange = viewModel::updateServings,
        label = stringResource(Res.string.dinner_form_servings_label),
        error = state.validationErrors["servings"],
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
    FormTextField(
        value = state.notes,
        onChange = viewModel::updateNotes,
        label = stringResource(Res.string.dinner_form_notes_label),
        minLines = 2,
    )
}

@Composable
private fun CoursesEditor(
    state: DinnerFormState,
    onAddCourse: () -> Unit,
    onAddFreeItem: (String, DinnerFreeItemKindDto) -> Unit,
    onPickWine: (Int) -> Unit,
    onPickDrink: (Int) -> Unit,
    onRemoveWine: (Int, String) -> Unit,
    onRemoveDrink: (Int, String) -> Unit,
    onMoveUp: (Int) -> Unit,
    onMoveDown: (Int) -> Unit,
    onRemoveCourse: (Int) -> Unit,
    onRemoveFreeItem: (Int) -> Unit,
    compact: Boolean,
) {
    val recipesById = state.allRecipes.associateBy { it.id }
    val winesById = state.allWines.associateBy { it.id }
    val drinksById = state.allDrinks.associateBy { it.id }
    val freeFoods =
        state.freeItems.withIndex().filter { it.value.kind == DinnerFreeItemKindDto.Food }
    val freeDrinks =
        state.freeItems.withIndex().filter { it.value.kind == DinnerFreeItemKindDto.Drink }

    DinnerFormSection(
        title = stringResource(Res.string.dinner_form_courses_section),
        compact = compact,
    ) {
        FormError(state.validationErrors["courses"])
        state.courses.forEachIndexed { index, course ->
            val recipe = recipesById[course.recipeId]
            val wines = course.wineIds.mapNotNull { winesById[it] }
            val drinks = course.drinkIds.mapNotNull { drinksById[it] }
            CourseRow(
                index = index,
                total = state.courses.size,
                recipeName = recipe?.name ?: course.recipeId,
                wines = wines,
                drinks = drinks,
                onPickWine = { onPickWine(index) },
                onPickDrink = { onPickDrink(index) },
                onRemoveWine = { wineId -> onRemoveWine(index, wineId) },
                onRemoveDrink = { drinkId -> onRemoveDrink(index, drinkId) },
                onMoveUp = { onMoveUp(index) },
                onMoveDown = { onMoveDown(index) },
                onRemove = { onRemoveCourse(index) },
            )
        }
        TextButton(onClick = onAddCourse) {
            Text(stringResource(Res.string.dinner_form_add_course), color = Accent)
        }
        FreeItemEditor(
            items = freeFoods,
            label = stringResource(Res.string.dinner_form_free_food_label),
            addLabel = stringResource(Res.string.dinner_form_add_free_food),
            kind = DinnerFreeItemKindDto.Food,
            onAdd = onAddFreeItem,
            onRemove = onRemoveFreeItem,
        )
        HorizontalDivider(color = BorderRule.copy(alpha = 0.45f))
        Text(
            stringResource(Res.string.dinner_form_free_drinks_section),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = InkPrimary,
        )
        FreeItemEditor(
            items = freeDrinks,
            label = stringResource(Res.string.dinner_form_free_drink_label),
            addLabel = stringResource(Res.string.dinner_form_add_free_drink),
            kind = DinnerFreeItemKindDto.Drink,
            onAdd = onAddFreeItem,
            onRemove = onRemoveFreeItem,
        )
    }
}

@Composable
private fun FreeItemEditor(
    items: List<IndexedValue<EditableFreeItem>>,
    label: String,
    addLabel: String,
    kind: DinnerFreeItemKindDto,
    onAdd: (String, DinnerFreeItemKindDto) -> Unit,
    onRemove: (Int) -> Unit,
) {
    var value by remember(kind) { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { indexed ->
            FreeItemRow(name = indexed.value.name, onRemove = { onRemove(indexed.index) })
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            FormTextField(
                value = value,
                onChange = { value = it },
                label = label,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = {
                    onAdd(value, kind)
                    value = ""
                },
                enabled = value.isNotBlank(),
            ) {
                Text(addLabel, color = Accent, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun FreeItemRow(name: String, onRemove: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardBackground,
        border = BorderStroke(1.dp, BorderRule.copy(alpha = 0.65f)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                name,
                modifier = Modifier.weight(1f),
                fontSize = 14.sp,
                color = InkPrimary,
                fontWeight = FontWeight.Medium,
            )
            TextButton(onClick = onRemove) {
                Icon(Icons.Filled.Close, contentDescription = null, tint = InkTertiary)
            }
        }
    }
}

@Composable
private fun CourseRow(
    index: Int,
    total: Int,
    recipeName: String,
    wines: List<WineDto>,
    drinks: List<DrinkDto>,
    onPickWine: () -> Unit,
    onPickDrink: () -> Unit,
    onRemoveWine: (String) -> Unit,
    onRemoveDrink: (String) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = CardBackground,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = Accent.copy(alpha = 0.14f)) {
                    Text(
                        "${index + 1}",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        fontSize = 13.sp,
                        color = Accent,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.size(10.dp))
                Text(
                    recipeName,
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    color = InkPrimary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onMoveUp, enabled = index > 0) {
                    Icon(
                        Icons.Filled.KeyboardArrowUp,
                        contentDescription = null,
                        tint = if (index > 0) Accent else InkTertiary,
                    )
                }
                TextButton(onClick = onMoveDown, enabled = index < total - 1) {
                    Icon(
                        Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        tint = if (index < total - 1) Accent else InkTertiary,
                    )
                }
                TextButton(onClick = onRemove) {
                    Icon(Icons.Filled.Close, contentDescription = null, tint = InkTertiary)
                }
            }
            PairingRow(
                icon = Icons.Outlined.WineBar,
                label = stringResource(Res.string.dinner_form_wine_pairings_label),
                pairings =
                    wines.map { wine ->
                        PairingChipModel(
                            id = wine.id,
                            title = joinWineParts(wine.name, wine.vintage),
                            subtitle = wine.producer.takeIf { it.isNotBlank() },
                        )
                    },
                addLabel = stringResource(Res.string.action_add_wine_pairing),
                onAdd = onPickWine,
                onRemove = onRemoveWine,
            )
            PairingRow(
                icon = Icons.Outlined.LocalBar,
                label = stringResource(Res.string.dinner_form_drink_pairings_label),
                pairings =
                    drinks.map { drink ->
                        PairingChipModel(
                            id = drink.id,
                            title = drink.name,
                            subtitle = joinWineParts(drink.producer, drink.origin),
                        )
                    },
                addLabel = stringResource(Res.string.action_add_drink_pairing),
                onAdd = onPickDrink,
                onRemove = onRemoveDrink,
            )
        }
    }
}

private data class PairingChipModel(val id: String, val title: String, val subtitle: String?)

@Composable
private fun PairingRow(
    icon: ImageVector,
    label: String,
    pairings: List<PairingChipModel>,
    addLabel: String,
    onAdd: () -> Unit,
    onRemove: (String) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CreamBackground,
        border = BorderStroke(1.dp, BorderRule.copy(alpha = 0.65f)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.padding(top = 2.dp).size(18.dp),
                tint = Accent,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(label, fontSize = 12.sp, color = InkTertiary, fontWeight = FontWeight.Bold)
                if (pairings.isEmpty()) {
                    Text(
                        stringResource(Res.string.dinner_form_no_pairing),
                        fontSize = 12.sp,
                        color = InkTertiary,
                    )
                } else {
                    pairings.forEach { pairing ->
                        PairingChip(pairing = pairing, onRemove = { onRemove(pairing.id) })
                    }
                }
            }
            TextButton(onClick = onAdd) {
                Text(addLabel, fontSize = 12.sp, color = Accent, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun PairingChip(pairing: PairingChipModel, onRemove: () -> Unit) {
    Surface(shape = RoundedCornerShape(8.dp), color = AccentLight) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .padding(start = 8.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = pairing.title,
                    fontSize = 12.sp,
                    color = Accent,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                pairing.subtitle
                    ?.takeIf { it.isNotBlank() }
                    ?.let {
                        Text(
                            text = it,
                            fontSize = 11.sp,
                            color = InkTertiary,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
            }
            TextButton(onClick = onRemove) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(Res.string.action_remove_pairing),
                    tint = InkTertiary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun RecipePickerDialog(
    recipes: List<RecipeDto>,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered =
        if (query.isBlank()) recipes
        else recipes.filter { it.name.contains(query, ignoreCase = true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.picker_recipes_title)) },
        text = {
            Column {
                PickerSearchBar(query = query, onChange = { query = it })
                Spacer(Modifier.height(8.dp))
                if (filtered.isEmpty()) {
                    Text(
                        stringResource(Res.string.picker_no_results),
                        color = InkTertiary,
                        fontSize = 13.sp,
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(280.dp)) {
                        items(filtered, key = { it.id }) { recipe ->
                            PickerRow(
                                title = recipe.name,
                                subtitle = "${recipe.servings} servings",
                                onClick = { onPick(recipe.id) },
                            )
                            HorizontalDivider(color = BorderRule.copy(alpha = 0.4f))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
        },
    )
}

@Composable
private fun WinePickerDialog(
    wines: List<WineDto>,
    currentSelections: Set<String>,
    onToggle: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered =
        if (query.isBlank()) wines
        else
            wines.filter {
                it.name.contains(query, ignoreCase = true) ||
                    it.producer.contains(query, ignoreCase = true)
            }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.picker_wines_title)) },
        text = {
            Column {
                PickerSearchBar(query = query, onChange = { query = it })
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.fillMaxWidth().height(280.dp)) {
                    if (filtered.isEmpty()) {
                        item {
                            Text(
                                stringResource(Res.string.picker_no_results),
                                color = InkTertiary,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                    items(filtered, key = { it.id }) { wine ->
                        PickerRow(
                            title = wine.name,
                            subtitle = joinWineParts(wine.producer, wine.vintage),
                            isSelected = wine.id in currentSelections,
                            onClick = { onToggle(wine.id) },
                        )
                        HorizontalDivider(color = BorderRule.copy(alpha = 0.4f))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_done)) }
        },
    )
}

@Composable
private fun DrinkPickerDialog(
    drinks: List<DrinkDto>,
    currentSelections: Set<String>,
    onToggle: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered =
        if (query.isBlank()) drinks
        else
            drinks.filter {
                it.name.contains(query, ignoreCase = true) ||
                    it.producer.contains(query, ignoreCase = true) ||
                    it.origin.contains(query, ignoreCase = true) ||
                    it.category.contains(query, ignoreCase = true)
            }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.picker_drinks_title)) },
        text = {
            Column {
                PickerSearchBar(query = query, onChange = { query = it })
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.fillMaxWidth().height(280.dp)) {
                    if (filtered.isEmpty()) {
                        item {
                            Text(
                                stringResource(Res.string.picker_no_results),
                                color = InkTertiary,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                    items(filtered, key = { it.id }) { drink ->
                        PickerRow(
                            title = drink.name,
                            subtitle = joinWineParts(drink.producer, drink.origin),
                            isSelected = drink.id in currentSelections,
                            onClick = { onToggle(drink.id) },
                        )
                        HorizontalDivider(color = BorderRule.copy(alpha = 0.4f))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_done)) }
        },
    )
}

@Composable
private fun PickerRow(
    title: String,
    subtitle: String?,
    isSelected: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .background(
                    if (isSelected) AccentLight else androidx.compose.ui.graphics.Color.Transparent
                )
                .clickable(onClick = onClick)
                .padding(vertical = 10.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, color = InkPrimary, fontWeight = FontWeight.Medium)
            if (subtitle != null) {
                Text(subtitle, fontSize = 12.sp, color = InkTertiary)
            }
        }
        if (isSelected) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = Accent,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun PickerSearchBar(query: String, onChange: (String) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = CardBackground,
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderRule),
    ) {
        BasicTextField(
            value = query,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(fontSize = 14.sp, color = InkPrimary),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            decorationBox = { inner ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.Search,
                        contentDescription = null,
                        tint = InkTertiary,
                        modifier = Modifier.padding(end = 8.dp).size(18.dp),
                    )
                    Box(Modifier.weight(1f)) { inner() }
                }
            },
        )
    }
}

package com.mirabelle.app.ui.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirabelle.app.theme.Accent
import com.mirabelle.app.theme.InkPrimary
import com.mirabelle.app.theme.InkTertiary
import com.mirabelle.app.ui.components.capitalizeFirstLetterForDisplay
import com.mirabelle.shared.dto.IngredientDto
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.action_merge
import mirabelle.composeapp.generated.resources.action_save
import mirabelle.composeapp.generated.resources.settings_ingredients_display_name
import mirabelle.composeapp.generated.resources.settings_ingredients_empty
import mirabelle.composeapp.generated.resources.settings_ingredients_hint
import mirabelle.composeapp.generated.resources.settings_ingredients_merge_source
import mirabelle.composeapp.generated.resources.settings_ingredients_merge_target
import mirabelle.composeapp.generated.resources.settings_ingredients_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun IngredientManagementScreen(
    onBack: () -> Unit,
    viewModel: IngredientManagementViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsState()

    SettingsSubpageLayout(
        title = stringResource(Res.string.settings_ingredients_title),
        hint = stringResource(Res.string.settings_ingredients_hint),
        onBack = onBack,
    ) {
        IngredientSettings(
            state = state,
            compact = it,
            onSourceSelected = viewModel::selectSourceIngredient,
            onTargetSelected = viewModel::selectTargetIngredient,
            onDisplayNameIngredientSelected = viewModel::selectDisplayNameIngredient,
            onDisplayNameChanged = viewModel::updateDisplayNameDraft,
            onDisplayNameSaved = viewModel::saveDisplayName,
            onMerge = viewModel::mergeSelectedIngredients,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IngredientSettings(
    state: IngredientManagementUiState,
    compact: Boolean,
    onSourceSelected: (String) -> Unit,
    onTargetSelected: (String) -> Unit,
    onDisplayNameIngredientSelected: (String) -> Unit,
    onDisplayNameChanged: (String) -> Unit,
    onDisplayNameSaved: () -> Unit,
    onMerge: () -> Unit,
) {
    SettingsPanel(compact = compact) {
        if (state.isLoadingIngredients) {
            CircularProgressIndicator(color = Accent)
        } else if (state.ingredients.isEmpty()) {
            Text(
                stringResource(Res.string.settings_ingredients_empty),
                fontSize = 13.sp,
                color = InkTertiary,
            )
        } else {
            SettingsSectionTitle(stringResource(Res.string.settings_ingredients_display_name))
            IngredientDropdown(
                label = stringResource(Res.string.settings_ingredients_display_name),
                ingredients = state.ingredients,
                selectedId = state.displayNameIngredientId,
                onSelected = onDisplayNameIngredientSelected,
            )
            OutlinedTextField(
                value = state.displayNameDraft,
                onValueChange = onDisplayNameChanged,
                label = { Text(stringResource(Res.string.settings_ingredients_display_name)) },
                shape = RoundedCornerShape(16.dp),
                colors = SettingsTextFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = onDisplayNameSaved,
                enabled = !state.isUpdatingIngredientName,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = Accent,
                        contentColor = Color.White,
                    ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(Res.string.action_save), color = Color.White)
            }
            HorizontalDivider()
            SettingsSectionTitle(stringResource(Res.string.action_merge))
            IngredientDropdown(
                label = stringResource(Res.string.settings_ingredients_merge_source),
                ingredients = state.ingredients,
                selectedId = state.sourceIngredientId,
                onSelected = onSourceSelected,
            )
            IngredientDropdown(
                label = stringResource(Res.string.settings_ingredients_merge_target),
                ingredients = state.ingredients,
                selectedId = state.targetIngredientId,
                onSelected = onTargetSelected,
            )
            Button(
                onClick = onMerge,
                enabled = !state.isMergingIngredients,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = Accent,
                        contentColor = Color.White,
                    ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(Res.string.action_merge), color = Color.White)
            }
        }

        SettingsStatusMessage(text = state.ingredientError, isError = true)
        SettingsStatusMessage(text = state.ingredientMessage, isError = false)

        if (state.ingredients.isNotEmpty()) {
            HorizontalDivider()
            state.ingredients.forEach { ingredient ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(
                        ingredient.name.capitalizeFirstLetterForDisplay(),
                        modifier = Modifier.weight(1f),
                        fontSize = 13.sp,
                        color = InkPrimary,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IngredientDropdown(
    label: String,
    ingredients: List<IngredientDto>,
    selectedId: String?,
    onSelected: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = ingredients.firstOrNull { it.id == selectedId }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = selected?.name?.capitalizeFirstLetterForDisplay().orEmpty(),
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            shape = RoundedCornerShape(16.dp),
            colors = SettingsTextFieldColors(),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier =
                Modifier.menuAnchor(
                        type = ExposedDropdownMenuAnchorType.PrimaryNotEditable,
                        enabled = true,
                    )
                    .fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ingredients.forEach { ingredient ->
                DropdownMenuItem(
                    text = { Text(ingredient.name.capitalizeFirstLetterForDisplay()) },
                    onClick = {
                        onSelected(ingredient.id)
                        expanded = false
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
        }
    }
}

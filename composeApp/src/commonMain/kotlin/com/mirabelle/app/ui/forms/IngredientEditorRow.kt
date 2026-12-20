package com.mirabelle.app.ui.forms

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mirabelle.app.theme.AccentLight
import com.mirabelle.app.theme.WineRed
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.field_ingredient
import mirabelle.composeapp.generated.resources.field_qty
import mirabelle.composeapp.generated.resources.field_unit
import org.jetbrains.compose.resources.stringResource

data class EditableIngredientFields(val name: String, val qty: String, val unit: String)

@Composable
fun IngredientEditorRow(
    ingredient: EditableIngredientFields,
    compact: Boolean,
    onChange: (EditableIngredientFields) -> Unit,
    onRemove: () -> Unit,
    quantityError: String? = null,
    fieldTag: (String) -> String,
) {
    if (compact) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            IngredientNameField(ingredient = ingredient, onChange = onChange, fieldTag = fieldTag)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                IngredientQtyField(
                    fieldTag = fieldTag,
                    errorText = quantityError,
                    ingredient = ingredient,
                    onChange = onChange,
                    modifier = Modifier.weight(1f),
                )
                IngredientUnitField(
                    fieldTag = fieldTag,
                    ingredient = ingredient,
                    onChange = onChange,
                    modifier = Modifier.weight(1f),
                )
                RemoveIngredientButton(onClick = onRemove)
            }
        }
    } else {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            IngredientNameField(
                fieldTag = fieldTag,
                ingredient = ingredient,
                onChange = onChange,
                modifier = Modifier.weight(1.7f),
            )
            IngredientQtyField(
                fieldTag = fieldTag,
                errorText = quantityError,
                ingredient = ingredient,
                onChange = onChange,
                modifier = Modifier.weight(0.7f),
            )
            IngredientUnitField(
                fieldTag = fieldTag,
                ingredient = ingredient,
                onChange = onChange,
                modifier = Modifier.weight(0.7f),
            )
            RemoveIngredientButton(onClick = onRemove)
        }
    }
}

@Composable
private fun IngredientNameField(
    fieldTag: (String) -> String,
    ingredient: EditableIngredientFields,
    onChange: (EditableIngredientFields) -> Unit,
    modifier: Modifier = Modifier,
) {
    EditorialTextField(
        value = ingredient.name,
        inputModifier = Modifier.testTag(fieldTag("ingredient")),
        onChange = { onChange(ingredient.copy(name = it)) },
        label = stringResource(Res.string.field_ingredient),
        modifier = modifier,
    )
}

@Composable
private fun IngredientQtyField(
    fieldTag: (String) -> String,
    ingredient: EditableIngredientFields,
    onChange: (EditableIngredientFields) -> Unit,
    modifier: Modifier = Modifier,
    errorText: String? = null,
) {
    EditorialTextField(
        value = ingredient.qty,
        inputModifier = Modifier.testTag(fieldTag("quantity")),
        onChange = { onChange(ingredient.copy(qty = it)) },
        label = stringResource(Res.string.field_qty),
        modifier = modifier,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        errorText = errorText,
    )
}

@Composable
private fun IngredientUnitField(
    fieldTag: (String) -> String,
    ingredient: EditableIngredientFields,
    onChange: (EditableIngredientFields) -> Unit,
    modifier: Modifier = Modifier,
) {
    EditorialTextField(
        value = ingredient.unit,
        inputModifier = Modifier.testTag(fieldTag("unit")),
        onChange = { onChange(ingredient.copy(unit = it)) },
        label = stringResource(Res.string.field_unit),
        modifier = modifier,
    )
}

@Composable
private fun RemoveIngredientButton(onClick: () -> Unit) {
    Surface(
        modifier = Modifier.size(54.dp).padding(top = 6.dp),
        shape = RoundedCornerShape(16.dp),
        color = AccentLight,
    ) {
        IconButton(onClick = onClick, modifier = Modifier.size(54.dp)) {
            Icon(Icons.Filled.Close, contentDescription = null, tint = WineRed)
        }
    }
}

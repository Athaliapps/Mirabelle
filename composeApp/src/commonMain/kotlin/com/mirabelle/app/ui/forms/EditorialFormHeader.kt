package com.mirabelle.app.ui.forms

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirabelle.app.theme.Accent
import com.mirabelle.app.theme.BorderRule
import com.mirabelle.app.theme.CreamBackground
import com.mirabelle.app.theme.InkPrimary
import com.mirabelle.app.theme.WineRed
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.action_cancel
import mirabelle.composeapp.generated.resources.action_delete
import org.jetbrains.compose.resources.stringResource

@Composable
fun EditorialFormHeader(
    title: String,
    saveLabel: String,
    compact: Boolean,
    isSaving: Boolean,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)? = null,
    saveModifier: Modifier = Modifier,
) {
    if (compact) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                FormBackButton(onClick = onBack)
                onDelete?.let { FormDeleteButton(onClick = it) }
                FormSaveButton(
                    label = saveLabel,
                    isSaving = isSaving,
                    onClick = onSave,
                    modifier = saveModifier,
                )
            }
            FormHeaderTitle(text = title, compact = true)
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FormBackButton(onClick = onBack)
            FormHeaderTitle(text = title, compact = false, modifier = Modifier.weight(1f))
            onDelete?.let { FormDeleteButton(onClick = it) }
            FormSaveButton(
                label = saveLabel,
                isSaving = isSaving,
                onClick = onSave,
                modifier = saveModifier,
            )
        }
    }
}

@Composable
private fun FormBackButton(onClick: () -> Unit) {
    Surface(
        modifier = Modifier.size(48.dp),
        shape = CircleShape,
        color = CreamBackground,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        IconButton(onClick = onClick, modifier = Modifier.fillMaxSize()) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(Res.string.action_cancel),
                tint = InkPrimary,
            )
        }
    }
}

@Composable
private fun FormHeaderTitle(text: String, compact: Boolean, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        fontSize = if (compact) 34.sp else 42.sp,
        lineHeight = if (compact) 38.sp else 46.sp,
        fontWeight = FontWeight.Bold,
        color = InkPrimary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun FormSaveButton(
    label: String,
    isSaving: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    Button(
        onClick = onClick,
        enabled = !isSaving,
        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.White),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 13.dp),
        modifier = modifier.heightIn(min = 54.dp),
    ) {
        Text(
            text = label,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 2,
        )
    }
}

@Composable
private fun FormDeleteButton(onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Icon(Icons.Filled.Delete, contentDescription = null, tint = WineRed)
        Spacer(Modifier.width(6.dp))
        Text(stringResource(Res.string.action_delete), color = WineRed, maxLines = 1)
    }
}

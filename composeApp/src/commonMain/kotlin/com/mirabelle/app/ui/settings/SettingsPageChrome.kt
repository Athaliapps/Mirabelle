package com.mirabelle.app.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirabelle.app.i18n.UiText
import com.mirabelle.app.i18n.asString
import com.mirabelle.app.theme.Accent
import com.mirabelle.app.theme.BorderRule
import com.mirabelle.app.theme.CardBackground
import com.mirabelle.app.theme.CreamBackground
import com.mirabelle.app.theme.InkPrimary
import com.mirabelle.app.theme.InkSecondary
import com.mirabelle.app.theme.InkTertiary
import com.mirabelle.app.theme.WineRed
import com.mirabelle.app.ui.components.MirabelleResponsiveSurface
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.a11y_go_back
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SettingsSubpageLayout(
    title: String,
    hint: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.(compact: Boolean) -> Unit,
) {
    MirabelleResponsiveSurface(maxContentWidth = 1040.dp) { compact ->
        Column(
            modifier =
                Modifier.fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        PaddingValues(
                            horizontal = if (compact) 18.dp else 28.dp,
                            vertical = if (compact) 18.dp else 24.dp,
                        )
                    ),
            verticalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 18.dp),
        ) {
            SettingsSubpageHeader(title = title, hint = hint, onBack = onBack, compact = compact)
            content(compact)
        }
    }
}

@Composable
private fun SettingsSubpageHeader(
    title: String,
    hint: String,
    onBack: () -> Unit,
    compact: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IconButton(onClick = onBack) {
            Surface(
                shape = CircleShape,
                color = CreamBackground,
                border = BorderStroke(1.dp, BorderRule),
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(Res.string.a11y_go_back),
                    modifier = Modifier.padding(10.dp),
                    tint = InkPrimary,
                )
            }
        }
        Column(modifier = Modifier.weight(1f).padding(top = 2.dp)) {
            Text(
                title,
                fontSize = if (compact) 32.sp else 44.sp,
                lineHeight = if (compact) 36.sp else 48.sp,
                fontWeight = FontWeight.Bold,
                color = InkPrimary,
                maxLines = if (compact) 3 else 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(hint, fontSize = 14.sp, lineHeight = 20.sp, color = InkSecondary)
        }
    }
}

@Composable
internal fun SettingsPanel(compact: Boolean, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (compact) 22.dp else 26.dp),
        color = CreamBackground,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(if (compact) 16.dp else 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            content()
        }
    }
}

@Composable
internal fun SettingsSectionTitle(text: String) {
    Text(
        text,
        fontSize = 18.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.Bold,
        color = InkPrimary,
    )
}

@Composable
internal fun SettingsTextFieldColors() =
    OutlinedTextFieldDefaults.colors(
        focusedTextColor = InkPrimary,
        unfocusedTextColor = InkPrimary,
        cursorColor = Accent,
        focusedBorderColor = Accent,
        unfocusedBorderColor = BorderRule,
        focusedLabelColor = Accent,
        unfocusedLabelColor = InkSecondary,
        focusedContainerColor = CardBackground,
        unfocusedContainerColor = CardBackground,
    )

@Composable
internal fun SettingsStatusMessage(text: UiText?, isError: Boolean) {
    text ?: return
    Text(text.asString(), color = if (isError) WineRed else InkTertiary, fontSize = 12.sp)
}

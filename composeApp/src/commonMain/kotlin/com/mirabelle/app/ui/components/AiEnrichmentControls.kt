package com.mirabelle.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirabelle.app.theme.*
import kotlin.math.roundToInt
import mirabelle.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
fun AiFillButton(isLoading: Boolean, onClick: () -> Unit, enabled: Boolean = true) {
    Surface(
        modifier = Modifier.heightIn(min = 42.dp).clip(RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = Accent,
        border = BorderStroke(1.dp, Accent),
    ) {
        TextButton(
            onClick = onClick,
            enabled = enabled && !isLoading,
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
fun AiEnrichmentReviewDialog(
    changes: List<EnrichmentChange>,
    confidence: Double?,
    warnings: List<String>,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
) {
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
                confidence?.let {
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
                if (warnings.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(Res.string.wine_enrich_review_warnings),
                        fontWeight = FontWeight.Bold,
                        color = InkPrimary,
                    )
                    warnings.forEach { warning ->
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

data class EnrichmentChange(val label: String, val current: String, val suggested: String)

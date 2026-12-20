package com.mirabelle.app.ui.forms

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mirabelle.app.theme.Accent
import com.mirabelle.app.theme.BorderRule
import com.mirabelle.app.theme.CardBackground
import com.mirabelle.app.theme.InkPrimary

@Composable
internal fun PhotoActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    accent: Boolean = false,
    enabled: Boolean = true,
    loading: Boolean = false,
    maxLines: Int = 1,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = Modifier.heightIn(min = 42.dp).clip(RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = if (accent) Accent else CardBackground.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, if (accent) Accent else BorderRule),
    ) {
        TextButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = if (accent) Color.White else Accent,
                    strokeWidth = 2.dp,
                )
            } else {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (accent) Color.White else InkPrimary,
                )
            }
            Spacer(Modifier.width(7.dp))
            Text(
                label,
                color = if (accent) Color.White else InkPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = maxLines,
                overflow = if (maxLines > 1) TextOverflow.Ellipsis else TextOverflow.Clip,
            )
        }
    }
}

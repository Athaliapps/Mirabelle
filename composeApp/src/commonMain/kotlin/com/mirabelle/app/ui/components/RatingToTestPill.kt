package com.mirabelle.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirabelle.app.theme.AccentDark
import com.mirabelle.app.theme.AccentLight
import com.mirabelle.app.theme.BorderRule
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.rating_to_test
import org.jetbrains.compose.resources.stringResource

@Composable
fun RatingToTestPill(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = AccentLight,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        Text(
            text = stringResource(Res.string.rating_to_test),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Bold,
            color = AccentDark,
            maxLines = 1,
        )
    }
}

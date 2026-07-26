package com.mirabelle.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirabelle.app.theme.Accent
import com.mirabelle.app.theme.BorderRule
import com.mirabelle.app.theme.CardBackground
import com.mirabelle.app.theme.CreamBackground
import com.mirabelle.app.theme.InkSecondary
import com.mirabelle.app.theme.InkTertiary
import com.mirabelle.app.theme.MirabelleRadius
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.rating_content_description
import mirabelle.composeapp.generated.resources.rating_set_content_description
import mirabelle.composeapp.generated.resources.rating_to_test
import org.jetbrains.compose.resources.stringResource

@Composable
fun RatingDisplay(
    rating: Int?,
    modifier: Modifier = Modifier,
    starSize: Dp = 24.dp,
    spacing: Dp = 2.dp,
) {
    if (rating == null) {
        RatingToTestPill(modifier = modifier)
        return
    }
    RatingStars(rating = rating, modifier = modifier, starSize = starSize, spacing = spacing)
}

@Composable
fun RatingStars(
    rating: Int?,
    modifier: Modifier = Modifier,
    color: Color = Accent,
    inactiveColor: Color = InkTertiary.copy(alpha = 0.45f),
    interactive: Boolean = false,
    showToTestWhenEmpty: Boolean = false,
    starSize: Dp = 24.dp,
    spacing: Dp = 2.dp,
    onRating: (Int?) -> Unit = {},
) {
    val ratingContentDescription =
        rating?.let { stringResource(Res.string.rating_content_description, "$it") }
            ?: stringResource(Res.string.rating_to_test)
    Row(
        modifier =
            modifier.semantics(mergeDescendants = true) {
                contentDescription = ratingContentDescription
            },
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (rating == null && showToTestWhenEmpty) {
            RatingToTestPill()
        }
        (1..5).forEach { star ->
            val setRatingContentDescription =
                stringResource(Res.string.rating_set_content_description, "$star")
            Icon(
                imageVector =
                    if (rating != null && star <= rating) Icons.Filled.Star
                    else Icons.Outlined.Star,
                contentDescription = null,
                tint = if (rating != null && star <= rating) color else inactiveColor,
                modifier =
                    Modifier.size(starSize)
                        .then(
                            if (interactive) {
                                Modifier.semantics {
                                        contentDescription = setRatingContentDescription
                                    }
                                    .clickable { onRating(star) }
                            } else {
                                Modifier
                            }
                        ),
            )
        }
    }
}

@Composable
fun RatingPicker(
    rating: Int?,
    onRating: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    includeToTest: Boolean = true,
    compactStars: Boolean = true,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(MirabelleRadius.card),
        color = CreamBackground,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (includeToTest) {
                RatingToTestButton(isSelected = rating == null, onClick = { onRating(null) })
            }
            if (compactStars) {
                RatingStars(rating = rating, interactive = true, onRating = onRating)
            } else {
                (1..5).forEach { value ->
                    Surface(
                        modifier = Modifier.size(40.dp).clickable { onRating(value) },
                        shape = CircleShape,
                        color = if (rating == value) Accent else CardBackground,
                        border = BorderStroke(1.dp, if (rating == value) Accent else BorderRule),
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector =
                                    if (rating != null && value <= rating) Icons.Filled.Star
                                    else Icons.Outlined.Star,
                                contentDescription =
                                    stringResource(Res.string.rating_content_description, "$value"),
                                tint = if (rating == value) Color.White else Accent,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RatingToTestButton(isSelected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(MirabelleRadius.pill),
        color = if (isSelected) Accent else CardBackground,
        border = BorderStroke(1.dp, if (isSelected) Accent else BorderRule),
    ) {
        Text(
            text = stringResource(Res.string.rating_to_test),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            color = if (isSelected) Color.White else InkSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

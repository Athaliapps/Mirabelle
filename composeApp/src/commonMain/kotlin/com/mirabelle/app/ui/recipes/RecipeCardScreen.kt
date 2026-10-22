package com.mirabelle.app.ui.recipes

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirabelle.app.theme.InkPrimary
import com.mirabelle.app.theme.InkSecondary
import com.mirabelle.app.ui.components.MirabelleInteractiveCard
import com.mirabelle.app.ui.components.MirabelleListCardSkeleton
import com.mirabelle.app.ui.components.MirabelleThumbnailFrame
import com.mirabelle.app.ui.components.RatingDisplay
import com.mirabelle.app.ui.components.RemoteImage
import com.mirabelle.shared.dto.RecipeDto
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.recipe_meta
import mirabelle.composeapp.generated.resources.recipe_placeholder
import mirabelle.composeapp.generated.resources.time_hours
import mirabelle.composeapp.generated.resources.time_hours_minutes
import mirabelle.composeapp.generated.resources.time_minutes
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun formatTime(minutes: Int): String {
    if (minutes < 60) return stringResource(Res.string.time_minutes, "$minutes")
    val h = minutes / 60
    val m = minutes % 60
    return if (m == 0) stringResource(Res.string.time_hours, "$h")
    else stringResource(Res.string.time_hours_minutes, "$h", "$m")
}

@Composable
fun RecipeCard(
    recipe: RecipeDto,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    compact: Boolean = false,
) {
    val imageSize = if (compact) 96.dp else 118.dp
    val titleSize = if (compact) 22.sp else 24.sp

    MirabelleInteractiveCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.defaultMinSize(minHeight = imageSize + 22.dp).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 14.dp else 22.dp),
        ) {
            RecipeThumbnail(recipe = recipe, size = imageSize)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Text(
                    text = recipe.name,
                    fontSize = titleSize,
                    lineHeight = (titleSize.value + 4).sp,
                    fontWeight = FontWeight.Bold,
                    color = InkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text =
                        stringResource(
                            Res.string.recipe_meta,
                            formatTime(recipe.time),
                            "${recipe.servings}",
                        ),
                    fontSize = if (compact) 15.sp else 16.sp,
                    lineHeight = 22.sp,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                RecipeRatingInline(rating = recipe.rating)
            }
        }
    }
}

@Composable
fun RecipeRatingInline(rating: Int?, modifier: Modifier = Modifier) {
    RatingDisplay(rating = rating, modifier = modifier, starSize = 18.dp)
}

@Composable
private fun RecipeThumbnail(recipe: RecipeDto, size: Dp) {
    MirabelleThumbnailFrame(modifier = Modifier.size(size)) {
        if (recipe.image == null) {
            RecipePlaceholderImage(modifier = Modifier.fillMaxWidth().aspectRatio(1f))
        } else {
            RemoteImage(
                image = recipe.image,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(22.dp)),
                contentDescription = recipe.name,
                placeholderSize = 11.dp,
                contentScale = ContentScale.Crop,
                clipRadius = 22.dp,
            )
        }
    }
}

@Composable
fun RecipePlaceholderImage(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(Res.drawable.recipe_placeholder),
        contentDescription = null,
        modifier = modifier,
        contentScale = ContentScale.Crop,
    )
}

@Composable
fun RecipeCardSkeleton(compact: Boolean = false) {
    MirabelleListCardSkeleton(compact = compact)
}

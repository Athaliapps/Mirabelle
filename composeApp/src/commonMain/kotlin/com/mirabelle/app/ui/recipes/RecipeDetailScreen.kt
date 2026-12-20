package com.mirabelle.app.ui.recipes

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mirabelle.app.i18n.asString
import com.mirabelle.app.theme.Accent
import com.mirabelle.app.theme.AccentDark
import com.mirabelle.app.theme.AccentLight
import com.mirabelle.app.theme.BorderRule
import com.mirabelle.app.theme.CardBackground
import com.mirabelle.app.theme.CreamBackground
import com.mirabelle.app.theme.InkPrimary
import com.mirabelle.app.theme.InkSecondary
import com.mirabelle.app.ui.components.EditorialHeaderActionButton
import com.mirabelle.app.ui.components.EditorialIngredientLine
import com.mirabelle.app.ui.components.EditorialMediaPrimaryLayout
import com.mirabelle.app.ui.components.EditorialPageScaffold
import com.mirabelle.app.ui.components.ErrorCard
import com.mirabelle.app.ui.components.RemoteImage
import com.mirabelle.app.ui.components.SectionBand
import com.mirabelle.app.ui.components.ShimmerCard
import com.mirabelle.app.ui.components.capitalizeFirstLetterForDisplay
import com.mirabelle.shared.dto.ImageDto
import com.mirabelle.shared.dto.RecipeDto
import com.mirabelle.shared.dto.RecipeStepDto
import com.mirabelle.shared.usecase.ScaleIngredientsUseCase
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.a11y_decrease_servings
import mirabelle.composeapp.generated.resources.a11y_go_back
import mirabelle.composeapp.generated.resources.a11y_increase_servings
import mirabelle.composeapp.generated.resources.action_add_to_shopping
import mirabelle.composeapp.generated.resources.action_cancel
import mirabelle.composeapp.generated.resources.action_cook
import mirabelle.composeapp.generated.resources.action_edit_recipe
import mirabelle.composeapp.generated.resources.recipe_added_to_shopping
import mirabelle.composeapp.generated.resources.recipe_detail_cooking_steps
import mirabelle.composeapp.generated.resources.recipe_images_source
import mirabelle.composeapp.generated.resources.recipe_wine_pairing_notes
import mirabelle.composeapp.generated.resources.section_ingredients
import mirabelle.composeapp.generated.resources.sort_rating
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun RecipeDetailScreen(
    recipeId: String,
    initialServings: Int? = null,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onCook: (String, Int) -> Unit,
    onShoppingListChanged: () -> Unit = {},
    refreshKey: Int,
    viewModel: RecipeDetailViewModel =
        koinViewModel(key = "recipe-detail-$recipeId-${initialServings ?: "default"}") {
            parametersOf(recipeId, initialServings)
        },
) {
    val uiState by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val addedMessage = stringResource(Res.string.recipe_added_to_shopping)

    LaunchedEffect(refreshKey) {
        if (refreshKey > 0) {
            viewModel.refresh()
        }
    }

    LaunchedEffect(uiState.addedToShopping) {
        if (uiState.addedToShopping) {
            onShoppingListChanged()
            snackbarHostState.showSnackbar(addedMessage)
            viewModel.markAddedHandled()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        EditorialPageScaffold(maxContentWidth = 1040.dp) { compact ->
            val surfacePadding = if (compact) 18.dp else 28.dp

            when {
                uiState.isLoading -> DetailLoadingState()
                uiState.error != null && uiState.recipe == null -> {
                    ErrorCard(
                        message = uiState.error!!.asString(),
                        onRetry = viewModel::retry,
                        modifier = Modifier.fillMaxWidth().height(420.dp),
                    )
                }
                uiState.recipe != null -> {
                    val recipe = uiState.recipe!!
                    RecipeDetailContent(
                        recipe = recipe,
                        currentServings = uiState.currentServings,
                        scaledIngredients = uiState.scaledIngredients,
                        compact = compact,
                        surfacePadding = surfacePadding,
                        onBack = onBack,
                        onEdit = { onEdit(recipe.id) },
                        isAddingToShopping = uiState.isAddingToShopping,
                        softError = uiState.error?.asString(),
                        onDecrement = viewModel::decrementServings,
                        onIncrement = viewModel::incrementServings,
                        onAddToShopping = viewModel::addToShopping,
                        onCook = { onCook(recipe.id, uiState.currentServings) },
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
        ) { data ->
            Snackbar(snackbarData = data)
        }
    }
}

@Composable
private fun RecipeDetailContent(
    recipe: RecipeDto,
    currentServings: Int,
    scaledIngredients: List<ScaleIngredientsUseCase.ScaledIngredient>,
    compact: Boolean,
    surfacePadding: androidx.compose.ui.unit.Dp,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    isAddingToShopping: Boolean,
    softError: String?,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onAddToShopping: () -> Unit,
    onCook: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 18.dp),
    ) {
        RecipeDetailHeader(
            recipeName = recipe.name,
            compact = compact,
            onBack = onBack,
            onEdit = onEdit,
            onCook = onCook,
            isAddingToShopping = isAddingToShopping,
            onAddToShopping = onAddToShopping,
        )

        RecipeHeroIngredientsLayout(
            recipe = recipe,
            rating = recipe.rating,
            ingredients = scaledIngredients,
            currentServings = currentServings,
            compact = compact,
            onDecrement = onDecrement,
            onIncrement = onIncrement,
        )

        MethodSection(steps = recipe.steps, compact = compact)

        WinePairingNotesSection(notes = recipe.winePairingNotes, compact = compact)

        if (softError != null) {
            Text(text = softError, color = Accent, fontSize = 13.sp)
        }

        Spacer(Modifier.height(surfacePadding))
    }
}

@Composable
private fun RecipeHeroIngredientsLayout(
    recipe: RecipeDto,
    rating: Int?,
    ingredients: List<ScaleIngredientsUseCase.ScaledIngredient>,
    currentServings: Int,
    compact: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    EditorialMediaPrimaryLayout(
        compact = compact,
        media = {
            RecipeHero(recipe = recipe, compact = compact)
            listOfNotNull(recipe.sourceUrl, recipe.imageSourceUrl)
                .distinct()
                .filter { it.startsWith("https://") || it.startsWith("http://") }
                .forEach { source ->
                    val handler = androidx.compose.ui.platform.LocalUriHandler.current
                    TextButton(onClick = { runCatching { handler.openUri(source) } }) {
                        Text(stringResource(Res.string.recipe_images_source))
                    }
                }
            RecipeRatingSection(rating = rating, compact = compact)
        },
        primary = {
            IngredientsSection(
                ingredients = ingredients,
                currentServings = currentServings,
                compact = compact,
                onDecrement = onDecrement,
                onIncrement = onIncrement,
            )
        },
    )
}

@Composable
private fun RecipeRatingSection(rating: Int?, compact: Boolean) {
    SectionBand(
        title = stringResource(Res.string.sort_rating),
        compact = compact,
        action = { RecipeRatingInline(rating = rating) },
    ) {}
}

@Composable
private fun RecipeDetailHeader(
    recipeName: String,
    compact: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onCook: () -> Unit,
    isAddingToShopping: Boolean,
    onAddToShopping: () -> Unit,
) {
    if (compact) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BackButton(onBack = onBack)
                Spacer(Modifier.width(8.dp))
                RecipeHeaderActions(
                    compact = true,
                    isAddingToShopping = isAddingToShopping,
                    onCook = onCook,
                    onAddToShopping = onAddToShopping,
                    onEdit = onEdit,
                    modifier = Modifier.weight(1f),
                )
            }
            RecipeTitle(recipeName = recipeName, compact = true)
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BackButton(onBack = onBack)
            RecipeTitle(recipeName = recipeName, compact = false, modifier = Modifier.weight(1f))
            RecipeHeaderActions(
                compact = false,
                isAddingToShopping = isAddingToShopping,
                onCook = onCook,
                onAddToShopping = onAddToShopping,
                onEdit = onEdit,
            )
        }
    }
}

@Composable
private fun BackButton(onBack: () -> Unit) {
    Surface(
        modifier = Modifier.size(48.dp),
        shape = CircleShape,
        color = CreamBackground,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        IconButton(onClick = onBack, modifier = Modifier.fillMaxSize()) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(Res.string.a11y_go_back),
                tint = InkPrimary,
            )
        }
    }
}

@Composable
private fun RecipeTitle(recipeName: String, compact: Boolean, modifier: Modifier = Modifier) {
    Text(
        text = recipeName,
        modifier = modifier,
        fontSize = if (compact) 42.sp else 52.sp,
        lineHeight = if (compact) 46.sp else 56.sp,
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        color = InkPrimary,
        maxLines = if (compact) 3 else 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun RecipeHeaderActions(
    compact: Boolean,
    isAddingToShopping: Boolean,
    onCook: () -> Unit,
    onAddToShopping: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val actions: @Composable () -> Unit = {
        EditorialHeaderActionButton(
            label = stringResource(Res.string.action_cook),
            onClick = onCook,
            modifier = Modifier.testTag("recipe-cook"),
            icon = Icons.Outlined.Restaurant,
            containerColor = AccentDark,
        )
        EditorialHeaderActionButton(
            label = stringResource(Res.string.action_add_to_shopping),
            onClick = onAddToShopping,
            modifier = Modifier.testTag("recipe-shopping"),
            icon = Icons.Outlined.ShoppingCart,
            showLabel = !compact,
            isLoading = isAddingToShopping,
        )
        EditorialHeaderActionButton(
            label = stringResource(Res.string.action_edit_recipe),
            onClick = onEdit,
            modifier = Modifier.testTag("recipe-edit"),
        )
    }
    if (compact) {
        FlowRow(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            actions()
        }
    } else {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            actions()
        }
    }
}

@Composable
private fun RecipeHero(recipe: RecipeDto, compact: Boolean) {
    val hasImage = recipe.image != null
    val height =
        when {
            hasImage && compact -> 220.dp
            hasImage -> 300.dp
            compact -> 132.dp
            else -> 156.dp
        }
    Surface(
        modifier = Modifier.fillMaxWidth().height(height),
        shape = RoundedCornerShape(if (compact) 24.dp else 30.dp),
        color = CreamBackground,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        Box(Modifier.fillMaxSize()) {
            if (!hasImage) {
                RecipePlaceholderImage(modifier = Modifier.fillMaxSize())
            } else {
                RemoteImage(
                    image = recipe.image,
                    modifier =
                        Modifier.fillMaxSize()
                            .clip(RoundedCornerShape(if (compact) 24.dp else 30.dp)),
                    contentDescription = recipe.name,
                    placeholderSize = 18.dp,
                    contentScale = ContentScale.Fit,
                    topStartLabel = formatTime(recipe.time),
                )
            }
            if (!hasImage) {
                MetadataChip(
                    label = formatTime(recipe.time),
                    modifier =
                        Modifier.align(Alignment.TopStart)
                            .padding(if (compact) 12.dp else 16.dp)
                            .width(96.dp),
                )
            }
        }
    }
}

@Composable
private fun MetadataChip(label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.height(36.dp),
        shape = RoundedCornerShape(18.dp),
        color = CardBackground.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, BorderRule),
    ) {
        Box(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold,
                color = InkPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun IngredientsSection(
    ingredients: List<ScaleIngredientsUseCase.ScaledIngredient>,
    currentServings: Int,
    compact: Boolean,
    modifier: Modifier = Modifier,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    SectionBand(
        title = stringResource(Res.string.section_ingredients),
        modifier = modifier,
        compact = compact,
        action = {
            ScalingPill(
                currentServings = currentServings,
                onDecrement = onDecrement,
                onIncrement = onIncrement,
                modifier = Modifier.width(if (compact) 126.dp else 142.dp),
            )
        },
    ) {
        ingredients.forEachIndexed { index, ingredient ->
            if (index > 0) {
                HorizontalDivider(color = BorderRule.copy(alpha = 0.7f), thickness = 1.dp)
            }
            IngredientRow(ingredient = ingredient)
        }
    }
}

@Composable
private fun ScalingPill(
    currentServings: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val decreaseContentDescription = stringResource(Res.string.a11y_decrease_servings)
    val increaseContentDescription = stringResource(Res.string.a11y_increase_servings)

    Surface(
        modifier = modifier.height(38.dp),
        shape = RoundedCornerShape(19.dp),
        color = AccentLight,
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundStepperButton(
                contentDescription = decreaseContentDescription,
                onClick = onDecrement,
                background = Color.White,
                contentColor = Accent,
                icon = Icons.Filled.Remove,
            )
            Text(
                text = "$currentServings",
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = InkPrimary,
            )
            RoundStepperButton(
                contentDescription = increaseContentDescription,
                onClick = onIncrement,
                background = Color.White,
                contentColor = Accent,
                icon = Icons.Filled.Add,
            )
        }
    }
}

@Composable
private fun RoundStepperButton(
    contentDescription: String,
    onClick: () -> Unit,
    background: Color,
    contentColor: Color,
    icon: ImageVector,
) {
    Surface(
        modifier =
            Modifier.size(30.dp)
                .clip(CircleShape)
                .semantics { this.contentDescription = contentDescription }
                .clickable(onClick = onClick),
        shape = CircleShape,
        color = background,
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(imageVector = icon, contentDescription = null, tint = contentColor)
        }
    }
}

@Composable
private fun IngredientRow(ingredient: ScaleIngredientsUseCase.ScaledIngredient) {
    EditorialIngredientLine(name = ingredient.name.capitalizeFirstLetterForDisplay()) {
        AnimatedContent(
            targetState = ingredient.displayQuantity(),
            transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(150)) },
            label = "qtyAnimation",
        ) { quantity ->
            Text(
                text = quantity,
                modifier = Modifier.widthIn(min = 62.dp, max = 132.dp),
                fontSize = 15.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.Bold,
                color = InkPrimary,
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun ScaleIngredientsUseCase.ScaledIngredient.displayQuantity(): String {
    val unitText = unit.trim()
    val quantityText = formattedQty.trim()
    return when {
        quantityText == "0" -> unitText
        unitText.isBlank() -> quantityText
        else -> "$quantityText $unitText"
    }
}

@Composable
private fun WinePairingNotesSection(notes: String, compact: Boolean) {
    if (notes.isBlank()) return
    SectionBand(title = stringResource(Res.string.recipe_wine_pairing_notes), compact = compact) {
        Text(text = notes, fontSize = 15.sp, lineHeight = 23.sp, color = InkSecondary)
    }
}

@Composable
private fun MethodSection(steps: List<RecipeStepDto>, compact: Boolean) {
    SectionBand(title = stringResource(Res.string.recipe_detail_cooking_steps), compact = compact) {
        steps.forEachIndexed { index, step ->
            if (index > 0) {
                Spacer(Modifier.height(10.dp))
            }
            StepCard(step = step, number = index + 1, compact = compact)
        }
    }
}

@Composable
private fun StepCard(step: RecipeStepDto, number: Int, compact: Boolean) {
    var selectedImage by remember { mutableStateOf<ImageDto?>(null) }

    selectedImage?.let { image ->
        StepImageDialog(image = image, onDismiss = { selectedImage = null })
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = CreamBackground,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(if (compact) 14.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = "$number.",
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Accent,
                )
                Text(
                    text = step.text,
                    modifier = Modifier.weight(1f),
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Medium,
                    color = InkSecondary,
                )
            }
            if (step.images.isNotEmpty()) {
                StepImageCarousel(
                    images = step.images,
                    compact = compact,
                    onImageClick = { selectedImage = it },
                )
            }
        }
    }
}

@Composable
private fun StepImageCarousel(
    images: List<ImageDto>,
    compact: Boolean,
    onImageClick: (ImageDto) -> Unit,
) {
    val thumbnailWidth = if (compact) 88.dp else 104.dp
    val thumbnailHeight = if (compact) 66.dp else 78.dp

    LazyRow(
        modifier = Modifier.fillMaxWidth().height(thumbnailHeight),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(images) { image ->
            Surface(
                modifier =
                    Modifier.size(width = thumbnailWidth, height = thumbnailHeight)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onImageClick(image) },
                shape = RoundedCornerShape(14.dp),
                color = CardBackground,
                border = BorderStroke(1.dp, BorderRule),
            ) {
                RemoteImage(
                    image = image,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    placeholderSize = 10.dp,
                    onClick = { onImageClick(image) },
                )
            }
        }
    }
}

@Composable
private fun StepImageDialog(image: ImageDto, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier =
                Modifier.fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .clickable(onClick = onDismiss)
                    .padding(18.dp),
            contentAlignment = Alignment.Center,
        ) {
            RemoteImage(
                image = image,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
                placeholderSize = 18.dp,
                onClick = onDismiss,
            )
            Surface(
                modifier = Modifier.align(Alignment.TopEnd).size(44.dp),
                shape = CircleShape,
                color = CardBackground.copy(alpha = 0.92f),
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(Res.string.action_cancel),
                        tint = InkPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailLoadingState() {
    Column(
        modifier = Modifier.fillMaxWidth().fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ShimmerCard(modifier = Modifier.fillMaxWidth().height(92.dp))
        ShimmerCard(modifier = Modifier.fillMaxWidth().height(300.dp))
        ShimmerCard(modifier = Modifier.fillMaxWidth().height(96.dp))
        ShimmerCard(modifier = Modifier.fillMaxWidth().height(260.dp))
    }
}

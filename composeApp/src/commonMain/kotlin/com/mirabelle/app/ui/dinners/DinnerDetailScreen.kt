package com.mirabelle.app.ui.dinners

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocalBar
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.WineBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirabelle.app.i18n.asString
import com.mirabelle.app.theme.Accent
import com.mirabelle.app.theme.AccentDark
import com.mirabelle.app.theme.BorderRule
import com.mirabelle.app.theme.CardBackground
import com.mirabelle.app.theme.CreamBackground
import com.mirabelle.app.theme.InkPrimary
import com.mirabelle.app.theme.InkSecondary
import com.mirabelle.app.theme.InkTertiary
import com.mirabelle.app.ui.components.EditorialHeaderActionButton
import com.mirabelle.app.ui.components.EditorialPageScaffold
import com.mirabelle.app.ui.components.ErrorCard
import com.mirabelle.app.ui.components.SectionBand
import com.mirabelle.app.ui.recipes.formatTime
import com.mirabelle.app.ui.wine.joinWineParts
import com.mirabelle.app.ui.wine.wineDisplayColor
import com.mirabelle.shared.dto.DinnerCourseDto
import com.mirabelle.shared.dto.DinnerDto
import com.mirabelle.shared.dto.DinnerFreeItemDto
import com.mirabelle.shared.dto.DinnerFreeItemKindDto
import com.mirabelle.shared.dto.DrinkDto
import com.mirabelle.shared.dto.WineDto
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.a11y_go_back
import mirabelle.composeapp.generated.resources.action_add_to_shopping
import mirabelle.composeapp.generated.resources.action_cook
import mirabelle.composeapp.generated.resources.action_edit_dinner
import mirabelle.composeapp.generated.resources.dinner_added_to_shopping
import mirabelle.composeapp.generated.resources.dinner_form_courses_section
import mirabelle.composeapp.generated.resources.dinner_form_no_pairing
import mirabelle.composeapp.generated.resources.dinner_form_notes_label
import mirabelle.composeapp.generated.resources.dinner_meta
import mirabelle.composeapp.generated.resources.dinner_summary_drinks_title
import mirabelle.composeapp.generated.resources.dinner_summary_servings
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun DinnerDetailScreen(
    dinnerId: String,
    refreshKey: Int,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onRecipeTap: (String, Int) -> Unit,
    onCook: (String) -> Unit,
    onShoppingListChanged: () -> Unit = {},
    viewModel: DinnerDetailViewModel =
        koinViewModel(key = "dinner-detail-$dinnerId") { parametersOf(dinnerId) },
) {
    val uiState by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val addedMessage = stringResource(Res.string.dinner_added_to_shopping)

    LaunchedEffect(refreshKey) { if (refreshKey > 0) viewModel.refresh() }

    LaunchedEffect(uiState.addedToShopping) {
        if (uiState.addedToShopping) {
            onShoppingListChanged()
            snackbarHostState.showSnackbar(addedMessage)
            viewModel.markAddedHandled()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        EditorialPageScaffold(maxContentWidth = 1180.dp) { compact ->
            when {
                uiState.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Accent)
                    }
                }
                uiState.error != null && uiState.dinner == null -> {
                    ErrorCard(message = uiState.error!!.asString(), onRetry = viewModel::retry)
                }
                uiState.dinner != null -> {
                    val dinner = uiState.dinner!!
                    DinnerDetailContent(
                        dinner = dinner,
                        compact = compact,
                        isAddingToShopping = uiState.isAddingToShopping,
                        softError = uiState.error?.asString(),
                        onBack = onBack,
                        onEdit = { onEdit(dinner.id) },
                        onRecipeTap = { recipeId -> onRecipeTap(recipeId, dinner.servings) },
                        onCook = { onCook(dinner.id) },
                        onAddToShopping = viewModel::addToShopping,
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
private fun DinnerDetailContent(
    dinner: DinnerDto,
    compact: Boolean,
    isAddingToShopping: Boolean,
    softError: String?,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onRecipeTap: (String) -> Unit,
    onCook: () -> Unit,
    onAddToShopping: () -> Unit,
) {
    Column(
        modifier =
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = if (compact) 18.dp else 28.dp,
                    vertical = if (compact) 20.dp else 24.dp,
                ),
        verticalArrangement = Arrangement.spacedBy(if (compact) 14.dp else 18.dp),
    ) {
        DinnerDetailHeader(
            dinner = dinner,
            compact = compact,
            isAddingToShopping = isAddingToShopping,
            onBack = onBack,
            onEdit = onEdit,
            onCook = onCook,
            onAddToShopping = onAddToShopping,
        )

        DinnerMenuColumns(dinner = dinner, compact = compact, onRecipeTap = onRecipeTap)

        dinner.notes
            ?.takeIf { it.isNotBlank() }
            ?.let { notes ->
                SectionBand(
                    title = stringResource(Res.string.dinner_form_notes_label),
                    compact = compact,
                    containerColor = CreamBackground,
                ) {
                    Text(notes, fontSize = 14.sp, lineHeight = 20.sp, color = InkPrimary)
                }
            }

        if (softError != null) {
            Text(softError, color = Accent, fontSize = 12.sp)
        }
    }
}

@Composable
private fun DinnerMenuColumns(dinner: DinnerDto, compact: Boolean, onRecipeTap: (String) -> Unit) {
    val pairedDrinks = dinner.courses.filter { it.pairingCount() > 0 }
    val freeFoods = dinner.freeItems.filter { it.kind == DinnerFreeItemKindDto.Food }
    val freeDrinks = dinner.freeItems.filter { it.kind == DinnerFreeItemKindDto.Drink }
    if (compact) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            DinnerCoursesPanel(
                courses = dinner.courses,
                freeItems = freeFoods,
                compact = compact,
                onRecipeTap = onRecipeTap,
            )
            DinnerDrinksPanel(courses = pairedDrinks, freeItems = freeDrinks, compact = compact)
        }
    } else {
        Row(
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            DinnerCoursesPanel(
                courses = dinner.courses,
                freeItems = freeFoods,
                compact = compact,
                onRecipeTap = onRecipeTap,
                modifier = Modifier.weight(1.35f),
            )
            DinnerDrinksPanel(
                courses = pairedDrinks,
                freeItems = freeDrinks,
                compact = compact,
                modifier = Modifier.weight(0.95f),
            )
        }
    }
}

@Composable
private fun DinnerCoursesPanel(
    courses: List<DinnerCourseDto>,
    freeItems: List<DinnerFreeItemDto>,
    compact: Boolean,
    onRecipeTap: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    DinnerColumnPanel(
        title = stringResource(Res.string.dinner_form_courses_section),
        count = courses.size + freeItems.size,
        compact = compact,
        modifier = modifier,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
            courses.forEachIndexed { index, course ->
                CourseRow(course = course, onClick = { onRecipeTap(course.recipe.id) })
                if (index < courses.lastIndex || freeItems.isNotEmpty()) DinnerDivider()
            }
            freeItems.forEachIndexed { index, item ->
                FreeDinnerItemRow(index = courses.size + index, name = item.name)
                if (index < freeItems.lastIndex) DinnerDivider()
            }
        }
    }
}

@Composable
private fun DinnerDrinksPanel(
    courses: List<DinnerCourseDto>,
    freeItems: List<DinnerFreeItemDto>,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    DinnerColumnPanel(
        title = stringResource(Res.string.dinner_summary_drinks_title),
        count = courses.sumOf { it.pairingCount() } + freeItems.size,
        compact = compact,
        modifier = modifier,
    ) {
        if (courses.isEmpty() && freeItems.isEmpty()) {
            Text(
                stringResource(Res.string.dinner_form_no_pairing),
                fontSize = 14.sp,
                color = InkTertiary,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                courses.forEach { course ->
                    course.pairedWines().forEach { wine ->
                        PairingCard(
                            title = wine.name,
                            subtitle = joinWineParts(wine.producer, wine.vintage),
                            courseName = course.recipe.name,
                            badge = { WineBadge(wine) },
                        )
                    }
                    course.drinks.forEach { drink ->
                        PairingCard(
                            title = drink.name,
                            subtitle = joinWineParts(drink.producer, drink.origin),
                            courseName = course.recipe.name,
                            badge = { DrinkBadge(drink) },
                        )
                    }
                }
                freeItems.forEach { item -> FreeDrinkCard(name = item.name) }
            }
        }
    }
}

@Composable
private fun DinnerColumnPanel(
    title: String,
    count: Int,
    compact: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    SectionBand(
        title = title,
        modifier = modifier,
        compact = compact,
        containerColor = CreamBackground,
        action = { DinnerCountPill(count = count) },
    ) {
        content()
    }
}

@Composable
private fun DinnerCountPill(count: Int) {
    Surface(shape = CircleShape, color = BorderRule.copy(alpha = 0.55f)) {
        Text(
            "$count",
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            fontSize = 12.sp,
            color = InkSecondary,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun DinnerDetailHeader(
    dinner: DinnerDto,
    compact: Boolean,
    isAddingToShopping: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onCook: () -> Unit,
    onAddToShopping: () -> Unit,
) {
    if (compact) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { BackButton(onClick = onBack) }
            DinnerTitleBlock(dinner = dinner, compact = true)
            DinnerActionRow(
                compact = true,
                isAddingToShopping = isAddingToShopping,
                onCook = onCook,
                onEdit = onEdit,
                onAddToShopping = onAddToShopping,
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            )
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.Top,
        ) {
            BackButton(onClick = onBack)
            DinnerTitleBlock(dinner = dinner, compact = false, modifier = Modifier.weight(1f))
            DinnerActionRow(
                compact = false,
                isAddingToShopping = isAddingToShopping,
                onCook = onCook,
                onEdit = onEdit,
                onAddToShopping = onAddToShopping,
            )
        }
    }
}

@Composable
private fun BackButton(onClick: () -> Unit) {
    Surface(
        modifier = Modifier.size(48.dp),
        shape = CircleShape,
        color = CreamBackground,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        IconButton(onClick = onClick, modifier = Modifier.fillMaxSize()) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(Res.string.a11y_go_back),
                tint = InkPrimary,
            )
        }
    }
}

@Composable
private fun DinnerTitleBlock(dinner: DinnerDto, compact: Boolean, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = dinner.name,
            fontSize = if (compact) 42.sp else 56.sp,
            lineHeight = if (compact) 44.sp else 58.sp,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            color = InkPrimary,
            maxLines = if (compact) 3 else 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text =
                stringResource(
                    Res.string.dinner_meta,
                    "${dinner.courses.size + dinner.freeItems.count { it.kind == DinnerFreeItemKindDto.Food }}",
                    "${dinner.servings}",
                ),
            fontSize = 15.sp,
            color = InkSecondary,
        )
    }
}

@Composable
private fun FreeDinnerItemRow(index: Int, name: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            modifier = Modifier.size(38.dp),
            shape = CircleShape,
            color = CardBackground,
            border = BorderStroke(1.dp, Accent.copy(alpha = 0.35f)),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("${index + 1}", color = Accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
        Text(
            name,
            modifier = Modifier.weight(1f),
            fontSize = 21.sp,
            lineHeight = 25.sp,
            fontWeight = FontWeight.Bold,
            color = InkPrimary,
        )
    }
}

@Composable
private fun FreeDrinkCard(name: String) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CardBackground,
        border = BorderStroke(1.dp, BorderRule),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(width = 52.dp, height = 72.dp),
                shape = RoundedCornerShape(18.dp),
                color = Accent,
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.WineBar, contentDescription = null, tint = Color.White)
                }
            }
            Text(
                name,
                modifier = Modifier.weight(1f),
                fontSize = 17.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Bold,
                color = InkPrimary,
            )
        }
    }
}

@Composable
private fun DinnerActionRow(
    compact: Boolean,
    isAddingToShopping: Boolean,
    onCook: () -> Unit,
    onEdit: () -> Unit,
    onAddToShopping: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DinnerActionButton(
            label = stringResource(Res.string.action_cook),
            onClick = onCook,
            icon = Icons.Outlined.Restaurant,
            containerColor = AccentDark,
        )
        DinnerActionButton(
            label = stringResource(Res.string.action_edit_dinner),
            onClick = onEdit,
            icon = Icons.Outlined.Edit,
        )
        DinnerActionButton(
            label = stringResource(Res.string.action_add_to_shopping),
            onClick = onAddToShopping,
            icon = Icons.Outlined.ShoppingCart,
            showLabel = !compact,
            isLoading = isAddingToShopping,
        )
    }
}

@Composable
private fun DinnerActionButton(
    label: String,
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true,
    isLoading: Boolean = false,
    containerColor: Color = Accent,
) {
    EditorialHeaderActionButton(
        label = label,
        modifier = modifier,
        onClick = onClick,
        icon = icon,
        showLabel = showLabel,
        isLoading = isLoading,
        containerColor = containerColor,
    )
}

@Composable
private fun CourseRow(course: DinnerCourseDto, onClick: () -> Unit) {
    val hasWines = course.pairedWines().isNotEmpty()
    val hasDrinks = course.drinks.isNotEmpty()
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            modifier = Modifier.size(38.dp),
            shape = CircleShape,
            color = CardBackground,
            border = BorderStroke(1.dp, Accent.copy(alpha = 0.35f)),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "${course.position + 1}",
                    color = Accent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                course.recipe.name,
                fontSize = 21.sp,
                lineHeight = 25.sp,
                fontWeight = FontWeight.Bold,
                color = InkPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(formatTime(course.recipe.time), fontSize = 13.sp, color = InkTertiary)
                Text(
                    stringResource(Res.string.dinner_summary_servings, "${course.recipe.servings}"),
                    fontSize = 13.sp,
                    color = InkTertiary,
                )
                if (hasWines || hasDrinks) {
                    Icon(
                        if (hasWines) Icons.Outlined.WineBar else Icons.Outlined.LocalBar,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = Accent,
                    )
                }
            }
        }
    }
}

@Composable
private fun PairingCard(
    title: String,
    subtitle: String,
    courseName: String,
    badge: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CardBackground,
        border = BorderStroke(1.dp, BorderRule),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            badge()
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    title,
                    fontSize = 17.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    subtitle,
                    fontSize = 13.sp,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Surface(shape = CircleShape, color = Accent.copy(alpha = 0.1f)) {
                    Text(
                        text = courseName,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun WineBadge(wine: WineDto) {
    Surface(
        modifier = Modifier.size(width = 52.dp, height = 72.dp),
        shape = RoundedCornerShape(18.dp),
        color = wineDisplayColor(wine),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                wine.type.take(1).uppercase(),
                color = Color.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun DrinkBadge(drink: DrinkDto) {
    Surface(
        modifier = Modifier.size(width = 52.dp, height = 72.dp),
        shape = RoundedCornerShape(18.dp),
        color = Accent,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                drink.category.take(1).uppercase(),
                color = Color.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun DinnerDivider() {
    Surface(modifier = Modifier.fillMaxWidth().height(1.dp), color = BorderRule, content = {})
}

private fun DinnerCourseDto.pairedWines(): List<WineDto> =
    (wines + listOfNotNull(wine)).distinctBy { it.id }

private fun DinnerCourseDto.pairingCount(): Int = pairedWines().size + drinks.size

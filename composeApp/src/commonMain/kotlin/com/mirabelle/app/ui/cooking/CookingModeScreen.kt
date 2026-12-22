package com.mirabelle.app.ui.cooking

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.LocalBar
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.WineBar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirabelle.app.i18n.asString
import com.mirabelle.app.platform.KeepScreenAwake
import com.mirabelle.app.theme.Accent
import com.mirabelle.app.theme.AccentDark
import com.mirabelle.app.theme.AccentLight
import com.mirabelle.app.theme.BorderRule
import com.mirabelle.app.theme.CreamBackground
import com.mirabelle.app.theme.GreenCheck
import com.mirabelle.app.theme.InkPrimary
import com.mirabelle.app.theme.InkSecondary
import com.mirabelle.app.theme.InkTertiary
import com.mirabelle.app.ui.components.ActionDock
import com.mirabelle.app.ui.components.ErrorCard
import com.mirabelle.app.ui.components.RemoteImage
import com.mirabelle.app.ui.components.RitualCheckRow
import com.mirabelle.app.ui.components.RitualModeScaffold
import com.mirabelle.app.ui.components.SectionBand
import com.mirabelle.app.ui.components.capitalizeFirstLetterForDisplay
import com.mirabelle.shared.dto.CookingSessionSourceDto
import com.mirabelle.shared.dto.CookingTimerDto
import com.mirabelle.shared.dto.CookingTimerStatusDto
import com.mirabelle.shared.dto.DinnerFreeItemKindDto
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.a11y_go_back
import mirabelle.composeapp.generated.resources.a11y_timer_complete
import mirabelle.composeapp.generated.resources.a11y_timer_pause
import mirabelle.composeapp.generated.resources.a11y_timer_reset
import mirabelle.composeapp.generated.resources.a11y_timer_start
import mirabelle.composeapp.generated.resources.cooking_active_step
import mirabelle.composeapp.generated.resources.cooking_course_label
import mirabelle.composeapp.generated.resources.cooking_extras
import mirabelle.composeapp.generated.resources.cooking_hide
import mirabelle.composeapp.generated.resources.cooking_next_step
import mirabelle.composeapp.generated.resources.cooking_no_steps
import mirabelle.composeapp.generated.resources.cooking_previous_step
import mirabelle.composeapp.generated.resources.section_ingredients
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun RecipeCookingScreen(
    recipeId: String,
    servings: Int,
    onBack: () -> Unit,
    viewModel: CookingModeViewModel =
        koinViewModel(key = "recipe-cooking-$recipeId-$servings") {
            parametersOf(CookingSessionSourceDto.Recipe(recipeId), servings)
        },
) {
    CookingModeScreen(onBack = onBack, viewModel = viewModel)
}

@Composable
fun DinnerCookingScreen(
    dinnerId: String,
    onBack: () -> Unit,
    viewModel: CookingModeViewModel =
        koinViewModel(key = "dinner-cooking-$dinnerId") {
            parametersOf(CookingSessionSourceDto.Dinner(dinnerId), 1)
        },
) {
    CookingModeScreen(onBack = onBack, viewModel = viewModel)
}

@Composable
private fun CookingModeScreen(onBack: () -> Unit, viewModel: CookingModeViewModel) {
    KeepScreenAwake()
    val state by viewModel.state.collectAsState()
    val activeRecipe = state.recipes.getOrNull(state.activeRecipeIndex)
    val activeStep = activeRecipe?.steps?.getOrNull(state.activeStepIndex)

    when {
        state.isLoading -> {
            RitualModeScaffold(maxContentWidth = 1180.dp) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Accent)
                }
            }
        }
        state.error != null && state.recipes.isEmpty() -> {
            RitualModeScaffold(maxContentWidth = 1180.dp) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    ErrorCard(
                        message = state.error?.asString().orEmpty(),
                        onRetry = viewModel::retry,
                    )
                }
            }
        }
        else -> {
            RitualModeScaffold(
                maxContentWidth = 1180.dp,
                header = { compact ->
                    CookingHeader(state = state, compact = compact, onBack = onBack)
                },
                dock = { compact ->
                    CookingStepDock(
                        activeStep = activeStep,
                        compact = compact,
                        onPreviousStep = viewModel::previousStep,
                        onNextStep = viewModel::nextStep,
                    )
                },
            ) { compact ->
                CookingContent(
                    state = state,
                    compact = compact,
                    onSelectRecipe = viewModel::selectRecipe,
                    onToggleIngredient = viewModel::toggleIngredient,
                    onStartTimer = viewModel::startTimer,
                    onPauseTimer = viewModel::pauseTimer,
                    onResetTimer = viewModel::resetTimer,
                    onCompleteTimer = viewModel::completeTimer,
                )
            }
        }
    }
}

@Composable
private fun CookingContent(
    state: CookingModeUiState,
    compact: Boolean,
    onSelectRecipe: (Int) -> Unit,
    onToggleIngredient: (String, String) -> Unit,
    onStartTimer: (String) -> Unit,
    onPauseTimer: (String) -> Unit,
    onResetTimer: (String) -> Unit,
    onCompleteTimer: (String) -> Unit,
) {
    val activeRecipe = state.recipes.getOrNull(state.activeRecipeIndex)
    val activeStep = activeRecipe?.steps?.getOrNull(state.activeStepIndex)
    var ingredientsExpanded by remember(activeRecipe?.recipeId) { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(if (compact) 14.dp else 18.dp),
    ) {
        if (state.recipes.size > 1) {
            CourseSwitcher(
                recipes = state.recipes,
                activeIndex = state.activeRecipeIndex,
                onSelectRecipe = onSelectRecipe,
            )
        }

        activeRecipe?.let { recipe ->
            if (recipe.pairingLabels.isNotEmpty()) {
                PairingStrip(labels = recipe.pairingLabels)
            }
            StepNavigator(
                recipe = recipe,
                activeStep = activeStep,
                activeStepIndex = state.activeStepIndex,
                compact = compact,
                onStartTimer = onStartTimer,
                onPauseTimer = onPauseTimer,
                onResetTimer = onResetTimer,
                onCompleteTimer = onCompleteTimer,
            )
            IngredientChecklist(
                recipe = recipe,
                compact = compact,
                expanded = ingredientsExpanded,
                onToggleExpanded = { ingredientsExpanded = !ingredientsExpanded },
                onToggleIngredient = onToggleIngredient,
            )
        }

        if (state.extras.isNotEmpty()) {
            ExtrasPanel(extras = state.extras, compact = compact)
        }

        if (state.error != null) {
            Text(state.error.asString(), color = Accent, fontSize = 13.sp)
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun CookingHeader(state: CookingModeUiState, compact: Boolean, onBack: () -> Unit) {
    if (compact) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BackButton(onBack)
                Spacer(Modifier.weight(1f))
            }
            CookingTitle(state = state, compact = true)
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.Top,
        ) {
            BackButton(onBack)
            CookingTitle(state = state, compact = false, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun CookingTitle(
    state: CookingModeUiState,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = state.title,
            fontSize = if (compact) 40.sp else 54.sp,
            lineHeight = if (compact) 43.sp else 56.sp,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            color = InkPrimary,
            maxLines = if (compact) 3 else 2,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(state.subtitle, fontSize = 15.sp, color = InkSecondary)
            if (state.isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = Accent,
                )
            }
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
private fun CourseSwitcher(
    recipes: List<CookingRecipeUiModel>,
    activeIndex: Int,
    onSelectRecipe: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        recipes.forEachIndexed { index, recipe ->
            val selected = index == activeIndex
            Surface(
                modifier = Modifier.heightIn(min = 56.dp).clickable { onSelectRecipe(index) },
                shape = CircleShape,
                color = if (selected) Accent else CreamBackground,
                border = BorderStroke(1.dp, if (selected) Accent else BorderRule),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        recipe.coursePosition?.let {
                            stringResource(Res.string.cooking_course_label, "${it + 1}")
                        } ?: "${index + 1}",
                        color = if (selected) Color.White else Accent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                    )
                    Text(
                        recipe.recipeName,
                        color = if (selected) Color.White else InkPrimary,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun PairingStrip(labels: List<String>) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        labels.forEachIndexed { index, label ->
            Surface(shape = CircleShape, color = AccentLight) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (index == 0) Icons.Outlined.WineBar else Icons.Outlined.LocalBar,
                        contentDescription = null,
                        tint = Accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(label, color = InkPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun IngredientChecklist(
    recipe: CookingRecipeUiModel,
    compact: Boolean,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onToggleIngredient: (String, String) -> Unit,
) {
    val checked = recipe.ingredients.count { it.checked }
    SectionBand(
        title = stringResource(Res.string.section_ingredients),
        compact = compact,
        containerColor = CreamBackground,
        action = {
            TextButton(onClick = onToggleExpanded) {
                Text(
                    if (expanded) stringResource(Res.string.cooking_hide)
                    else "$checked/${recipe.ingredients.size}",
                    color = Accent,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
    ) {
        if (!expanded) return@SectionBand
        recipe.ingredients.forEach { ingredient ->
            RitualCheckRow(
                checked = ingredient.checked,
                title = ingredient.name.capitalizeFirstLetterForDisplay(),
                onToggle = { onToggleIngredient(recipe.recipeId, ingredient.id) },
                checkedColor = GreenCheck,
                trailing = {
                    Text(
                        ingredient.quantity,
                        fontSize = if (compact) 16.sp else 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (ingredient.checked) InkTertiary else AccentDark,
                    )
                },
            )
        }
    }
}

@Composable
private fun StepNavigator(
    recipe: CookingRecipeUiModel,
    activeStep: CookingStepUiModel?,
    activeStepIndex: Int,
    compact: Boolean,
    onStartTimer: (String) -> Unit,
    onPauseTimer: (String) -> Unit,
    onResetTimer: (String) -> Unit,
    onCompleteTimer: (String) -> Unit,
) {
    SectionBand(title = stringResource(Res.string.cooking_active_step), compact = compact) {
        if (activeStep == null) {
            Text(stringResource(Res.string.cooking_no_steps), color = InkTertiary)
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(shape = CircleShape, color = Accent) {
                    Text(
                        "${activeStepIndex + 1}/${recipe.steps.size}",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.weight(1f))
            }
            activeStep.images.firstOrNull()?.let { image ->
                Surface(
                    modifier = Modifier.fillMaxWidth().height(if (compact) 210.dp else 300.dp),
                    shape = RoundedCornerShape(if (compact) 20.dp else 24.dp),
                    color = CreamBackground,
                    border = BorderStroke(1.dp, BorderRule),
                ) {
                    RemoteImage(
                        image = image,
                        modifier = Modifier.fillMaxSize(),
                        contentDescription = activeStep.text,
                        contentScale = ContentScale.Fit,
                        clipRadius = if (compact) 20.dp else 24.dp,
                    )
                }
            }
            Text(
                activeStep.text,
                fontSize = if (compact) 27.sp else 34.sp,
                lineHeight = if (compact) 35.sp else 43.sp,
                fontWeight = FontWeight.SemiBold,
                color = InkPrimary,
            )
            if (activeStep.timers.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    activeStep.timers.forEach { timer ->
                        TimerRow(
                            timer = timer,
                            onStart = onStartTimer,
                            onPause = onPauseTimer,
                            onReset = onResetTimer,
                            onComplete = onCompleteTimer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CookingStepDock(
    activeStep: CookingStepUiModel?,
    compact: Boolean,
    onPreviousStep: () -> Unit,
    onNextStep: () -> Unit,
) {
    if (activeStep == null) return
    ActionDock(compact = compact) { dockModifier ->
        Row(modifier = dockModifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StepNavButton(
                label = stringResource(Res.string.cooking_previous_step),
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                onClick = onPreviousStep,
                modifier = Modifier.weight(1f),
            )
            StepNavButton(
                label = stringResource(Res.string.cooking_next_step),
                icon = Icons.AutoMirrored.Filled.ArrowForward,
                onClick = onNextStep,
                modifier = Modifier.weight(1f).testTag("cooking-next"),
            )
        }
    }
}

@Composable
private fun TimerRow(
    timer: CookingTimerDto,
    onStart: (String) -> Unit,
    onPause: (String) -> Unit,
    onReset: (String) -> Unit,
    onComplete: (String) -> Unit,
) {
    val timerToggleDescription =
        stringResource(
            if (timer.status == CookingTimerStatusDto.Running) Res.string.a11y_timer_pause
            else Res.string.a11y_timer_start
        )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = CreamBackground,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Outlined.Timer, contentDescription = null, tint = Accent)
            Column(Modifier.weight(1f)) {
                Text(timer.label, fontSize = 13.sp, color = InkSecondary)
                Text(
                    formatSeconds(timer.remainingSeconds),
                    fontSize = 30.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkPrimary,
                )
            }
            IconButton(
                onClick = {
                    if (timer.status == CookingTimerStatusDto.Running) onPause(timer.id)
                    else onStart(timer.id)
                }
            ) {
                Icon(
                    if (timer.status == CookingTimerStatusDto.Running) Icons.Filled.Pause
                    else Icons.Filled.PlayArrow,
                    contentDescription = timerToggleDescription,
                    tint = Accent,
                )
            }
            IconButton(onClick = { onReset(timer.id) }) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = stringResource(Res.string.a11y_timer_reset),
                    tint = InkSecondary,
                )
            }
            IconButton(onClick = { onComplete(timer.id) }) {
                Icon(
                    Icons.Filled.Done,
                    contentDescription = stringResource(Res.string.a11y_timer_complete),
                    tint = InkSecondary,
                )
            }
        }
    }
}

@Composable
private fun StepNavButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp),
        shape = CircleShape,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = if (primary) GreenCheck else CreamBackground,
                contentColor = if (primary) Color.White else Accent,
            ),
        border = if (primary) null else BorderStroke(1.dp, BorderRule),
    ) {
        Icon(icon, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(label, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ExtrasPanel(extras: List<CookingExtraUiModel>, compact: Boolean) {
    SectionBand(title = stringResource(Res.string.cooking_extras), compact = compact) {
        extras.forEach { extra ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(modifier = Modifier.size(38.dp), shape = CircleShape, color = AccentLight) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            if (extra.kind == DinnerFreeItemKindDto.Drink) Icons.Outlined.LocalBar
                            else Icons.Outlined.Restaurant,
                            contentDescription = null,
                            tint = Accent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Text(
                    extra.name,
                    fontSize = 20.sp,
                    lineHeight = 25.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkPrimary,
                )
            }
        }
    }
}

private fun formatSeconds(seconds: Int): String {
    val safeSeconds = seconds.coerceAtLeast(0)
    val hours = safeSeconds / 3600
    val minutes = (safeSeconds % 3600) / 60
    val remainingSeconds = safeSeconds % 60
    return if (hours > 0) {
        "$hours:${minutes.toString().padStart(2, '0')}:${remainingSeconds.toString().padStart(2, '0')}"
    } else {
        "$minutes:${remainingSeconds.toString().padStart(2, '0')}"
    }
}

package com.mirabelle.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.LocalBar
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.WineBar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirabelle.app.theme.Accent
import com.mirabelle.app.theme.AccentDark
import com.mirabelle.app.theme.Background
import com.mirabelle.app.theme.BorderRule
import com.mirabelle.app.theme.CardBackground
import com.mirabelle.app.theme.CocktailColor
import com.mirabelle.app.theme.CreamBackground
import com.mirabelle.app.theme.GreenCheck
import com.mirabelle.app.theme.InkPrimary
import com.mirabelle.app.theme.InkSecondary
import com.mirabelle.app.theme.InkTertiary
import com.mirabelle.app.theme.RecipePlaceholderHerb
import com.mirabelle.app.theme.WineRed
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.action_cancel
import mirabelle.composeapp.generated.resources.action_delete
import org.jetbrains.compose.resources.stringResource

data class DomainAccent(val color: Color, val icon: ImageVector)

object DomainAccents {
    val Recipe = DomainAccent(RecipePlaceholderHerb, Icons.Outlined.Restaurant)
    val Wine = DomainAccent(WineRed, Icons.Outlined.WineBar)
    val Drink = DomainAccent(AccentDark, Icons.Outlined.LocalBar)
    val Cocktail = DomainAccent(CocktailColor, Icons.Outlined.LocalBar)
    val Dinner = DomainAccent(Accent, Icons.Outlined.Restaurant)
    val Shopping = DomainAccent(GreenCheck, Icons.Outlined.ShoppingCart)
    val Cooking = DomainAccent(GreenCheck, Icons.Outlined.Restaurant)
}

@Composable
fun MirabelleResponsiveSurface(
    modifier: Modifier = Modifier,
    maxContentWidth: Dp? = null,
    content: @Composable (compact: Boolean) -> Unit,
) {
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier = modifier.fillMaxSize().background(Background)
    ) {
        val compact = maxWidth < 760.dp
        val outerPadding = if (compact) 14.dp else 24.dp
        val maxWidthModifier =
            if (maxContentWidth != null) {
                Modifier.widthIn(max = maxContentWidth).align(Alignment.TopCenter)
            } else {
                Modifier
            }

        Surface(
            modifier =
                Modifier.fillMaxSize()
                    .padding(horizontal = outerPadding, vertical = 12.dp)
                    .then(maxWidthModifier),
            shape = RoundedCornerShape(if (compact) 28.dp else 38.dp),
            color = CardBackground,
            border = BorderStroke(1.dp, BorderRule),
            shadowElevation = 1.dp,
        ) {
            content(compact)
        }
    }
}

@Composable
fun MirabelleSurfaceColumn(
    modifier: Modifier = Modifier,
    maxContentWidth: Dp? = null,
    contentPadding: (compact: Boolean) -> PaddingValues = { compact ->
        PaddingValues(
            horizontal = if (compact) 18.dp else 28.dp,
            vertical = if (compact) 20.dp else 22.dp,
        )
    },
    verticalArrangement: (compact: Boolean) -> Arrangement.Vertical = { Arrangement.Top },
    content: @Composable ColumnScope.(compact: Boolean) -> Unit,
) {
    MirabelleResponsiveSurface(modifier = modifier, maxContentWidth = maxContentWidth) { compact ->
        Column(
            modifier = Modifier.fillMaxSize().padding(contentPadding(compact)),
            verticalArrangement = verticalArrangement(compact),
        ) {
            content(compact)
        }
    }
}

@Composable
fun EditorialPageScaffold(
    modifier: Modifier = Modifier,
    maxContentWidth: Dp? = null,
    contentPadding: (compact: Boolean) -> PaddingValues = { compact ->
        PaddingValues(
            horizontal = if (compact) 18.dp else 28.dp,
            vertical = if (compact) 20.dp else 22.dp,
        )
    },
    content: @Composable ColumnScope.(compact: Boolean) -> Unit,
) {
    MirabelleSurfaceColumn(
        modifier = modifier,
        maxContentWidth = maxContentWidth,
        contentPadding = contentPadding,
        content = content,
    )
}

@Composable
fun RitualModeScaffold(
    modifier: Modifier = Modifier,
    maxContentWidth: Dp? = null,
    contentPadding: (compact: Boolean) -> PaddingValues = { compact ->
        PaddingValues(
            horizontal = if (compact) 14.dp else 24.dp,
            vertical = if (compact) 14.dp else 20.dp,
        )
    },
    header: @Composable ColumnScope.(compact: Boolean) -> Unit = {},
    dock: @Composable ColumnScope.(compact: Boolean) -> Unit = {},
    content: @Composable ColumnScope.(compact: Boolean) -> Unit,
) {
    MirabelleResponsiveSurface(modifier = modifier, maxContentWidth = maxContentWidth) { compact ->
        Column(
            modifier = Modifier.fillMaxSize().padding(contentPadding(compact)),
            verticalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 16.dp),
        ) {
            header(compact)
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 16.dp),
            ) {
                content(compact)
            }
            dock(compact)
        }
    }
}

@Composable
fun SectionBand(
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
    containerColor: Color = CardBackground,
    borderColor: Color = BorderRule,
    compact: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (compact) 20.dp else 24.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(if (compact) 14.dp else 18.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    title,
                    modifier = Modifier.weight(1f),
                    fontSize = if (compact) 18.sp else 20.sp,
                    lineHeight = if (compact) 23.sp else 25.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                action?.invoke()
            }
            content()
        }
    }
}

@Composable
fun ActionDock(
    modifier: Modifier = Modifier,
    compact: Boolean,
    containerColor: Color = CreamBackground,
    borderColor: Color = BorderRule,
    content: @Composable (Modifier) -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (compact) 22.dp else 28.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 1.dp,
    ) {
        val innerModifier =
            Modifier.fillMaxWidth()
                .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = 12.dp)
        content(innerModifier)
    }
}

@Composable
fun CompactMetric(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    accentColor: Color = GreenCheck,
    compact: Boolean = false,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(if (compact) 16.dp else 18.dp),
        color = accentColor.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.22f)),
    ) {
        Column(
            modifier =
                Modifier.padding(horizontal = if (compact) 12.dp else 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                value,
                fontSize = if (compact) 21.sp else 24.sp,
                lineHeight = if (compact) 24.sp else 27.sp,
                fontWeight = FontWeight.Bold,
                color = InkPrimary,
                maxLines = 1,
            )
            Text(
                label,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun EditorialFormSection(
    title: String,
    compact: Boolean,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    SectionBand(
        title = title,
        modifier = modifier,
        compact = compact,
        action = action,
        containerColor = CreamBackground,
        content = content,
    )
}

@Composable
fun EditorialObjectCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    accent: DomainAccent = DomainAccents.Recipe,
    thumbnail: @Composable () -> Unit,
    metadata: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    MirabelleInteractiveCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = if (compact) 132.dp else 144.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(if (compact) 12.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 14.dp else 18.dp),
        ) {
            thumbnail()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    title,
                    fontSize = if (compact) 22.sp else 24.sp,
                    lineHeight = if (compact) 26.sp else 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    subtitle,
                    fontSize = 15.sp,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (metadata != null || actions != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        metadata?.invoke()
                        Spacer(Modifier.weight(1f))
                        actions?.invoke(this)
                    }
                } else {
                    Surface(shape = CircleShape, color = accent.color.copy(alpha = 0.12f)) {
                        Icon(
                            accent.icon,
                            contentDescription = null,
                            tint = accent.color,
                            modifier = Modifier.padding(6.dp).size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RitualCheckRow(
    checked: Boolean,
    title: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    checkedColor: Color = GreenCheck,
    uncheckedContainerColor: Color = Color.Transparent,
    checkedContainerColor: Color = GreenCheck.copy(alpha = 0.04f),
    borderColor: Color = BorderRule,
    uncheckedCheckBorderColor: Color = BorderRule,
    textColor: Color = InkPrimary,
    checkedTextColor: Color = InkTertiary,
    subtitleColor: Color = InkTertiary,
    minHeight: Dp = 62.dp,
) {
    val resolvedTextColor = if (checked) checkedTextColor else textColor
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(if (checked) checkedContainerColor else uncheckedContainerColor)
                .border(BorderStroke(1.dp, borderColor), RoundedCornerShape(16.dp))
                .heightIn(min = minHeight)
                .clickable(onClick = onToggle)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RitualCheckGlyph(
            checked = checked,
            checkedColor = checkedColor,
            uncheckedBorderColor = uncheckedCheckBorderColor,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                fontSize = 16.sp,
                lineHeight = 21.sp,
                color = resolvedTextColor,
                textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            subtitle?.let {
                Text(
                    it,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
private fun RitualCheckGlyph(checked: Boolean, checkedColor: Color, uncheckedBorderColor: Color) {
    Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier =
                Modifier.size(20.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (checked) checkedColor else Color.Transparent)
                    .border(
                        BorderStroke(1.5.dp, if (checked) checkedColor else uncheckedBorderColor),
                        RoundedCornerShape(5.dp),
                    ),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
fun MirabellePageTitle(
    text: String,
    compact: Boolean,
    modifier: Modifier = Modifier,
    compactSize: TextUnit = 42.sp,
    expandedSize: TextUnit = 56.sp,
    compactLineHeight: TextUnit = 46.sp,
    expandedLineHeight: TextUnit = 60.sp,
    fontFamily: FontFamily? = FontFamily.Serif,
) {
    Text(
        text = text,
        modifier = modifier,
        fontSize = if (compact) compactSize else expandedSize,
        lineHeight = if (compact) compactLineHeight else expandedLineHeight,
        fontFamily = fontFamily,
        fontWeight = FontWeight.Bold,
        color = InkPrimary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun MirabelleListHeader(
    title: String,
    compact: Boolean,
    modifier: Modifier = Modifier,
    controlMinWidth: Dp = 320.dp,
    controlMaxWidth: Dp = 520.dp,
    control: (@Composable (Modifier) -> Unit)? = null,
    action: @Composable (Modifier) -> Unit,
) {
    if (compact) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MirabellePageTitle(
                text = title,
                compact = true,
                compactSize = 34.sp,
                compactLineHeight = 38.sp,
                fontFamily = null,
            )
            control?.invoke(Modifier.fillMaxWidth())
            action(Modifier.fillMaxWidth())
        }
    } else {
        if (control == null) {
            Row(
                modifier = modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MirabellePageTitle(
                    text = title,
                    compact = false,
                    modifier = Modifier.weight(1f),
                    expandedSize = 42.sp,
                    expandedLineHeight = 46.sp,
                    fontFamily = null,
                )
                action(Modifier)
            }
        } else {
            Row(
                modifier = modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    MirabellePageTitle(
                        text = title,
                        compact = false,
                        expandedSize = 42.sp,
                        expandedLineHeight = 46.sp,
                        fontFamily = null,
                    )
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    control(Modifier.widthIn(min = controlMinWidth, max = controlMaxWidth))
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    action(Modifier)
                }
            }
        }
    }
}

@Composable
fun MirabellePrimaryActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Default.Add,
    enabled: Boolean = true,
    containerColor: Color = Accent,
    contentColor: Color = Color.White,
    disabledContainerColor: Color = containerColor.copy(alpha = 0.62f),
    disabledContentColor: Color = Color.White,
    minHeight: Dp = 54.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 22.dp, vertical = 13.dp),
    iconSize: Dp = 20.dp,
    textSize: TextUnit = 16.sp,
    border: BorderStroke? = null,
) {
    val resolvedContentColor = if (enabled) contentColor else disabledContentColor
    Button(
        onClick = onClick,
        enabled = enabled,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = containerColor,
                contentColor = contentColor,
                disabledContainerColor = disabledContainerColor,
                disabledContentColor = disabledContentColor,
            ),
        contentPadding = contentPadding,
        modifier = modifier.defaultMinSize(minHeight = minHeight),
        shape = CircleShape,
        border = border,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = resolvedContentColor,
            modifier = Modifier.size(iconSize),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            label,
            fontSize = textSize,
            fontWeight = FontWeight.Bold,
            color = resolvedContentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun MirabelleSecondaryActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Default.Add,
    enabled: Boolean = true,
    minHeight: Dp = 54.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 22.dp, vertical = 13.dp),
    iconSize: Dp = 20.dp,
    textSize: TextUnit = 16.sp,
) {
    MirabellePrimaryActionButton(
        label = label,
        onClick = onClick,
        modifier = modifier,
        icon = icon,
        enabled = enabled,
        containerColor = CreamBackground,
        contentColor = InkPrimary,
        disabledContainerColor = CreamBackground.copy(alpha = 0.62f),
        disabledContentColor = InkTertiary,
        minHeight = minHeight,
        contentPadding = contentPadding,
        iconSize = iconSize,
        textSize = textSize,
        border = BorderStroke(1.dp, BorderRule),
    )
}

@Composable
fun MirabelleSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = CreamBackground,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = TextStyle(fontSize = 14.sp, color = InkPrimary),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
            decorationBox = { innerTextField ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.Search,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 10.dp),
                        tint = InkTertiary,
                    )
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(placeholder, fontSize = 14.sp, color = InkTertiary)
                        }
                        innerTextField()
                    }
                }
            },
        )
    }
}

@Composable
fun MirabelleFilterPills(
    options: List<String>,
    selected: String,
    label: @Composable (String) -> String,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Surface(
                modifier = Modifier.clickable { onSelected(option) },
                shape = CircleShape,
                color = if (isSelected) Accent else CreamBackground,
                border = if (isSelected) null else BorderStroke(1.dp, BorderRule),
            ) {
                Text(
                    text = label(option),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) Color.White else InkSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun MirabelleStepper(value: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        MirabelleStepperButton(icon = Icons.Filled.Remove, enabled = value > 1) {
            onChange(value - 1)
        }
        Text(
            "$value",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = InkPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(36.dp),
        )
        MirabelleStepperButton(icon = Icons.Filled.Add, enabled = true) { onChange(value + 1) }
    }
}

@Composable
private fun MirabelleStepperButton(icon: ImageVector, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = if (enabled) Accent else BorderRule,
        modifier = Modifier.size(24.dp).clickable(enabled = enabled, onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
fun ConfirmActionDialog(
    title: String,
    body: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmColor: Color = WineRed,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = confirmColor),
            ) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
        },
    )
}

@Composable
fun ConfirmDeleteDialog(title: String, body: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ConfirmActionDialog(
        title = title,
        body = body,
        confirmText = stringResource(Res.string.action_delete),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

@Composable
fun MirabelleGrid(
    columns: Int,
    modifier: Modifier,
    verticalSpacing: Dp = 18.dp,
    horizontalSpacing: Dp = 20.dp,
    bottomPadding: Dp = 6.dp,
    content: LazyGridScope.() -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
        verticalArrangement = Arrangement.spacedBy(verticalSpacing),
        contentPadding = PaddingValues(bottom = bottomPadding),
        content = content,
    )
}

@Composable
fun MirabelleInteractiveCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    Surface(
        modifier =
            modifier
                .clip(shape)
                .hoverable(interactionSource)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                ),
        shape = shape,
        color = if (isHovered) CardBackground else Color.Transparent,
        border = BorderStroke(1.dp, if (isHovered) Accent.copy(alpha = 0.55f) else BorderRule),
        shadowElevation = 0.dp,
        content = content,
    )
}

@Composable
fun MirabelleThumbnailFrame(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    color: Color = CreamBackground,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = color,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        content()
    }
}

@Composable
fun MirabelleListCardSkeleton(
    compact: Boolean = false,
    lines: Int = 2,
    trailingLine: Boolean = false,
) {
    val imageSize = if (compact) 96.dp else 118.dp
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = CardBackground,
        border = BorderStroke(1.dp, BorderRule),
    ) {
        Row(
            modifier = Modifier.defaultMinSize(minHeight = imageSize + 22.dp).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 14.dp else 22.dp),
        ) {
            Box(
                Modifier.size(imageSize).clip(RoundedCornerShape(22.dp)).background(CreamBackground)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(lines) { index ->
                    Box(
                        Modifier.fillMaxWidth(if (index == 0) 0.86f else 0.62f)
                            .height(if (index == 0) 24.dp else 20.dp)
                            .background(CreamBackground)
                    )
                }
                if (trailingLine) {
                    Box(Modifier.width(110.dp).height(22.dp).background(CreamBackground))
                }
            }
        }
    }
}

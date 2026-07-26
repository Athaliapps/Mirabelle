package com.mirabelle.app.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirabelle.app.theme.Accent
import com.mirabelle.app.theme.BorderRule
import com.mirabelle.app.theme.CardBackground
import com.mirabelle.app.theme.CreamBackground
import com.mirabelle.app.theme.InkPrimary
import com.mirabelle.app.theme.InkSecondary
import com.mirabelle.app.theme.InkTertiary
import com.mirabelle.shared.dto.ImageDto
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.a11y_go_back
import org.jetbrains.compose.resources.stringResource

data class EditorialDetailFact(val label: String, val value: String)

data class EditorialDetailNote(val title: String, val body: String)

@Composable
fun EditorialDetailHeader(
    title: String,
    subtitle: String,
    accentColor: Color,
    actionLabel: String,
    compact: Boolean,
    onBack: () -> Unit,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    extraActions: @Composable RowScope.() -> Unit = {},
    supportingContent: @Composable ColumnScope.() -> Unit = {},
) {
    if (compact) {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EditorialBackButton(onClick = onBack)
                Spacer(Modifier.weight(1f))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    extraActions()
                    EditorialHeaderActionButton(label = actionLabel, onClick = onAction)
                }
            }
            EditorialTitleBlock(
                title = title,
                subtitle = subtitle,
                accentColor = accentColor,
                compact = true,
                supportingContent = supportingContent,
            )
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.Top,
        ) {
            EditorialBackButton(onClick = onBack)
            EditorialTitleBlock(
                title = title,
                subtitle = subtitle,
                accentColor = accentColor,
                compact = false,
                modifier = Modifier.weight(1f),
                supportingContent = supportingContent,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                extraActions()
                EditorialHeaderActionButton(label = actionLabel, onClick = onAction)
            }
        }
    }
}

@Composable
fun EditorialDetailHero(
    image: ImageDto?,
    title: String,
    accentColor: Color,
    placeholderIcon: ImageVector,
    compact: Boolean,
    modifier: Modifier = Modifier,
    showPlaceholder: Boolean = true,
) {
    if (image == null && !showPlaceholder) return

    val hasImage = image != null
    val radius = if (compact) 24.dp else 30.dp
    val height =
        when {
            hasImage && compact -> 240.dp
            hasImage -> 360.dp
            compact -> 118.dp
            else -> 150.dp
        }
    Surface(
        modifier = modifier.fillMaxWidth().height(height),
        shape = RoundedCornerShape(radius),
        color = accentColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, BorderRule),
    ) {
        if (image != null) {
            RemoteImage(
                image = image,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(radius)),
                contentDescription = title,
                contentScale = ContentScale.Fit,
                clipRadius = radius,
            )
        } else {
            EditorialHeroPlaceholder(accentColor = accentColor, icon = placeholderIcon)
        }
    }
}

@Composable
fun EditorialMediaPrimaryLayout(
    compact: Boolean,
    modifier: Modifier = Modifier,
    mediaWeight: Float = 0.92f,
    primaryWeight: Float = 1.08f,
    media: @Composable ColumnScope.() -> Unit,
    primary: @Composable ColumnScope.() -> Unit,
) {
    val spacing = if (compact) 16.dp else 18.dp
    if (compact) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing),
        ) {
            media()
            primary()
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier.weight(mediaWeight),
                verticalArrangement = Arrangement.spacedBy(spacing),
                content = media,
            )
            Column(modifier = Modifier.weight(primaryWeight), content = primary)
        }
    }
}

@Composable
fun EditorialDetailPanel(
    compact: Boolean,
    modifier: Modifier = Modifier,
    color: Color = CreamBackground,
    borderColor: Color = BorderRule,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (compact) 22.dp else 26.dp),
        color = color,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(if (compact) 16.dp else 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
fun EditorialIngredientLine(
    name: String,
    modifier: Modifier = Modifier,
    nameColor: Color = InkSecondary,
    quantityContent: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = name,
            modifier = Modifier.weight(1f),
            fontSize = 15.sp,
            lineHeight = 21.sp,
            color = nameColor,
        )
        quantityContent()
    }
}

@Composable
fun EditorialFactGrid(
    facts: List<EditorialDetailFact>,
    compact: Boolean,
    modifier: Modifier = Modifier,
    cardColor: Color = CardBackground,
    borderColor: Color = BorderRule,
    valueColor: Color = InkPrimary,
    labelColor: Color = InkTertiary,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        facts.chunked(2).forEach { rowFacts ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowFacts.forEach { fact ->
                    EditorialFactCard(
                        fact = fact,
                        cardColor = cardColor,
                        borderColor = borderColor,
                        valueColor = valueColor,
                        labelColor = labelColor,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (rowFacts.size == 1 && !compact) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun EditorialNotesSection(
    title: String,
    notes: List<EditorialDetailNote>,
    compact: Boolean,
    modifier: Modifier = Modifier,
    titleColor: Color = InkPrimary,
    cardColor: Color = CardBackground,
    borderColor: Color = BorderRule,
    bodyColor: Color = InkSecondary,
) {
    if (notes.isEmpty()) return

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        EditorialSectionTitle(text = title, compact = compact, color = titleColor)
        if (compact) {
            notes.forEach { note ->
                EditorialNoteCard(
                    note = note,
                    cardColor = cardColor,
                    borderColor = borderColor,
                    bodyColor = bodyColor,
                )
            }
        } else {
            notes.chunked(2).forEach { rowNotes ->
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    rowNotes.forEach { note ->
                        EditorialNoteCard(
                            note = note,
                            cardColor = cardColor,
                            borderColor = borderColor,
                            bodyColor = bodyColor,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rowNotes.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun EditorialSectionTitle(
    text: String,
    compact: Boolean,
    modifier: Modifier = Modifier,
    color: Color = InkPrimary,
) {
    Text(
        text = text,
        modifier = modifier,
        fontSize = if (compact) 23.sp else 26.sp,
        lineHeight = if (compact) 28.sp else 31.sp,
        fontWeight = FontWeight.Bold,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun EditorialBackButton(onClick: () -> Unit) {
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
fun EditorialHeaderActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    showLabel: Boolean = true,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    containerColor: Color = Accent,
    contentColor: Color = Color.White,
) {
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = containerColor,
                contentColor = contentColor,
                disabledContainerColor = containerColor.copy(alpha = 0.6f),
                disabledContentColor = contentColor.copy(alpha = 0.82f),
            ),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 13.dp),
        modifier =
            modifier
                .heightIn(min = 54.dp)
                .then(if (showLabel) Modifier else Modifier.defaultMinSize(minWidth = 54.dp)),
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = contentColor,
                strokeWidth = 2.dp,
            )
        } else {
            icon?.let {
                Icon(
                    imageVector = it,
                    contentDescription = if (showLabel) null else label,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp),
                )
                if (showLabel) Spacer(Modifier.width(8.dp))
            }
            if (showLabel) {
                Text(
                    text = label,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun EditorialTitleBlock(
    title: String,
    subtitle: String,
    accentColor: Color,
    compact: Boolean,
    modifier: Modifier = Modifier,
    supportingContent: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Surface(
                modifier =
                    Modifier.padding(top = if (compact) 10.dp else 14.dp)
                        .size(if (compact) 24.dp else 30.dp),
                shape = CircleShape,
                color = accentColor,
            ) {}
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                fontSize = if (compact) 42.sp else 56.sp,
                lineHeight = if (compact) 44.sp else 58.sp,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                color = InkPrimary,
                maxLines = if (compact) 3 else 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = subtitle,
                fontSize = if (compact) 15.sp else 16.sp,
                lineHeight = 22.sp,
                color = InkSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(8.dp))
        supportingContent()
    }
}

@Composable
private fun EditorialHeroPlaceholder(accentColor: Color, icon: ImageVector) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Surface(modifier = Modifier.size(72.dp), shape = CircleShape, color = accentColor) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(36.dp),
                )
            }
        }
    }
}

@Composable
private fun EditorialFactCard(
    fact: EditorialDetailFact,
    cardColor: Color,
    borderColor: Color,
    valueColor: Color,
    labelColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.heightIn(min = 86.dp),
        shape = RoundedCornerShape(18.dp),
        color = cardColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = fact.value,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(text = fact.label, fontSize = 12.sp, color = labelColor, maxLines = 1)
        }
    }
}

@Composable
private fun EditorialNoteCard(
    note: EditorialDetailNote,
    cardColor: Color,
    borderColor: Color,
    bodyColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = cardColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(
                text = note.title,
                fontSize = 22.sp,
                lineHeight = 27.sp,
                fontWeight = FontWeight.Bold,
                color = InkPrimary,
            )
            Spacer(Modifier.height(8.dp))
            Text(text = note.body, fontSize = 14.sp, lineHeight = 21.sp, color = bodyColor)
        }
    }
}

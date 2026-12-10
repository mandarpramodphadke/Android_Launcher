package com.ailauncher.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ailauncher.domain.model.CardStyle
import com.ailauncher.domain.model.TypeStyle
import com.ailauncher.presentation.theme.Elevation
import com.ailauncher.presentation.theme.LauncherTheme
import com.ailauncher.presentation.theme.LocalLauncherStyle

/*
 * THEME_STUDIO (1.18): shared building blocks. Each one reads the design tokens, so the card style,
 * corners, spacing and type chosen in the theme editor reach every screen that uses them.
 */

/** For cards that lay out their own padding. */
val NoPadding = PaddingValues(0.dp)

/** How much a card stands out from the ones around it. */
enum class CardEmphasis { QUIET, NORMAL, RAISED }

/** The fill, edge and shadow of a card in the current look. */
@Immutable
data class CardLook(val color: Color, val border: BorderStroke?, val shadow: Dp, val tonal: Dp)

/** The card treatment for [style] (Filled, Outlined, Raised or Glass). */
@Composable
fun cardLook(style: CardStyle = LauncherTheme.tokens.cards, emphasis: CardEmphasis = CardEmphasis.NORMAL): CardLook {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalLauncherStyle.current.dark
    val hairline = LauncherTheme.tokens.hairline
    return when (style) {
        CardStyle.FILLED -> CardLook(
            color = when (emphasis) {
                CardEmphasis.QUIET -> scheme.surfaceContainerLow
                CardEmphasis.NORMAL -> scheme.surfaceContainer
                CardEmphasis.RAISED -> scheme.surfaceContainerHigh
            },
            border = null, shadow = Elevation.none, tonal = Elevation.none,
        )
        CardStyle.OUTLINED -> CardLook(
            color = if (emphasis == CardEmphasis.RAISED) scheme.surfaceContainerLow else scheme.surface,
            border = BorderStroke(hairline, if (emphasis == CardEmphasis.QUIET) scheme.outlineVariant else scheme.outline.copy(alpha = 0.55f)),
            shadow = Elevation.none, tonal = Elevation.none,
        )
        CardStyle.ELEVATED -> CardLook(
            color = scheme.surfaceContainerLow,
            border = null,
            shadow = when (emphasis) { CardEmphasis.QUIET -> Elevation.low; CardEmphasis.NORMAL -> Elevation.mid; CardEmphasis.RAISED -> Elevation.high },
            tonal = Elevation.low,
        )
        CardStyle.GLASS -> {
            val veil = if (dark) Color.White.copy(alpha = if (emphasis == CardEmphasis.RAISED) 0.11f else 0.07f) else Color.White.copy(alpha = if (emphasis == CardEmphasis.RAISED) 0.62f else 0.48f)
            val edge = Brush.verticalGradient(
                if (dark) listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.06f)) else listOf(Color.White.copy(alpha = 0.9f), Color.White.copy(alpha = 0.35f)),
            )
            CardLook(color = veil, border = BorderStroke(hairline, edge), shadow = Elevation.none, tonal = Elevation.none)
        }
    }
}

/** The card shape: the large radius token (scaled by the corner style). */
@Composable
fun cardShape(): Shape = RoundedCornerShape(LauncherTheme.tokens.radii.l)

/**
 * A card in the current look. Use it instead of a hand-styled Surface so the theme editor's card
 * style, corners and spacing apply. [contentPadding] defaults to the medium spacing token.
 */
@Composable
fun LauncherCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    emphasis: CardEmphasis = CardEmphasis.NORMAL,
    shape: Shape = cardShape(),
    contentPadding: PaddingValues? = null,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(LauncherTheme.tokens.spacing.xs),
    content: @Composable ColumnScope.() -> Unit,
) {
    val look = cardLook(emphasis = emphasis)
    val padding = contentPadding ?: PaddingValues(LauncherTheme.tokens.spacing.m + LauncherTheme.tokens.spacing.xxs)
    val inner: @Composable () -> Unit = {
        Column(Modifier.padding(padding), verticalArrangement = verticalArrangement, content = content)
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = shape,
            color = look.color,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = look.border,
            shadowElevation = look.shadow,
            tonalElevation = look.tonal,
            modifier = modifier,
            content = inner,
        )
    } else {
        Surface(
            shape = shape,
            color = look.color,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = look.border,
            shadowElevation = look.shadow,
            tonalElevation = look.tonal,
            modifier = modifier,
            content = inner,
        )
    }
}

/**
 * A section title in the current type style: small caps-like monospace for the technical styles,
 * a serif title for Editorial, an accent-coloured label otherwise. [trailing] holds an action.
 */
@Composable
fun SectionHeading(text: String, modifier: Modifier = Modifier, trailing: (@Composable RowScope.() -> Unit)? = null) {
    val tokens = LauncherTheme.tokens
    val (style, color, label) = when (tokens.type) {
        TypeStyle.TECHNICAL, TypeStyle.MONO -> Triple(MaterialTheme.typography.labelMedium, MaterialTheme.colorScheme.primary, text.uppercase())
        TypeStyle.EDITORIAL -> Triple(MaterialTheme.typography.titleLarge, MaterialTheme.colorScheme.onSurface, text)
        else -> Triple(MaterialTheme.typography.titleSmall, MaterialTheme.colorScheme.primary, text)
    }
    Row(
        modifier.fillMaxWidth().padding(top = tokens.spacing.m, bottom = tokens.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = style,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        trailing?.invoke(this)
    }
}

/** A hairline separator in the outline colour (the technical looks use these instead of cards). */
@Composable
fun Hairline(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier, thickness = LauncherTheme.tokens.hairline, color = MaterialTheme.colorScheme.outlineVariant)
}

/** Vertical space of a token size. */
@Composable
fun TokenGap(size: Dp = LauncherTheme.tokens.spacing.m) {
    androidx.compose.foundation.layout.Spacer(Modifier.height(size))
}

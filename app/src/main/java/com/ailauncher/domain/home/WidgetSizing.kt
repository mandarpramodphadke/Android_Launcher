package com.ailauncher.domain.home

import com.ailauncher.domain.model.HomeItem
import com.ailauncher.domain.model.HomeItemContent
import com.ailauncher.domain.model.WidgetDensity

/**
 * WIDGET_KIT (1.20): which density a launcher widget draws at, from its chosen density and the
 * space it has (in dp). Pure, so the rules are unit-tested.
 *
 * - The largest density that fits: Minimal below [MINIMAL_BELOW_HEIGHT] high or
 *   [MINIMAL_BELOW_WIDTH] wide, Compact for one home row, Standard for two, Expanded above.
 * - Auto takes that, but Expanded only when the widget is also wide ([EXPANDED_MIN_WIDTH]).
 * - A chosen density steps down to what fits, never up: Expanded in one row draws as Compact.
 */
object WidgetSizing {
    const val MINIMAL_BELOW_HEIGHT = 56
    const val MINIMAL_BELOW_WIDTH = 110
    const val COMPACT_BELOW_HEIGHT = 140
    const val STANDARD_BELOW_HEIGHT = 250
    const val EXPANDED_MIN_WIDTH = 260

    /** The most a widget of [widthDp] × [heightDp] can show. */
    fun fit(widthDp: Int, heightDp: Int): WidgetDensity = when {
        heightDp < MINIMAL_BELOW_HEIGHT || widthDp < MINIMAL_BELOW_WIDTH -> WidgetDensity.MINIMAL
        heightDp < COMPACT_BELOW_HEIGHT -> WidgetDensity.COMPACT
        heightDp < STANDARD_BELOW_HEIGHT -> WidgetDensity.STANDARD
        else -> WidgetDensity.EXPANDED
    }

    /** What [chosen] draws as at [widthDp] × [heightDp]; never [WidgetDensity.AUTO]. */
    fun resolve(chosen: WidgetDensity, widthDp: Int, heightDp: Int): WidgetDensity {
        val fits = fit(widthDp, heightDp)
        return when {
            chosen == WidgetDensity.AUTO ->
                if (fits == WidgetDensity.EXPANDED && widthDp < EXPANDED_MIN_WIDTH) WidgetDensity.STANDARD else fits
            chosen.rank > fits.rank -> fits
            else -> chosen
        }
    }

    /**
     * The sizes (columns × rows) the widget editor previews a widget at: its smallest, its usual
     * and a large one, without repeats and never wider than the grid's [columns].
     */
    fun previewSpans(minSpanX: Int, minSpanY: Int, defaultSpanX: Int, defaultSpanY: Int, columns: Int = 4): List<Pair<Int, Int>> {
        val wide = columns.coerceAtLeast(1)
        val small = minSpanX.coerceIn(1, wide) to minSpanY.coerceAtLeast(1)
        val usual = defaultSpanX.coerceIn(1, wide) to defaultSpanY.coerceAtLeast(1)
        val large = wide to maxOf(usual.second + 1, LARGE_PREVIEW_ROWS)
        return listOf(small, usual, large).distinct()
    }

    private const val LARGE_PREVIEW_ROWS = 3
}

/** WIDGET_KIT: which launcher widgets a style is applied to. */
enum class WidgetApplyScope { THIS, GROUP, ALL }

/** WIDGET_KIT: picking the widgets a style goes to. */
object WidgetStyling {
    /**
     * The launcher widgets among [items] that [target]'s new style goes to: just it, every widget
     * of its group (e.g. all System widgets), or every launcher widget. Android's own widgets are
     * never included (they draw themselves).
     */
    fun targets(items: List<HomeItem>, target: HomeItem, scope: WidgetApplyScope): List<HomeItem> {
        val kind = (target.content as? HomeItemContent.LauncherWidget)?.config?.kind ?: return emptyList()
        return when (scope) {
            WidgetApplyScope.THIS -> listOf(target)
            WidgetApplyScope.GROUP -> items.filter { (it.content as? HomeItemContent.LauncherWidget)?.config?.kind?.group == kind.group }
            WidgetApplyScope.ALL -> items.filter { it.content is HomeItemContent.LauncherWidget }
        }
    }
}

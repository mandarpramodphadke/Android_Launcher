package com.ailauncher.domain.model

/** A named accent colour (0xRRGGBB) for the theme editor's swatches and "change accent to …". */
data class NamedAccent(val id: String, val name: String, val rgb: Int, val aliases: List<String> = emptyList())

/**
 * AI_ACTIONS (1.24): the accents offered by name. The first ten are the brief's palette; the others
 * are everyday colour words that map to the nearest of them, or to a plain colour of their own.
 */
object AccentPalette {
    val NAMED: List<NamedAccent> = listOf(
        NamedAccent("electric_blue", "Electric Blue", 0x2F6BFF, listOf("blue", "electric blue", "royal blue")),
        NamedAccent("neon_cyan", "Neon Cyan", 0x00D8F0, listOf("cyan", "neon cyan", "aqua", "turquoise")),
        NamedAccent("violet", "Violet", 0x7C4DFF, listOf("violet", "purple", "lavender", "indigo")),
        NamedAccent("magenta", "Magenta", 0xE0349A, listOf("magenta", "fuchsia", "hot pink")),
        NamedAccent("coral", "Coral", 0xFF6F61, listOf("coral", "salmon", "peach")),
        NamedAccent("sunset_orange", "Sunset Orange", 0xFF6D2E, listOf("orange", "sunset orange", "sunset", "tangerine")),
        NamedAccent("amber", "Amber", 0xFFB300, listOf("amber", "yellow", "gold", "golden")),
        NamedAccent("lime", "Lime", 0x9BD32A, listOf("lime", "lime green", "chartreuse")),
        NamedAccent("emerald", "Emerald", 0x10B981, listOf("emerald", "green", "mint", "jade")),
        NamedAccent("rose", "Rose", 0xF43F5E, listOf("rose", "pink", "raspberry")),
        NamedAccent("crimson", "Crimson", 0xE53935, listOf("red", "crimson", "scarlet", "cherry")),
        NamedAccent("teal", "Teal", 0x0F9D8F, listOf("teal", "sea green")),
        NamedAccent("graphite", "Graphite", 0x5F6B7A, listOf("grey", "gray", "graphite", "slate", "silver")),
    )

    /** The brief's ten accents, in the order the editor shows them. */
    val SWATCHES: List<NamedAccent> get() = NAMED.take(10)

    private val words = Regex("[^a-z ]")

    /**
     * The accent [text] names: a name or alias ("blue", "Electric Blue", "sunset orange") or a hex
     * code ("#2F6BFF"). Null when it names none.
     */
    fun find(text: String): NamedAccent? {
        val clean = text.trim().lowercase().removeSuffix(" colour").removeSuffix(" color").trim()
        ThemeStudio.parseHex(clean)?.let { rgb -> return NAMED.firstOrNull { it.rgb == rgb } ?: NamedAccent("custom", ThemeStudio.hex(rgb), rgb) }
        val name = clean.replace(words, " ").replace(Regex("\\s+"), " ").trim()
        if (name.isEmpty()) return null
        return NAMED.firstOrNull { it.name.lowercase() == name || name in it.aliases }
    }

    /** The name to show for [rgb] (the accent's own name, else its hex code). */
    fun nameOf(rgb: Int?): String = when (rgb) {
        null -> "the theme's own"
        else -> NAMED.firstOrNull { it.rgb == rgb }?.name ?: ThemeStudio.hex(rgb)
    }
}

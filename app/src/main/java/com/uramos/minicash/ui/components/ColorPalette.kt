package com.uramos.minicash.ui.components

import com.uramos.minicash.ui.utils.AccessibleColor

/**
 * Tonos que se ofrecen para categorías, cuentas, créditos e instituciones. Ambas listas van en el mismo orden
 * de tono, de modo que cada posición de [pastel] es la versión clara de la de [strong]. Los colores guardados
 * son texto hexadecimal: se pueden agregar tonos, pero quitar uno deja sin marcar a quien ya lo usa.
 */
object ColorPalette {
    val strong = listOf(
        "#880E4F", "#D32F2F", "#C2185B", "#E91E63", "#FF7043", "#BF360C",
        "#F57C00", "#F9A825", "#AFB42B", "#689F38", "#2E7D32", "#1B5E20",
        "#00BFA5", "#00ACC1", "#00838F", "#039BE5", "#1A73E8", "#3949AB",
        "#5E35B1", "#7B1FA2", "#795548", "#4E342E", "#607D8B", "#424242"
    )

    val pastel = listOf(
        "#E8B4C8", "#FFCDD2", "#F8BBD0", "#FFD6E7", "#FFCCBC", "#F5C6AA",
        "#FFE0B2", "#FFECB3", "#F0F4C3", "#DCEDC8", "#C8E6C9", "#B9DEC0",
        "#A7FFEB", "#C4F0F5", "#B2EBF2", "#B3E5FC", "#D2E3FC", "#C5CAE9",
        "#D1C4E9", "#E1BEE7", "#D7CCC8", "#E6D5C3", "#CFD8DC", "#E0E0E0"
    )

    /** Con qué pestaña abrir el selector. Un color que no está en las listas se decide por su luminosidad. */
    fun isPastel(hex: String): Boolean {
        if (pastel.any { it.equals(hex, ignoreCase = true) }) return true
        if (strong.any { it.equals(hex, ignoreCase = true) }) return false
        val rgb = hex.removePrefix("#").toLongOrNull(16) ?: return false
        return AccessibleColor.luminance(rgb.toInt()) > 0.5
    }
}

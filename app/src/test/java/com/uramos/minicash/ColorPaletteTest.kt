package com.uramos.minicash

import com.uramos.minicash.ui.components.ColorPalette
import com.uramos.minicash.ui.utils.AccessibleColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorPaletteTest {
    private val previous = listOf(
        "#1A73E8", "#00838F", "#2E7D32", "#689F38", "#F57C00", "#D32F2F", "#C2185B", "#7B1FA2",
        "#795548", "#607D8B", "#00BFA5", "#FF7043",
        "#D2E3FC", "#B2EBF2", "#C8E6C9", "#DCEDC8", "#FFECB3", "#FFCDD2", "#F8BBD0", "#E1BEE7",
        "#D7CCC8", "#CFD8DC", "#A7FFEB", "#FFCCBC"
    )
    private val all = ColorPalette.strong + ColorPalette.pastel

    @Test
    fun twentyFourOfEachWithoutRepeats() {
        assertEquals(24, ColorPalette.strong.size)
        assertEquals(24, ColorPalette.pastel.size)
        assertEquals(48, all.map { it.uppercase() }.toSet().size)
    }

    @Test
    fun colorsAlreadySavedAreStillOffered() {
        assertTrue(all.containsAll(previous))
    }

    @Test
    fun opensOnTheTabOfTheSelectedColor() {
        ColorPalette.strong.forEach { assertFalse(it, ColorPalette.isPastel(it)) }
        ColorPalette.pastel.forEach { assertTrue(it, ColorPalette.isPastel(it.lowercase())) }
        assertTrue(ColorPalette.isPastel("#FAFAD2"))
        assertFalse(ColorPalette.isPastel("#101010"))
        assertFalse(ColorPalette.isPastel("azul"))
    }

    @Test
    fun everyToneGivesAReadableIcon() {
        listOf(0xFFFFFFFF.toInt(), 0xFF1E1E1E.toInt()).forEach { surface ->
            all.forEach { hex ->
                val base = hex.removePrefix("#").toLong(16).toInt() or (0xFF shl 24)
                val tint = AccessibleColor.iconTint(base, surface, 0.2f)
                val container = AccessibleColor.blend(surface, base, 0.2f)
                assertTrue(hex, AccessibleColor.contrast(tint, container) >= AccessibleColor.MIN_ICON_CONTRAST)
            }
        }
    }
}

package com.uramos.minicash

import com.uramos.minicash.data.preferences.AppIcon
import com.uramos.minicash.data.preferences.effectiveIcon
import com.uramos.minicash.data.preferences.seasonalIconFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.time.LocalDate

class AppIconTest {
    private fun day(month: Int, day: Int, year: Int = 2026) = LocalDate.of(year, month, day)

    @Test
    fun seasonsByDate() {
        assertEquals(AppIcon.VALENTINE, seasonalIconFor(day(2, 1)))
        assertEquals(AppIcon.VALENTINE, seasonalIconFor(day(2, 14)))
        assertNull(seasonalIconFor(day(2, 15)))
        assertEquals(AppIcon.INDEPENDENCE, seasonalIconFor(day(9, 30)))
        assertNull(seasonalIconFor(day(10, 24)))
        assertEquals(AppIcon.DEAD_DAY, seasonalIconFor(day(10, 25)))
        assertEquals(AppIcon.DEAD_DAY, seasonalIconFor(day(11, 2)))
        assertNull(seasonalIconFor(day(11, 3)))
        assertEquals(AppIcon.CHRISTMAS, seasonalIconFor(day(12, 31)))
        assertEquals(AppIcon.CHRISTMAS, seasonalIconFor(day(1, 6, 2027)))
        assertNull(seasonalIconFor(day(1, 7, 2027)))
    }

    @Test
    fun seasonOnlyWhenEnabledAndThenBackToTheChosenOne() {
        assertEquals(AppIcon.PINK, effectiveIcon(AppIcon.PINK, false, day(12, 24)))
        assertEquals(AppIcon.CHRISTMAS, effectiveIcon(AppIcon.PINK, true, day(12, 24)))
        assertEquals(AppIcon.PINK, effectiveIcon(AppIcon.PINK, true, day(1, 7)))
    }

    @Test
    fun manifestHasOneAliasPerIconAndOnlyBlueEnabled() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val aliases = Regex("<activity-alias[\\s\\S]*?</activity-alias>").findAll(manifest).map { it.value }.toList()
        assertEquals(AppIcon.entries.size, aliases.size)
        AppIcon.entries.forEach { icon ->
            val alias = aliases.single { "android:name=\".${icon.alias}\"" in it }
            assertEquals(icon.alias, icon == AppIcon.BLUE, "android:enabled=\"true\"" in alias)
        }
    }
}

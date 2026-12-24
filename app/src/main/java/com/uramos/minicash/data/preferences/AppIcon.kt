package com.uramos.minicash.data.preferences

import java.time.LocalDate
import java.time.Month

/**
 * Íconos que puede tener la app. Cada uno es un `activity-alias` del manifiesto llamado [alias].
 * Los nombres no se pueden borrar ni cambiar: quien tuviera ese ícono se quedaría sin cómo abrir la app.
 */
enum class AppIcon(val alias: String, val seasonal: Boolean = false) {
    BLUE("MainActivity"),
    GREEN("IconGreen"),
    PURPLE("IconPurple"),
    PINK("IconPink"),
    ORANGE("IconOrange"),
    DARK("IconDark"),
    CHRISTMAS("IconChristmas", seasonal = true),
    DEAD_DAY("IconDeadDay", seasonal = true),
    INDEPENDENCE("IconIndependence", seasonal = true),
    VALENTINE("IconValentine", seasonal = true)
}

/** Ícono de la temporada en [date], o nulo fuera de temporada. */
fun seasonalIconFor(date: LocalDate): AppIcon? {
    val day = date.dayOfMonth
    return when (date.month) {
        Month.FEBRUARY -> AppIcon.VALENTINE.takeIf { day <= 14 }
        Month.SEPTEMBER -> AppIcon.INDEPENDENCE
        Month.OCTOBER -> AppIcon.DEAD_DAY.takeIf { day >= 25 }
        Month.NOVEMBER -> AppIcon.DEAD_DAY.takeIf { day <= 2 }
        Month.DECEMBER -> AppIcon.CHRISTMAS
        Month.JANUARY -> AppIcon.CHRISTMAS.takeIf { day <= 6 }
        else -> null
    }
}

/** El que debe verse hoy: el de temporada si está activada y toca, si no el elegido. */
fun effectiveIcon(chosen: AppIcon, seasonalEnabled: Boolean, date: LocalDate): AppIcon =
    (if (seasonalEnabled) seasonalIconFor(date) else null) ?: chosen

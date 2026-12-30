package com.uramos.minicash.ui.utils

import com.uramos.minicash.i18n.appLocale
import java.time.Instant
import java.time.ZoneId

/**
 * Normaliza un timestamp en milisegundos recibido desde DatePickerState (medianoche UTC)
 * a la medianoche de la fecha correspondiente en la zona horaria local del dispositivo.
 */
fun normalizeUtcToLocalMillis(utcMillis: Long): Long {
    val localDate = Instant.ofEpochMilli(utcMillis)
        .atZone(ZoneId.of("UTC"))
        .toLocalDate()
    return localDate.atStartOfDay(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()
}

/** Inverso de [normalizeUtcToLocalMillis]: la fecha local pasa a medianoche UTC para DatePickerState. */
fun normalizeLocalToUtcMillis(localMillis: Long): Long {
    val localDate = Instant.ofEpochMilli(localMillis)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
    return localDate.atStartOfDay(ZoneId.of("UTC"))
        .toInstant()
        .toEpochMilli()
}

/** Clave "aaaa-mm" del mes (zona local) al que pertenece el timestamp; sirve para agrupar y filtrar. */
fun monthKey(millis: Long): String {
    val date = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    return "%04d-%02d".format(date.year, date.monthValue)
}

/** Etiqueta legible ("Mar 2026") de una clave producida por [monthKey]. */
fun monthKeyLabel(key: String): String {
    val (year, month) = key.split('-').map { it.toInt() }
    val name = java.time.Month.of(month)
        .getDisplayName(java.time.format.TextStyle.SHORT, appLocale())
        .replace(".", "")
    return "${name.replaceFirstChar { it.uppercase() }} $year"
}

/** Une el día (zona local) de [dayMillis] con la hora del día (zona local) de [timeMillis]. */
fun combineDayAndTime(dayMillis: Long, timeMillis: Long): Long {
    val zone = ZoneId.systemDefault()
    val day = Instant.ofEpochMilli(dayMillis).atZone(zone).toLocalDate()
    val time = Instant.ofEpochMilli(timeMillis).atZone(zone).toLocalTime()
    return day.atTime(time).atZone(zone).toInstant().toEpochMilli()
}

/**
 * Fecha elegida en el calendario ([pickedUtcMillis], medianoche UTC del día tocado) conservando la hora que ya tenía el
 * movimiento ([currentMillis]); así elegir otro día no manda el movimiento a la medianoche.
 */
fun withPickedDate(pickedUtcMillis: Long, currentMillis: Long): Long =
    combineDayAndTime(normalizeUtcToLocalMillis(pickedUtcMillis), currentMillis)

/** Cambia la hora y los minutos de [millis] (zona local) y deja igual el día; segundos y milisegundos quedan en cero. */
fun withTime(millis: Long, hour: Int, minute: Int): Long =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
        .withHour(hour).withMinute(minute).withSecond(0).withNano(0)
        .toInstant().toEpochMilli()

/** Hora (0 a 23) y minuto de [millis] en la zona local. */
fun hourAndMinute(millis: Long): Pair<Int, Int> {
    val time = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalTime()
    return time.hour to time.minute
}

/** Si [millis] trae hora; los movimientos viejos guardados a medianoche exacta se consideran sin hora. */
fun hasTimeOfDay(millis: Long): Boolean =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalTime() != java.time.LocalTime.MIDNIGHT

/** Primer instante (zona local) del día al que pertenece [millis]. */
fun startOfDayMillis(millis: Long): Long =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
        .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

/** Último instante (zona local) del día al que pertenece [millis]. */
fun endOfDayMillis(millis: Long): Long =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
        .plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1

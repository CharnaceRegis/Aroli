package com.aroli.storybox.data

import java.time.LocalTime

/** Plage interdite, qui peut passer minuit (21:00 à 07:00). Une heure mal saisie ne bloque pas. */
fun isInWindow(now: LocalTime, start: String, end: String): Boolean {
    val from = runCatching { LocalTime.parse(start) }.getOrNull() ?: return false
    val to = runCatching { LocalTime.parse(end) }.getOrNull() ?: return false
    return if (from.isBefore(to)) now.isAfter(from) && now.isBefore(to) else now.isAfter(from) || now.isBefore(to)
}

/**
 * Minutes restantes avant le blocage, arrondies au-dessus : le plus court entre le temps du jour
 * et le début de la plage horaire. Null quand rien ne limite.
 */
fun remainingMinutes(limitMinutes: Int, listenedMs: Long, now: LocalTime, nightEnabled: Boolean, nightStart: String): Long? {
    val quota = if (limitMinutes > 0) (limitMinutes * 60_000L - listenedMs).coerceAtLeast(0) else null
    val start = if (nightEnabled) runCatching { LocalTime.parse(nightStart) }.getOrNull() else null
    val night = start?.let { (it.toSecondOfDay() - now.toSecondOfDay()).mod(86_400) * 1_000L }
    val ms = listOfNotNull(quota, night).minOrNull() ?: return null
    return (ms + 59_999) / 60_000
}

/** Palier d'annonce atteint (30, 15, 5, 1), ou null au-delà de 30 min. */
fun warningStep(remainingMinutes: Long): Int? = listOf(1, 5, 15, 30).firstOrNull { remainingMinutes <= it }

/** Position à retenir : le tout début et la toute fin repartent de zéro. Durée négative = inconnue. */
fun positionToKeep(positionMs: Long, durationMs: Long): Long = when {
    positionMs < 10_000 -> 0L
    durationMs > 0 && positionMs > durationMs - 15_000 -> 0L
    else -> positionMs
}

/** Temps écouté aujourd'hui : un compteur daté d'un autre jour vaut zéro. */
fun listenedToday(storedDate: String?, storedMs: Long, today: String): Long =
    if (storedDate == today) storedMs else 0L

/** Une limite à 0 signifie illimité. */
fun isQuotaReached(limitMinutes: Int, listenedMs: Long): Boolean =
    limitMinutes > 0 && listenedMs >= limitMinutes * 60_000L

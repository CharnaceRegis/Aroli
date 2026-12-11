package com.aroli.storybox.data

import java.time.LocalDateTime
import java.time.LocalTime

private const val DAY_END = 24 * 60

/** Plage autorisée, en minutes du jour : début inclus, fin exclue, 1440 = minuit. */
data class Slot(val start: Int, val end: Int)

/** Une journée valide : deux plages au plus, la seconde strictement après la première. */
fun isValidDay(slots: List<Slot>): Boolean =
    slots.size <= 2 &&
        slots.all { it.start >= 0 && it.end <= DAY_END && it.start < it.end } &&
        slots.zipWithNext().all { (first, second) -> second.start > first.end }

/** Plages de la semaine, lundi en premier. Désactivées : aucune restriction. */
data class ListeningHours(val enabled: Boolean, val days: List<List<Slot>>) {

    private fun currentSlot(day: Int, minute: Int): Slot? = days[day].firstOrNull { minute >= it.start && minute < it.end }

    fun isBlocked(now: LocalDateTime): Boolean =
        enabled && currentSlot(now.dayOfWeek.value - 1, now.hour * 60 + now.minute) == null

    /** Millisecondes avant la fin de la plage en cours. Null hors plage ou sans restriction. */
    fun msUntilEnd(now: LocalDateTime): Long? {
        if (!enabled) return null
        val day = now.dayOfWeek.value - 1
        val slot = currentSlot(day, now.hour * 60 + now.minute) ?: return null
        // Une plage jusqu'à minuit suivie d'une plage dès 00:00 ne s'arrête pas à minuit.
        val tomorrow = if (slot.end == DAY_END) days[(day + 1) % 7].firstOrNull { it.start == 0 }?.end ?: 0 else 0
        return ((slot.end + tomorrow) * 60L - now.toLocalTime().toSecondOfDay()) * 1_000L
    }

    fun withDay(day: Int, slots: List<Slot>) = copy(days = days.mapIndexed { i, old -> if (i == day) slots else old })

    fun copiedToAllDays(slots: List<Slot>) = copy(days = List(7) { slots })

    /** "1|420-480,1020-1200;…" : activé, puis les sept jours. */
    fun encode(): String =
        (if (enabled) "1|" else "0|") + days.joinToString(";") { day -> day.joinToString(",") { "${it.start}-${it.end}" } }
}

/** Null si le texte est illisible ou invalide. */
fun decodeListeningHours(raw: String): ListeningHours? {
    val enabled = when (raw.substringBefore('|')) {
        "1" -> true
        "0" -> false
        else -> return null
    }
    val days = raw.substringAfter('|', "").split(';').map { day ->
        if (day.isEmpty()) {
            emptyList()
        } else {
            day.split(',').map { slot ->
                val bounds = slot.split('-').map { it.toIntOrNull() ?: return null }
                if (bounds.size != 2) return null
                Slot(bounds[0], bounds[1])
            }
        }
    }
    return if (days.size == 7 && days.all(::isValidDay)) ListeningHours(enabled, days) else null
}

/** Reprise de l'ancien mode nuit : on autorise le complément de la plage qui était interdite. */
fun fromNightMode(enabled: Boolean, start: String, end: String): ListeningHours {
    val from = runCatching { LocalTime.parse(start) }.getOrNull()?.let { it.hour * 60 + it.minute }
    val to = runCatching { LocalTime.parse(end) }.getOrNull()?.let { it.hour * 60 + it.minute }
    // Sans mode nuit : désactivé, avec des valeurs prêtes pour la première activation.
    if (!enabled || from == null || to == null) {
        return ListeningHours(false, List(7) { listOf(Slot(7 * 60, 20 * 60)) })
    }
    val allowed = when {
        from > to -> listOf(Slot(to, from))
        from < to -> listOf(Slot(0, from), Slot(to, DAY_END)).filter { it.start < it.end }
        else -> emptyList() // début = fin : l'ancien mode bloquait toute la journée
    }
    return ListeningHours(true, List(7) { allowed })
}

/** Le réglage enregistré, ou à défaut l'ancien mode nuit : un texte abîmé n'ouvre pas la semaine. */
fun resolveListeningHours(raw: String?, nightEnabled: Boolean, nightStart: String, nightEnd: String): ListeningHours =
    raw?.let(::decodeListeningHours) ?: fromNightMode(nightEnabled, nightStart, nightEnd)

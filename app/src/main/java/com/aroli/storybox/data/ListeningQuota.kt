package com.aroli.storybox.data

/**
 * Minutes restantes avant le blocage, arrondies au-dessus : le plus court entre le temps du jour
 * et la fin de la plage horaire. Null quand rien ne limite.
 */
fun remainingMinutes(limitMinutes: Int, listenedMs: Long, msUntilSlotEnd: Long?): Long? {
    val quota = if (limitMinutes > 0) (limitMinutes * 60_000L - listenedMs).coerceAtLeast(0) else null
    val ms = listOfNotNull(quota, msUntilSlotEnd).minOrNull() ?: return null
    return (ms + 59_999) / 60_000
}

/** Palier d'annonce atteint (30, 15, 5, 1), ou null au-delà de 30 min. */
fun warningStep(remainingMinutes: Long): Int? = listOf(1, 5, 15, 30).firstOrNull { remainingMinutes <= it }

/** Dans les 15 dernières secondes, la piste est finie. Durée négative = inconnue. */
fun nearEnd(positionMs: Long, durationMs: Long): Boolean = durationMs > 0 && positionMs > durationMs - 15_000

/** Position à retenir : toute piste commencée la garde, une piste finie repart de zéro. */
fun positionToKeep(positionMs: Long, durationMs: Long): Long =
    if (nearEnd(positionMs, durationMs)) 0L else positionMs

/** Temps écouté aujourd'hui : un compteur daté d'un autre jour vaut zéro. */
fun listenedToday(storedDate: String?, storedMs: Long, today: String): Long =
    if (storedDate == today) storedMs else 0L

/** Limite du jour : la limite réglée plus le bonus donné aujourd'hui. Sans limite, le bonus ne compte pas. */
fun limitToday(limitMinutes: Int, bonusDate: String?, bonusMinutes: Int, today: String): Int =
    if (limitMinutes > 0 && bonusDate == today) limitMinutes + bonusMinutes else limitMinutes

/** Une limite à 0 signifie illimité. */
fun isQuotaReached(limitMinutes: Int, listenedMs: Long): Boolean =
    limitMinutes > 0 && listenedMs >= limitMinutes * 60_000L

/** Temps écouté d'un livre, en secondes : un chapitre lu compte en entier, un autre jusqu'à sa position. */
fun listenedSeconds(durations: Map<String, Long>, positionsMs: Map<String, Long>, readIds: Set<String>): Long =
    durations.entries.sumOf { (id, duration) ->
        if (id in readIds) duration else ((positionsMs[id] ?: 0L) / 1000).coerceIn(0, duration)
    }

package com.aroli.storybox.data

private const val FREE_FAILURES = 3
private const val FIRST_LOCKOUT_MS = 30_000L
private const val MAX_LOCKOUT_MS = 300_000L

/** Le code réglé ou le code de secours ouvre le menu parent ; une saisie vide jamais. */
fun codeAccepted(input: String, expected: String): Boolean =
    input.isNotEmpty() && (input == expected || input == BACKUP_PARENT_CODE)

/** Attente après [failures] échecs : rien jusqu'à 3, puis 30 s doublées à chaque échec, plafond 5 min. */
fun lockoutMillis(failures: Int): Long {
    if (failures <= FREE_FAILURES) return 0L
    // Décalage borné : au-delà de 4, le plafond est déjà atteint, et un grand décalage déborderait.
    val doublings = (failures - FREE_FAILURES - 1).coerceAtMost(4)
    return (FIRST_LOCKOUT_MS shl doublings).coerceAtMost(MAX_LOCKOUT_MS)
}

enum class CodeResult { Accepted, Rejected, Locked }

/**
 * Essais du code parent. [lockedUntil] se compte sur l'horloge `SystemClock.elapsedRealtime()`,
 * que l'appelant passe en `now` : l'enfant ne peut pas la régler, contrairement à l'heure.
 */
data class CodeAttempts(val failures: Int = 0, val lockedUntil: Long = 0L) {

    // Une vraie attente finit au plus 5 min après `now`. Au-delà, l'horloge est repartie
    // de zéro (état restauré après un redémarrage) : l'état est périmé, rien n'est bloqué.
    fun remainingMs(now: Long): Long {
        val left = lockedUntil - now
        return if (left > MAX_LOCKOUT_MS) 0L else left.coerceAtLeast(0L)
    }

    // Un échec ne raccourcit jamais l'attente en cours.
    fun afterFailure(now: Long): CodeAttempts {
        val next = failures + 1
        return CodeAttempts(next, maxOf(lockedUntil, now + lockoutMillis(next)))
    }

    /** Seule porte du menu parent : pendant l'attente, tout code est refusé, même juste. */
    fun check(input: String, expected: String, now: Long): CodeResult = when {
        remainingMs(now) > 0 -> CodeResult.Locked
        codeAccepted(input, expected) -> CodeResult.Accepted
        else -> CodeResult.Rejected
    }
}

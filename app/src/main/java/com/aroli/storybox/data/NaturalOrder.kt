package com.aroli.storybox.data

private val CHUNK = Regex("[0-9]+|[^0-9]+")

/** Ordre des chapitres : les nombres se comparent comme des nombres (2 avant 10). */
val naturalOrder = Comparator<String> { a, b ->
    val left = CHUNK.findAll(a.lowercase()).map { it.value }.toList()
    val right = CHUNK.findAll(b.lowercase()).map { it.value }.toList()
    left.zip(right).asSequence().map { (x, y) ->
        if (x[0].isDigit() && y[0].isDigit()) x.toBigInteger().compareTo(y.toBigInteger()) else x.compareTo(y)
    }.firstOrNull { it != 0 } ?: (left.size - right.size)
}

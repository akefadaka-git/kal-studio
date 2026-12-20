package com.qalstudio.app.data.local

enum class BibleSearchMode { ALL_WORDS, ANY_WORD, EXACT_PHRASE, PREFIX }

object BibleSearchQuery {
    fun toFtsExpression(raw: String, mode: BibleSearchMode): String? {
        val terms = Regex("[\\p{L}\\p{N}]+")
            .findAll(raw.lowercase())
            .map { it.value }
            .filter { it.isNotBlank() }
            .toList()
        if (terms.isEmpty()) return null
        return when (mode) {
            BibleSearchMode.ALL_WORDS -> terms.distinct().joinToString(" AND ")
            BibleSearchMode.ANY_WORD -> terms.distinct().joinToString(" OR ")
            BibleSearchMode.EXACT_PHRASE -> "\""+terms.joinToString(" ")+"\""
            BibleSearchMode.PREFIX -> terms.distinct().let { unique ->
                unique.mapIndexed { index, term ->
                    if (index == unique.lastIndex) "$term*" else term
                }.joinToString(" AND ")
            }
        }
    }
}

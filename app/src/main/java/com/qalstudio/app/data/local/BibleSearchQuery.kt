package com.qalstudio.app.data.local

enum class BibleSearchMode { ALL_WORDS, ANY_WORD, EXACT_PHRASE, PREFIX }

object BibleSearchQuery {
    private val tokenPattern = Regex("[\\p{L}\\p{N}]+")

    fun terms(raw: String): List<String> =
        tokenPattern.findAll(raw.lowercase())
            .map { it.value }
            .filter { it.isNotBlank() }
            .toList()

    fun toFtsExpression(raw: String, mode: BibleSearchMode): String? {
        val terms = terms(raw)
        if (terms.isEmpty()) return null
        return when (mode) {
            BibleSearchMode.ALL_WORDS -> terms.distinct().joinToString(" AND ")
            BibleSearchMode.ANY_WORD -> terms.distinct().joinToString(" OR ")
            BibleSearchMode.EXACT_PHRASE -> "\"" + terms.joinToString(" ") + "\""
            BibleSearchMode.PREFIX -> terms.distinct().let { unique ->
                unique.mapIndexed { index, term ->
                    if (index == unique.lastIndex) "$term*" else term
                }.joinToString(" AND ")
            }
        }
    }

    /** Apply the same search-mode semantics when the on-device FTS index is unavailable. */
    fun fallbackMatches(text: String, raw: String, mode: BibleSearchMode): Boolean {
        val queryTerms = terms(raw)
        if (queryTerms.isEmpty()) return false
        val textTerms = terms(text)
        return when (mode) {
            BibleSearchMode.ALL_WORDS -> queryTerms.all { it in textTerms }
            BibleSearchMode.ANY_WORD -> queryTerms.any { it in textTerms }
            BibleSearchMode.EXACT_PHRASE -> {
                val phrase = queryTerms.joinToString(" ")
                textTerms.joinToString(" ").contains(phrase)
            }
            BibleSearchMode.PREFIX -> {
                val prefix = queryTerms.last()
                queryTerms.dropLast(1).all { it in textTerms } &&
                    textTerms.any { it.startsWith(prefix) }
            }
        }
    }
}

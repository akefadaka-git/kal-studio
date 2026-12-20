package com.qalstudio.app.ui.screens

data class BibleLocation(val bookIndex: Int, val chapter: Int)

object BibleNavigation {
    fun previousBook(chapterCounts: List<Int>, current: BibleLocation): BibleLocation? =
        if (current.bookIndex > 0 && current.bookIndex < chapterCounts.size)
            BibleLocation(current.bookIndex - 1, 1) else null

    fun nextBook(chapterCounts: List<Int>, current: BibleLocation): BibleLocation? =
        if (current.bookIndex in 0 until chapterCounts.lastIndex)
            BibleLocation(current.bookIndex + 1, 1) else null

    fun previousChapter(chapterCounts: List<Int>, current: BibleLocation): BibleLocation? {
        if (current.bookIndex !in chapterCounts.indices) return null
        if (current.chapter > 1) return current.copy(chapter = current.chapter - 1)
        if (current.bookIndex == 0) return null
        val previousBook = current.bookIndex - 1
        return BibleLocation(previousBook, chapterCounts[previousBook])
    }

    fun nextChapter(chapterCounts: List<Int>, current: BibleLocation): BibleLocation? {
        if (current.bookIndex !in chapterCounts.indices) return null
        if (current.chapter < chapterCounts[current.bookIndex])
            return current.copy(chapter = current.chapter + 1)
        if (current.bookIndex == chapterCounts.lastIndex) return null
        return BibleLocation(current.bookIndex + 1, 1)
    }
}

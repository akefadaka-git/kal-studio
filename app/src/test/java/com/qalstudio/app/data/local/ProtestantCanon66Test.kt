package com.qalstudio.app.data.local

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtestantCanon66Test {
    @Test
    fun exposesExactlyTheStandardProtestantBookOrder() {
        assertEquals(66, ProtestantCanon66.books.size)
        assertEquals(66, ProtestantCanon66.books.map { it.first }.distinct().size)
        assertEquals((1..66).toList(), ProtestantCanon66.books.map { it.second })
        assertEquals("GEN", ProtestantCanon66.books.first().first)
        assertEquals("MAL", ProtestantCanon66.books[38].first)
        assertEquals("MAT", ProtestantCanon66.books[39].first)
        assertEquals("REV", ProtestantCanon66.books.last().first)
    }

    @Test
    fun acceptsOnlyPackagesDeclaringTheStandard66BookCanon() {
        val validMeta = JSONObject("""{"canon":{"id":"PROTESTANT_66","totalBooks":66}}""")
        val verses = listOf(
            BibleVerseEntity(translationId = "AMH_1962_NT", bookCode = "MAT", bookName = "Matthew", bookOrder = 40, chapter = 1, verseNumber = 1, text = "Text")
        )
        ProtestantCanon66.validatePackage(validMeta, verses)
    }

    @Test
    fun rejectsNonCanonicalBooks() {
        val meta = JSONObject("""{"canon":{"id":"PROTESTANT_66","totalBooks":66}}""")
        val outsideCanon = BibleVerseEntity(translationId = "X", bookCode = "ENO", bookName = "Enoch", bookOrder = 67, chapter = 1, verseNumber = 1, text = "Text")
        assertThrows(IllegalArgumentException::class.java) {
            ProtestantCanon66.validatePackage(meta, listOf(outsideCanon))
        }
    }

    @Test
    fun rejectsWrongCanonAndWrongBookCount() {
        val verse = BibleVerseEntity(translationId = "X", bookCode = "GEN", bookName = "Genesis", bookOrder = 1, chapter = 1, verseNumber = 1, text = "Text")
        assertThrows(IllegalArgumentException::class.java) {
            ProtestantCanon66.validatePackage(JSONObject("""{"canon":{"id":"ETHIOPIAN_81","totalBooks":81}}"""), listOf(verse))
        }
        assertThrows(IllegalArgumentException::class.java) {
            ProtestantCanon66.validatePackage(JSONObject("""{"canon":{"id":"PROTESTANT_66","totalBooks":65}}"""), listOf(verse))
        }
    }
}

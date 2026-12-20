package com.qalstudio.app.data.local

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ProtestantCanon66Test {
    private fun root(testament: String = "NT"): JSONObject =
        JSONObject().put("canon", JSONObject().put("id", "PROTESTANT_66").put("totalBooks", 66))
            .put("translation", JSONObject().put("scope", "New Testament only"))
            .put("verses", JSONArray().put(JSONObject().put("testament", testament)))

    private fun verse(code: String = "MAT", name: String = "Matthew", order: Int = 40) =
        BibleVerseEntity(translationId = "AMH_1962_NT", bookCode = code, bookName = name,
            bookOrder = order, chapter = 1, verseNumber = 1, text = "Text")

    @Test
    fun trustedAmharicSourceRequiresExactArchiveDigestAndEditionMetadata() {
        val meta = JSONObject().put("id", TrustedBibleSourceRegistry.AMH_1962_NT_ID)
            .put("sourceArchive", TrustedBibleSourceRegistry.AMH_1962_NT_ARCHIVE)
            .put("sourceArchiveSha256", TrustedBibleSourceRegistry.AMH_1962_NT_SHA256)
            .put("licenseUrl", TrustedBibleSourceRegistry.AMH_1962_NT_LICENSE)
            .put("languageCode", "am").put("publisher", "United Bible Societies")
            .put("scope", "New Testament only").put("printedEdition", "1962 G.C.")
            .put("digitalRevision", "2003").put("copyrightNotice", TrustedBibleSourceRegistry.AMH_1962_NT_COPYRIGHT)
        TrustedBibleSourceRegistry.validate(meta)
        meta.put("sourceArchiveSha256", "")
        assertThrows(IllegalArgumentException::class.java) { TrustedBibleSourceRegistry.validate(meta) }
    }

    @Test
    fun trustedAmharicSourceRejectsUnregisteredArchiveUrl() {
        val meta = JSONObject().put("id", TrustedBibleSourceRegistry.AMH_1962_NT_ID)
            .put("sourceArchive", "https://attacker.example/source.zip")
            .put("sourceArchiveSha256", TrustedBibleSourceRegistry.AMH_1962_NT_SHA256)
            .put("licenseUrl", TrustedBibleSourceRegistry.AMH_1962_NT_LICENSE)
            .put("languageCode", "am").put("publisher", "United Bible Societies")
            .put("scope", "New Testament only").put("printedEdition", "1962 G.C.")
            .put("digitalRevision", "2003").put("copyrightNotice", TrustedBibleSourceRegistry.AMH_1962_NT_COPYRIGHT)
        assertThrows(IllegalArgumentException::class.java) { TrustedBibleSourceRegistry.validate(meta) }
    }

    @Test
    fun exposesExactlyTheStandardProtestantBookOrder() {
        assertEquals(66, ProtestantCanon66.books.size)
        assertEquals((1..66).toList(), ProtestantCanon66.books.map { it.order })
        assertEquals("GEN", ProtestantCanon66.books.first().code)
        assertEquals("MAL", ProtestantCanon66.books[38].code)
        assertEquals("MAT", ProtestantCanon66.books[39].code)
        assertEquals("REV", ProtestantCanon66.books.last().code)
        assertEquals(39, ProtestantCanon66.books.count { it.testament == "OT" })
        assertEquals(27, ProtestantCanon66.books.count { it.testament == "NT" })
    }

    @Test
    fun acceptsPartialNewTestamentTranslationWithCanonicalIdentity() {
        ProtestantCanon66.validatePackage(root(), listOf(verse()))
    }

    @Test
    fun rejectsUnsupportedBookCode() {
        assertThrows(IllegalArgumentException::class.java) {
            ProtestantCanon66.validatePackage(root(), listOf(verse("ENO", "Enoch", 67)))
        }
    }

    @Test
    fun rejectsMismatchedBookNameAndOrder() {
        assertThrows(IllegalArgumentException::class.java) {
            ProtestantCanon66.validatePackage(root(), listOf(verse(name = "Wrong name")))
        }
        assertThrows(IllegalArgumentException::class.java) {
            ProtestantCanon66.validatePackage(root(), listOf(verse(order = 41)))
        }
    }

    @Test
    fun rejectsTestamentMismatch() {
        assertThrows(IllegalArgumentException::class.java) {
            ProtestantCanon66.validatePackage(root("OT"), listOf(verse()))
        }
    }

    @Test
    fun rejectsOldTestamentBooksInNewTestamentOnlyTranslation() {
        val oldTestamentRoot = root("OT")
        assertThrows(IllegalArgumentException::class.java) {
            ProtestantCanon66.validatePackage(oldTestamentRoot, listOf(verse("GEN", "Genesis", 1)))
        }
    }

    @Test
    fun rejectsWrongCanonAndWrongBookCount() {
        val invalid = root().put("canon", JSONObject().put("id", "ETHIOPIAN_81").put("totalBooks", 81))
        assertThrows(IllegalArgumentException::class.java) {
            ProtestantCanon66.validatePackage(invalid, listOf(verse()))
        }
    }
}

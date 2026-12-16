package com.qalstudio.app.data.local

import org.json.JSONObject
import java.io.InputStream

object ProtestantCanon66 {
    const val ID = "PROTESTANT_66"
    const val TOTAL_BOOKS = 66
    const val OLD_TESTAMENT_BOOKS = 39
    const val NEW_TESTAMENT_BOOKS = 27
    val books: List<Pair<String, Int>> = listOf(
        "GEN EXO LEV NUM DEU JOS JDG RUT 1SA 2SA 1KI 2KI 1CH 2CH EZR NEH EST JOB PSA PRO ECC SNG ISA JER LAM EZK DAN HOS JOL AMO OBA JON MIC NAM HAB ZEP HAG ZEC MAL".split(" ").mapIndexed { i, code -> code to i + 1 } +
        "MAT MRK LUK JHN ACT ROM 1CO 2CO GAL EPH PHP COL 1TH 2TH 1TI 2TI TIT PHM HEB JAS 1PE 2PE 1JN 2JN 3JN JUD REV".split(" ").mapIndexed { i, code -> code to i + 40 }
    ).flatten()
    fun validatePackage(meta: JSONObject, verses: List<BibleVerseEntity>) {
        require(meta.optJSONObject("canon")?.optString("id") == ID) { "Package must declare the standard Protestant 66-book canon." }
        require(meta.optJSONObject("canon")?.optInt("totalBooks") == TOTAL_BOOKS) { "Canon must contain 66 books." }
        val allowed = books.map { it.first }.toSet()
        require(verses.all { it.bookCode in allowed }) { "Package contains a book outside the standard 66-book canon." }
        require(verses.map { it.bookCode }.distinct().size <= TOTAL_BOOKS) { "Invalid book count." }
    }
}

object BiblePackageImporter {
    fun install(input: InputStream, dao: BibleDao): Int {
        val root = JSONObject(input.bufferedReader(Charsets.UTF_8).use { it.readText() })
        val meta = root.getJSONObject("translation")
        val jsonVerses = root.getJSONArray("verses")
        require(jsonVerses.length() > 0) { "The Bible package contains no verses." }
        val verses = (0 until jsonVerses.length()).map { index ->
            val v = jsonVerses.getJSONObject(index)
            BibleVerseEntity(
                translationId = meta.getString("id"),
                bookCode = v.getString("bookCode"),
                bookName = v.getString("bookName"),
                bookOrder = v.getInt("bookOrder"),
                chapter = v.getInt("chapter"),
                verseNumber = v.getInt("verseNumber"),
                text = v.getString("text")
            )
        }
        ProtestantCanon66.validatePackage(root, verses)
        require(meta.optBoolean("rightsVerified", false)) { "Translation distribution rights must be verified." }
        require(meta.optString("licenseName").isNotBlank() && meta.optString("licenseUrl").isNotBlank()) {
            "Package license metadata is required."
        }
        require(verses.all { it.chapter > 0 && it.verseNumber > 0 && it.text.isNotBlank() }) {
            "Bible verse records must have a valid chapter, verse number and text."
        }
        val translation = BibleTranslationEntity(
            id = meta.getString("id"),
            displayName = meta.getString("displayName"),
            languageCode = meta.getString("languageCode"),
            publisher = meta.optString("publisher", ""),
            licenseName = meta.getString("licenseName"),
            licenseUrl = meta.getString("licenseUrl"),
            rightsVerified = true,
            importedAt = System.currentTimeMillis()
        )
        kotlinx.coroutines.runBlocking { dao.installTranslation(translation, verses) }
        return verses.size
    }
}

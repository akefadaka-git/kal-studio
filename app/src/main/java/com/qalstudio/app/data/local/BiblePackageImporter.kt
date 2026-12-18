package com.qalstudio.app.data.local

import org.json.JSONObject
import java.io.InputStream

data class CanonBook(val code: String, val name: String, val order: Int, val testament: String)

object ProtestantCanon66 {
    const val ID = "PROTESTANT_66"
    const val TOTAL_BOOKS = 66
    const val OLD_TESTAMENT_BOOKS = 39
    const val NEW_TESTAMENT_BOOKS = 27
    val books: List<CanonBook> = "Genesis|Exodus|Leviticus|Numbers|Deuteronomy|Joshua|Judges|Ruth|1 Samuel|2 Samuel|1 Kings|2 Kings|1 Chronicles|2 Chronicles|Ezra|Nehemiah|Esther|Job|Psalms|Proverbs|Ecclesiastes|Song of Solomon|Isaiah|Jeremiah|Lamentations|Ezekiel|Daniel|Hosea|Joel|Amos|Obadiah|Jonah|Micah|Nahum|Habakkuk|Zephaniah|Haggai|Zechariah|Malachi".split("|").mapIndexed { i, name ->
            CanonBook("GEN EXO LEV NUM DEU JOS JDG RUT 1SA 2SA 1KI 2KI 1CH 2CH EZR NEH EST JOB PSA PRO ECC SNG ISA JER LAM EZK DAN HOS JOL AMO OBA JON MIC NAM HAB ZEP HAG ZEC MAL".split(" ")[i], name, i + 1, "OT")
        } + "Matthew|Mark|Luke|John|Acts|Romans|1 Corinthians|2 Corinthians|Galatians|Ephesians|Philippians|Colossians|1 Thessalonians|2 Thessalonians|1 Timothy|2 Timothy|Titus|Philemon|Hebrews|James|1 Peter|2 Peter|1 John|2 John|3 John|Jude|Revelation".split("|").mapIndexed { i, name ->
            CanonBook("MAT MRK LUK JHN ACT ROM 1CO 2CO GAL EPH PHP COL 1TH 2TH 1TI 2TI TIT PHM HEB JAS 1PE 2PE 1JN 2JN 3JN JUD REV".split(" ")[i], name, i + 40, "NT")
        }
    private val byCode = books.associateBy { it.code }

    fun validatePackage(root: JSONObject, verses: List<BibleVerseEntity>) {
        val canon = root.optJSONObject("canon")
        require(canon != null && canon.optString("id") == ID && canon.optInt("totalBooks") == TOTAL_BOOKS) {
            "Package must declare the standard Protestant 66-book canon."
        }
        require(books.size == TOTAL_BOOKS && books.map { it.order } == (1..66).toList()) {
            "The application canonical book registry is invalid."
        }
        val jsonVerses = root.getJSONArray("verses")
        require(jsonVerses.length() == verses.size)
        verses.forEachIndexed { index, verse ->
            val canonical = byCode[verse.bookCode]
                ?: throw IllegalArgumentException("Unsupported canonical book code: ${verse.bookCode}")
            require(verse.bookName == canonical.name && verse.bookOrder == canonical.order) {
                "Book identity/order mismatch for ${verse.bookCode}; expected ${canonical.name} at ${canonical.order}."
            }
            require(jsonVerses.getJSONObject(index).optString("testament") == canonical.testament) {
                "Testament mismatch for ${verse.bookCode}; expected ${canonical.testament}."
            }
        }
        require(verses.all { it.verseNumber > 0 && it.verseEndNumber >= it.verseNumber }) {
            "Package contains an invalid verse range."
        }
        verses.groupBy { it.bookCode to it.chapter }.values.forEach { chapterVerses ->
            val ordered = chapterVerses.sortedBy { it.verseNumber }
            require(ordered.zipWithNext().all { (current, next) -> current.verseEndNumber < next.verseNumber }) {
                "Package contains duplicate or overlapping verse ranges."
            }
        }
        if (root.optJSONObject("translation")?.optString("scope") == "New Testament only") {
            require(verses.all { byCode.getValue(it.bookCode).testament == "NT" }) {
                "A New Testament-only translation cannot contain Old Testament verses."
            }
        }
    }
}

object BiblePackageImporter {
    const val AMH_1962_NT_ID = "AMH_1962_NT"
    const val AMH_1962_NT_DISPLAY_NAME = "አዲስ ኪዳን — 1954 ዓ.ም."
    const val AMH_1962_NT_PRINTED_EDITION = "1962 እ.አ.አ."
    const val EXPECTED_AMH_1962_NT_BOOKS = 27
    const val EXPECTED_AMH_1962_NT_VERSES = 7369
    const val AMH_1962_NT_ARCHIVE_SHA256 = "98a18377d4a3ba2d7ef082a9d31f3fc03d0480574e6053c44b948f31dd6dd77c"
    const val AMH_1962_NT_RIGHTS_URL = "https://ebible.org/amh/copyright.htm"
    const val AMH_1962_NT_COPYRIGHT_NOTICE = "The New Testament in the Amharic language of Ethiopia. copyright © 1962, 2003 United Bible Societies. Language: አማርኛ (Amharic). Amharic NT. Revised Amharic Bible in XML (2003). Printed version by United Bible Societies (C)1962. E-Text in transliterated ASCII format by Lapsley/Brooks Foundation 1994. Unicode UTF-8 transformation and XML-tagging by Dirk Röckmann 2003 (www.nt-text.net). With kind permission of the Bible Society of Ethiopia. Every non-commercial work using this data in any form must fully include this copyright statement!"

    suspend fun install(input: InputStream, dao: BibleDao): Int {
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
                verseEndNumber = v.optInt("verseEndNumber", v.getInt("verseNumber")),
                text = v.getString("text")
            )
        }
        ProtestantCanon66.validatePackage(root, verses)
        require(meta.optString("licenseName").isNotBlank() && meta.optString("licenseUrl").isNotBlank()) {
            "Package license metadata is required."
        }
        require(verses.all { it.chapter > 0 && it.verseNumber > 0 && it.verseEndNumber >= it.verseNumber && it.text.isNotBlank() }) {
            "Bible verse records must have a valid chapter, verse range and text."
        }
        val archiveDigest = meta.optString("sourceArchiveSha256").lowercase()
        require(archiveDigest.isBlank() || archiveDigest.matches(Regex("[a-f0-9]{64}"))) {
            "Source archive digest must be a SHA-256 hex value."
        }
        val trustedAmharicNt = meta.optString("id") == AMH_1962_NT_ID &&
            meta.optString("licenseUrl") == AMH_1962_NT_RIGHTS_URL &&
            meta.optString("scope") == "New Testament only" &&
            archiveDigest == AMH_1962_NT_ARCHIVE_SHA256 &&
            meta.optString("copyrightNotice") == AMH_1962_NT_COPYRIGHT_NOTICE &&
            verses.map { it.bookCode }.toSet().size == EXPECTED_AMH_1962_NT_BOOKS &&
            verses.size == EXPECTED_AMH_1962_NT_VERSES &&
            verses.all { ProtestantCanon66.books.first { book -> book.code == it.bookCode }.testament == "NT" }

        val translation = BibleTranslationEntity(
            id = meta.getString("id"),
            displayName = meta.getString("displayName"),
            languageCode = meta.getString("languageCode"),
            publisher = meta.optString("publisher", ""),
            licenseName = meta.getString("licenseName"),
            licenseUrl = meta.getString("licenseUrl"),
            rightsVerified = trustedAmharicNt,
            importedAt = System.currentTimeMillis(),
            sourceUrl = meta.optString("sourceArchive", meta.optString("licenseUrl")),
            sourceArchive = meta.optString("sourceArchive"),
            sourceArchiveSha256 = archiveDigest,
            printedEdition = meta.optString("printedEdition"),
            digitalRevision = meta.optString("digitalRevision"),
            corpusScope = meta.optString("scope"),
            copyrightNotice = meta.optString("copyrightNotice"),
            rightsStatus = if (trustedAmharicNt) "PUBLISHED_NON_COMMERCIAL_PERMISSION" else "UNVERIFIED_PACKAGE"
        )
        dao.installTranslation(translation, verses)
        return verses.size
    }
}

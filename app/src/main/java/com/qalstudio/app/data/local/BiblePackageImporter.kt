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
            val jsonVerse = jsonVerses.getJSONObject(index)
            val testament = jsonVerse.optString("testament")
            val jsonEnd = if (jsonVerse.has("verseEndNumber") && !jsonVerse.isNull("verseEndNumber")) jsonVerse.getInt("verseEndNumber") else null
            require(jsonEnd == verse.verseEndNumber) { "Verse range mismatch for ${verse.bookCode} ${verse.chapter}:${verse.verseNumber}." }
            require(testament == canonical.testament) {
                "Testament mismatch for ${verse.bookCode}; expected ${canonical.testament}."
            }
        }
        require(verses.all { it.verseEndNumber == null || it.verseEndNumber > it.verseNumber }) { "Package contains an invalid verse range." }
        verses.groupBy { it.bookCode to it.chapter }.values.forEach { chapterVerses ->
            var previousEnd = 0
            chapterVerses.sortedBy { it.verseNumber }.forEach { verse ->
                require(verse.verseNumber > previousEnd) { "Package contains overlapping verse ranges." }
                previousEnd = verse.verseEndNumber ?: verse.verseNumber
            }
        }
        val declaredScope = root.optJSONObject("translation")?.optString("scope").orEmpty()
        if (declaredScope == "New Testament only") {
            require(verses.all { byCode.getValue(it.bookCode).testament == "NT" }) {
                "A New Testament-only translation cannot contain Old Testament verses."
            }
        }
    }
}

object TrustedBibleSourceRegistry {
    const val AMH_1962_NT_ID = "AMH_1962_NT"
    const val AMH_1962_NT_ARCHIVE = "https://ebible.org/Scriptures/amh_usfm.zip"
    const val AMH_1962_NT_SHA256 = "98a18377d4a3ba2d7ef082a9d31f3fc03d0480574e6053c44b948f31dd6dd77c"
    const val AMH_1962_NT_LICENSE = "https://ebible.org/amh/copyright.htm"
    const val AMH_1962_NT_COPYRIGHT = "The New Testament in the Amharic language of Ethiopia. copyright © 1962, 2003 United Bible Societies. Language: አማርኛ (Amharic). Amharic NT. Revised Amharic Bible in XML (2003). Printed version by United Bible Societies (C)1962. E-Text in transliterated ASCII format by Lapsley/Brooks Foundation 1994. Unicode UTF-8 transformation and XML-tagging by Dirk Röckmann 2003 (www.nt-text.net). With kind permission of the Bible Society of Ethiopia. Every non-commercial work using this data in any form must fully include this copyright statement!"
    const val AMH_FULL_ID = "AMH_FULL_MAGNA"
    const val AMH_FULL_COMMIT = "e873238679d26668280f8ddf2d62046f8bbb79c4"
    const val AMH_FULL_REPOSITORY = "https://github.com/magna25/amharic-bible-json"
    const val AMH_FULL_README = "https://github.com/magna25/amharic-bible-json/blob/e873238679d26668280f8ddf2d62046f8bbb79c4/README.md"
    const val ENG_WEBU_ID = "ENG_WEBU_66"
    const val ENG_WEBU_COMMIT = "44ce9156b77649adf11c0bbcee89c1d80e2c1f1c"
    const val ENG_WEBU_SOURCE = "https://raw.githubusercontent.com/ringletech/webu-open-bible/$ENG_WEBU_COMMIT/json/complete-bible.json"
    const val ENG_WEBU_LICENSE = "https://ebible.org/find/details.php?id=engwebu"
    fun validate(meta: JSONObject) {
        if (meta.optString("id") == ENG_WEBU_ID) {
            require(meta.optString("languageCode") == "en") { "English WEBU corpus language mismatch." }
            require(meta.optString("sourceArchive") == ENG_WEBU_SOURCE) { "Untrusted English WEBU source snapshot." }
            require(meta.optString("licenseUrl") == ENG_WEBU_LICENSE) { "English WEBU rights URL is missing." }
            require(meta.optString("publisher") == "eBible.org") { "English WEBU publisher mismatch." }
            require(meta.optString("scope") == "Complete Bible — 66 books") { "English WEBU corpus scope mismatch." }
            require(meta.optString("sourceArchiveSha256").matches(Regex("[a-fA-F0-9]{64}"))) { "English WEBU source digest is missing." }
            require(meta.optString("licenseName").contains("Public Domain")) { "English WEBU public-domain status is missing." }
            return
        }
        if (meta.optString("id") == AMH_FULL_ID) {
            require(meta.optString("languageCode") == "am") { "Full Amharic corpus language mismatch." }
            require(meta.optString("sourceArchive").startsWith("$AMH_FULL_REPOSITORY/archive/$AMH_FULL_COMMIT")) { "Untrusted full Amharic source snapshot." }
            require(meta.optString("licenseUrl") == AMH_FULL_README) { "Full Amharic source attribution is missing." }
            require(meta.optString("scope") == "Complete Bible — 66 books") { "Full Amharic corpus scope mismatch." }
            require(meta.optString("sourceArchiveSha256").matches(Regex("[a-fA-F0-9]{64}"))) { "Full Amharic source archive digest is missing." }
            require(meta.optString("copyrightNotice").contains("free to use this data for any project")) { "Source permission statement is missing." }
            return
        }
        require(meta.optString("id") == AMH_1962_NT_ID) { "Source is not in the trusted Bible registry." }
        require(meta.optString("sourceArchive") == AMH_1962_NT_ARCHIVE) { "Archive URL is not trusted." }
        require(meta.optString("sourceArchiveSha256").equals(AMH_1962_NT_SHA256, true)) { "Missing or untrusted source archive SHA-256." }
        require(meta.optString("licenseUrl") == AMH_1962_NT_LICENSE) { "Rights URL is not trusted." }
        require(meta.optString("languageCode") == "am" && meta.optString("publisher") == "United Bible Societies") { "Publisher/language provenance mismatch." }
        require(meta.optString("scope") == "New Testament only" && meta.optString("printedEdition") == "1962 G.C." && meta.optString("digitalRevision") == "2003") { "Edition/scope provenance mismatch." }
        require(meta.optString("copyrightNotice") == AMH_1962_NT_COPYRIGHT) { "Copyright notice does not match trusted registry." }
    }
}

object BiblePackageImporter {
    fun install(input: InputStream, dao: BibleDao): Int {
        val root = JSONObject(input.bufferedReader(Charsets.UTF_8).use { it.readText() })
        val meta = root.getJSONObject("translation")
        TrustedBibleSourceRegistry.validate(meta)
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
                verseEndNumber = if (v.has("verseEndNumber") && !v.isNull("verseEndNumber")) v.getInt("verseEndNumber") else null,
                text = v.getString("text")
            )
        }
        ProtestantCanon66.validatePackage(root, verses)
        require(meta.optString("licenseName").isNotBlank() && meta.optString("licenseUrl").isNotBlank()) {
            "Package license metadata is required."
        }
        require(verses.all { it.chapter > 0 && it.verseNumber > 0 && it.text.isNotBlank() }) {
            "Bible verse records must have a valid chapter, verse number and text."
        }
        val archiveDigest = meta.optString("sourceArchiveSha256")
        require(archiveDigest.isBlank() || archiveDigest.matches(Regex("[a-fA-F0-9]{64}"))) {
            "Source archive digest must be a SHA-256 hex value."
        }
        val translation = BibleTranslationEntity(
            id = meta.getString("id"),
            displayName = meta.getString("displayName"),
            languageCode = meta.getString("languageCode"),
            publisher = meta.optString("publisher", ""),
            licenseName = meta.getString("licenseName"),
            licenseUrl = meta.getString("licenseUrl"),
            // Package metadata is untrusted input and cannot assert its own rights status.
            rightsVerified = false,
            importedAt = System.currentTimeMillis(),
            sourceUrl = meta.optString("sourceArchive", meta.optString("licenseUrl")),
            sourceArchive = meta.optString("sourceArchive"),
            sourceArchiveSha256 = archiveDigest.lowercase(),
            printedEdition = meta.optString("printedEdition"),
            digitalRevision = meta.optString("digitalRevision"),
            corpusScope = meta.optString("scope"),
            copyrightNotice = meta.optString("copyrightNotice"),
            rightsStatus = "NOT_INDEPENDENTLY_VERIFIED"
        )
        kotlinx.coroutines.runBlocking { dao.installTranslation(translation, verses) }
        return verses.size
    }
}

package com.qalstudio.app.data.local

import org.json.JSONObject
import java.io.InputStream

object Amh1962Source {
    const val ID = "AMH_1962"
    const val DISPLAY_NAME = "መጽሐፍ ቅዱስ — አዲስ ኪዳን (1962 ዓ.ም.)"
    const val LANGUAGE_CODE = "am"
    const val PUBLISHER = "United Bible Societies"
    const val LICENSE_NAME = "Non-commercial use with required copyright statement"
    const val LICENSE_URL = "https://ebible.org/amh/copyright.htm"
    const val COPYRIGHT_NOTICE = "The New Testament in the Amharic language of Ethiopia. copyright © 1962, 2003 United Bible Societies. Language: አማርኛ (Amharic). Amharic NT. Revised Amharic Bible in XML (2003). Printed version by United Bible Societies (C)1962. E-Text in transliterated ASCII format by Lapsley/Brooks Foundation 1994. Unicode UTF-8 transformation and XML-tagging by Dirk Röckmann 2003 (www.nt-text.net). With kind permission of the Bible Society of Ethiopia. Every non-commercial work using this data in any form must fully include this copyright statement!"

    fun validatePackageMetadata(meta: JSONObject, translation: BibleTranslationEntity) {
        if (translation.id != ID) return
        require(translation.displayName == DISPLAY_NAME) { "AMH_1962 must be labelled as the 1962 G.C. Amharic New Testament." }
        require(translation.languageCode == LANGUAGE_CODE) { "AMH_1962 language must be Amharic (am)." }
        require(translation.publisher == PUBLISHER) { "AMH_1962 publisher metadata is incorrect." }
        require(translation.licenseName == LICENSE_NAME) { "AMH_1962 non-commercial license label is required." }
        require(translation.licenseUrl == LICENSE_URL) { "AMH_1962 source URL must point to the official copyright statement." }
        require(meta.optString("copyrightNotice") == COPYRIGHT_NOTICE) {
            "AMH_1962 package must include the complete required copyright statement."
        }
        require(translation.rightsVerified) {
            "AMH_1962 is only accepted for QAL Studio's free, non-commercial educational distribution."
        }
    }
}

object BiblePackageImporter {
    fun install(input: InputStream, dao: BibleDao): Int {
        val root = JSONObject(input.bufferedReader(Charsets.UTF_8).use { it.readText() })
        val meta = root.getJSONObject("translation")
        val translation = BibleTranslationEntity(
            id = meta.getString("id"),
            displayName = meta.getString("displayName"),
            languageCode = meta.getString("languageCode"),
            publisher = meta.optString("publisher", ""),
            licenseName = meta.getString("licenseName"),
            licenseUrl = meta.getString("licenseUrl"),
            rightsVerified = meta.optBoolean("rightsVerified", false),
            importedAt = System.currentTimeMillis()
        )
        Amh1962Source.validatePackageMetadata(meta, translation)
        require(translation.rightsVerified) {
            "This package must document its applicable permission before installation."
        }
        val jsonVerses = root.getJSONArray("verses")
        require(jsonVerses.length() > 0) { "The Bible package contains no verses." }
        val verses = (0 until jsonVerses.length()).map { index ->
            val verse = jsonVerses.getJSONObject(index)
            BibleVerseEntity(
                translationId = translation.id,
                bookCode = verse.getString("bookCode"),
                bookName = verse.getString("bookName"),
                bookOrder = verse.getInt("bookOrder"),
                chapter = verse.getInt("chapter"),
                verseNumber = verse.getInt("verseNumber"),
                text = verse.getString("text")
            )
        }
        require(verses.all { it.chapter > 0 && it.verseNumber > 0 && it.text.isNotBlank() }) {
            "Bible verse records must have a valid chapter, verse number and text."
        }
        kotlinx.coroutines.runBlocking {
            dao.installTranslation(translation, verses)
        }
        return verses.size
    }
}
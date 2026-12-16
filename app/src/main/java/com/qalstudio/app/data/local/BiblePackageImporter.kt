package com.qalstudio.app.data.local

import org.json.JSONObject
import java.io.InputStream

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
        require(translation.rightsVerified) {
            "Confirm that you have permission to install and distribute this translation."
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
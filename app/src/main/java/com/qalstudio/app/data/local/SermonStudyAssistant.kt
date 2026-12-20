package com.qalstudio.app.data.local

data class ResolvedSermonPassage(
    val book: BibleBookSummary,
    val chapter: Int,
    val startVerse: Int,
    val endVerse: Int,
    val wholeChapter: Boolean = false
) {
    fun reference(): String = if (wholeChapter) "${book.bookName} $chapter" else
        "${book.bookName} $chapter:$startVerse" + if (endVerse == startVerse) "" else "-$endVerse"
}

data class PassageCharacterMatch(
    val displayName: String,
    val references: List<String>
)

/**
 * Deterministic, offline study aids. Every inferred item is tied to visible verse text;
 * these are study prompts, not authoritative interpretation.
 */
object SermonStudyAssistant {
    private data class CharacterEntry(val english: String, val amharic: String, val aliases: List<String>)

    private val characterIndex = listOf(
        CharacterEntry("Jesus", "ኢየሱስ", listOf("Jesus", "Christ", "Messiah", "ኢየሱስ", "ክርስቶስ")),
        CharacterEntry("Peter", "ጴጥሮስ", listOf("Peter", "Simon Peter", "ጴጥሮስ")),
        CharacterEntry("Paul", "ጳውሎስ", listOf("Paul", "Saul", "ጳውሎስ")),
        CharacterEntry("John", "ዮሐንስ", listOf("John", "ዮሐንስ")),
        CharacterEntry("Mary", "ማርያም", listOf("Mary", "ማርያም")),
        CharacterEntry("Joseph", "ዮሴፍ", listOf("Joseph", "ዮሴፍ")),
        CharacterEntry("Moses", "ሙሴ", listOf("Moses", "ሙሴ")),
        CharacterEntry("Abraham", "አብርሃም", listOf("Abraham", "Abram", "አብርሃም")),
        CharacterEntry("David", "ዳዊት", listOf("David", "ዳዊት")),
        CharacterEntry("Solomon", "ሰሎሞን", listOf("Solomon", "ሰሎሞን")),
        CharacterEntry("Isaiah", "ኢሳይያስ", listOf("Isaiah", "ኢሳይያስ")),
        CharacterEntry("Elijah", "ኤልያስ", listOf("Elijah", "ኤልያስ")),
        CharacterEntry("Elisha", "ኤልሳዕ", listOf("Elisha", "ኤልሳዕ")),
        CharacterEntry("Martha", "ማርታ", listOf("Martha", "ማርታ")),
        CharacterEntry("Lazarus", "አልዓዛር", listOf("Lazarus", "አልዓዛር")),
        CharacterEntry("Mary Magdalene", "መግደላዊት ማርያም", listOf("Mary Magdalene", "መግደላዊት ማርያም")),
        CharacterEntry("John the Baptist", "መጥምቁ ዮሐንስ", listOf("John the Baptist", "መጥምቁ ዮሐንስ")),
        CharacterEntry("Thomas", "ቶማስ", listOf("Thomas", "ቶማስ")),
        CharacterEntry("Stephen", "እስጢፋኖስ", listOf("Stephen", "እስጢፋኖስ")),
        CharacterEntry("Barnabas", "በርናባስ", listOf("Barnabas", "በርናባስ")),
        CharacterEntry("Timothy", "ጢሞቴዎስ", listOf("Timothy", "ጢሞቴዎስ")),
        CharacterEntry("Ruth", "ሩት", listOf("Ruth", "ሩት")),
        CharacterEntry("Esther", "አስቴር", listOf("Esther", "አስቴር")),
        CharacterEntry("Job", "ኢዮብ", listOf("Job", "ኢዮብ")),
        CharacterEntry("Noah", "ኖኅ", listOf("Noah", "ኖኅ")),
        CharacterEntry("Aaron", "አሮን", listOf("Aaron", "አሮን")),
        CharacterEntry("Joshua", "ኢያሱ", listOf("Joshua", "ኢያሱ")),
        CharacterEntry("Gideon", "ጌዴዎን", listOf("Gideon", "ጌዴዎን")),
        CharacterEntry("Samson", "ሶምሶን", listOf("Samson", "ሶምሶን")),
        CharacterEntry("Nehemiah", "ነህምያ", listOf("Nehemiah", "ነህምያ")),
        CharacterEntry("Daniel", "ዳንኤል", listOf("Daniel", "ዳንኤል"))
    )

    private data class ThemeCue(val key: String, val labels: Pair<String, String>, val words: List<String>)

    private val themeCues = listOf(
        ThemeCue("faith", "Faith" to "እምነት", listOf("faith", "believe", "trust", "እምነት", "አመነ")),
        ThemeCue("grace", "Grace" to "ጸጋ", listOf("grace", "ጸጋ")),
        ThemeCue("love", "Love" to "ፍቅር", listOf("love", "loved", "ፍቅር", "ወደደ")),
        ThemeCue("prayer", "Prayer" to "ጸሎት", listOf("pray", "prayer", "ጸሎት", "ጸለየ")),
        ThemeCue("forgiveness", "Forgiveness" to "ይቅርታ", listOf("forgive", "forgiveness", "ይቅርታ")),
        ThemeCue("kingdom", "Kingdom of God" to "መንግሥተ እግዚአብሔር", listOf("kingdom", "መንግሥት")),
        ThemeCue("repentance", "Repentance" to "ንስሐ", listOf("repent", "repentance", "ንስሐ")),
        ThemeCue("hope", "Hope" to "ተስፋ", listOf("hope", "ተስፋ")),
        ThemeCue("salvation", "Salvation" to "ድነት", listOf("save", "salvation", "saved", "ድነት", "አዳነ")),
        ThemeCue("peace", "Peace" to "ሰላም", listOf("peace", "ሰላም")),
        ThemeCue("wisdom", "Wisdom" to "ጥበብ", listOf("wisdom", "wise", "ጥበብ"))
    )

    fun resolveReference(raw: String, books: List<BibleBookSummary>): ResolvedSermonPassage? {
        val normalized = raw.trim()
        if (normalized.isEmpty()) return null
        val book = books.sortedByDescending { it.bookName.length }
            .firstOrNull { normalized.startsWith(it.bookName, ignoreCase = true) } ?: return null
        val remainder = normalized.substring(book.bookName.length).trim()
        val match = Regex("^(\\d+)(?::(\\d+)(?:[-–](\\d+))?)?$").matchEntire(remainder) ?: return null
        val chapter = match.groupValues[1].toIntOrNull() ?: return null
        val hasVerse = match.groupValues[2].isNotEmpty()
        val start = match.groupValues[2].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 1
        val end = if (!hasVerse) Int.MAX_VALUE
            else match.groupValues[3].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: start
        if (chapter !in 1..book.chapterCount || start < 1 || end < start) return null
        return ResolvedSermonPassage(book, chapter, start, end, wholeChapter = !hasVerse)
    }

    fun characters(verses: List<BibleVerseEntity>, english: Boolean): List<PassageCharacterMatch> =
        characterIndex.mapNotNull { entry ->
            val hits = verses.filter { verse ->
                entry.aliases.any { alias ->
                    if (alias.any { it.code > 127 }) verse.text.contains(alias, ignoreCase = true)
                    else Regex("(?<![\\p{L}\\p{N}])${Regex.escape(alias)}(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
                        .containsMatchIn(verse.text)
                }
            }
            if (hits.isEmpty()) null else PassageCharacterMatch(
                if (english) entry.english else entry.amharic,
                hits.map { "${it.bookName} ${it.chapter}:${it.verseNumber}" }.distinct()
            )
        }

    fun themeSuggestions(verses: List<BibleVerseEntity>, english: Boolean): List<String> =
        themeCues.mapNotNull { cue ->
            val hits = verses.filter { verse ->
                cue.words.any { word -> verse.text.contains(word, ignoreCase = true) }
            }
            if (hits.isEmpty()) null else {
                val refs = hits.joinToString(", ") { "${it.chapter}:${it.verseNumber}" }
                "${if (english) cue.labels.first else cue.labels.second} — ${if (english) "textual cue" else "በጽሑፉ የታየ ምልክት"}: $refs"
            }
        }

    fun bookContext(
        book: BibleBookSummary,
        passage: ResolvedSermonPassage,
        english: Boolean,
        bookVerses: List<BibleVerseEntity>,
        selectedVerses: List<BibleVerseEntity>
    ): String {
        val allText = bookVerses.joinToString(" ") { it.text }
        val stopWords = if (english) setOf(
            "the", "and", "for", "that", "with", "you", "your", "his", "her", "they", "them",
            "was", "were", "are", "is", "of", "to", "in", "on", "as", "at", "by", "from",
            "he", "she", "it", "we", "our", "be", "not", "but", "this", "which", "who",
            "will", "shall", "have", "has", "had", "unto", "their", "there", "then"
        ) else setOf(
            "እና", "የ", "ነው", "ናቸው", "ከ", "ለ", "በ", "ወደ", "ላይ", "ይህ", "ይህን",
            "እርሱ", "እሷ", "እነርሱ", "እንዲሁ", "ውስጥ", "ስለ", "ግን", "ወይም", "አንድ"
        )
        val frequentTerms = Regex("[\\p{L}\\p{N}]{2,}")
            .findAll(allText.lowercase())
            .map { it.value }
            .filter { it !in stopWords }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(10)
            .map { "${it.key} (${it.value})" }
        val chapterMap = bookVerses.groupBy { it.chapter }.toSortedMap().map { (chapter, verses) ->
            val first = verses.firstOrNull()?.text.orEmpty().replace(Regex("\\s+"), " ").take(105)
            if (english) "Chapter $chapter · ${verses.size} verses — $first"
            else "ምዕራፍ $chapter · ${verses.size} ቁጥሮች — $first"
        }
        val firstIndex = bookVerses.indexOfFirst { it.id == selectedVerses.firstOrNull()?.id }
        val previous = if (firstIndex > 0) bookVerses[firstIndex - 1] else null
        val lastId = selectedVerses.lastOrNull()?.id
        val lastIndex = bookVerses.indexOfFirst { it.id == lastId }
        val next = if (lastIndex >= 0 && lastIndex < bookVerses.lastIndex) bookVerses[lastIndex + 1] else null
        val contextLines = buildList {
            if (previous != null) add("Before: ${previous.bookName} ${previous.chapter}:${previous.verseNumber} — ${previous.text}")
            add("Selected: ${passage.reference()} — ${selectedVerses.size} verses")
            if (next != null) add("After: ${next.bookName} ${next.chapter}:${next.verseNumber} — ${next.text}")
        }
        val termsText = if (frequentTerms.isEmpty()) {
            if (english) "No repeated terms could be extracted from this corpus." else "ከዚህ ጽሑፍ ተደጋጋሚ ቃላት ማውጣት አልተቻለም።"
        } else frequentTerms.joinToString(", ")
        val chapterText = chapterMap.joinToString("\\n")
        return if (english) {
            "AUTOMATIC BOOK OVERVIEW · ${book.bookName}\\n" +
                "Installed corpus: ${book.chapterCount} chapters · ${book.verseCount} indexed verses.\\n" +
                "Passage position:\\n${contextLines.joinToString("\\n")}\\n\\n" +
                "REPEATED TERMS IN THIS BOOK (frequency cues, not a theological conclusion)\\n$termsText\\n\\n" +
                "CHAPTER MAP (first-verse excerpts)\\n$chapterText\\n\\n" +
                "EXPOSITORY WORKFLOW\\n" +
                "1. Read the whole book and identify its literary flow.\\n" +
                "2. Observe the original audience and situation from the text.\\n" +
                "3. Trace repeated themes and key words across chapters.\\n" +
                "4. Locate the selected passage in the argument or narrative.\\n" +
                "5. Explain how the selected passage contributes to the book's message.\\n\\n" +
                "This is a text-derived study aid generated offline from the installed edition, not a scholarly commentary. Historical authorship and dates are not asserted without a verified reference."
        } else {
            "ራስ-ሰር የመጽሐፍ አጠቃላይ ጥናት · ${book.bookName}\\n" +
                "የተጫነው ጽሑፍ፦ ${book.chapterCount} ምዕራፎች · ${book.verseCount} የተመዘገቡ ቁጥሮች።\\n" +
                "የክፍሉ አውድ፦\\n${contextLines.joinToString("\\n")}\\n\\n" +
                "በመጽሐፉ ውስጥ ተደጋጋሚ ቃላት (የጽሑፍ ምልክቶች፣ የትርጓሜ ውሳኔ አይደሉም)\\n$termsText\\n\\n" +
                "የምዕራፎች ካርታ (የመጀመሪያ ቁጥር አጭር ክፍል)\\n$chapterText\\n\\n" +
                "የገላጭ ጥናት ሂደት\\n" +
                "1. መጽሐፉን ሙሉ በሙሉ አንብበው የሐሳቡን ፍሰት ይለዩ።\\n" +
                "2. ተቀባዮቹንና ሁኔታውን ከጽሑፉ ይመርምሩ።\\n" +
                "3. ተደጋጋሚ ጭብጦችንና ቁልፍ ቃላትን በምዕራፎች ይከታተሉ።\\n" +
                "4. የተመረጠው ክፍል በመጽሐፉ ትረካ ወይም ክርክር ውስጥ ያለውን ቦታ ይለዩ።\\n" +
                "5. ክፍሉ ለመጽሐፉ መልእክት ያለውን አስተዋፅኦ ያብራሩ።\\n\\n" +
                "ይህ ከተጫነው የመጽሐፍ ቅዱስ ጽሑፍ በመነሳት ከመስመር ውጭ የተዘጋጀ የጥናት እገዛ ነው፤ የምሁራን ትችት አይደለም። የተረጋገጠ ምንጭ ከሌለ የጸሐፊና የቀን መረጃ አይገመትም።"
        }
    }
}

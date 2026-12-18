package com.qalstudio.app.sermon

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.floor
import kotlin.math.roundToInt

data class SermonSection(
    val id: String,
    val heading: String,
    val purpose: String,
    val minutes: Int,
    val mainReference: String = "",
    val supportingReferences: String = "",
    val contextNotes: String = "",
    val mainPoints: String = "",
    val deliveryNotes: String = "",
    val application: String = "",
    val mainVerseText: String = "",
    val supportingVerseText: String = ""
)

data class SermonPlan(
    val templateId: String,
    val allowedMinutes: Int = 40,
    val targetMinutes: Int = 34,
    val title: String = "",
    val mainPassage: String = "",
    val mainPassageText: String = "",
    val audience: String = "",
    val purpose: String = "",
    val centralTruth: String = "",
    val introduction: String = "",
    val introductionMinutes: Int = 0,
    val conclusion: String = "",
    val conclusionMinutes: Int = 0,
    val sections: List<SermonSection> = emptyList(),
    val speakerNotes: String = ""
)

data class SermonTemplate(
    val id: String,
    val nameEn: String,
    val nameAm: String,
    val descriptionEn: String,
    val descriptionAm: String,
    val sectionHeadings: List<String>,
    val sectionPurposes: List<String>,
    val weights: List<Int>
)

object SermonTemplateCatalog {
    val templates = listOf(
        SermonTemplate("expository", "Expository sermon", "ገላጭ ስብከት", "Explain the passage in its literary and historical context.", "ክፍሉን በታሪካዊና በጽሑፋዊ አውዱ ያብራሩ።", listOf("Understand the passage", "Main truth", "Point 1 — Explain", "Point 2 — Apply", "Point 3 — Respond"), listOf("Read the full passage and state its context.", "Express the author's central message.", "Explain the first movement of the text.", "Connect the next movement to faithful living.", "Call for a response grounded in the text."), listOf(10, 10, 25, 25, 30)),
        SermonTemplate("textual", "Textual sermon", "ጽሑፋዊ ስብከት", "Build the message around the key words and movements of a short text.", "በአጭር የመጽሐፍ ቅዱስ ጽሑፍ ቁልፍ ቃላትና ክፍሎች ላይ ይገንቡ።", listOf("Read and frame the text", "Key phrase 1", "Key phrase 2", "Key phrase 3", "The text's call"), listOf("Read the whole unit and identify its setting.", "Unpack the first key phrase from its context.", "Explain the second phrase and its connection.", "Explain the third phrase without isolating it.", "Summarize the author's call and response."), listOf(10, 25, 25, 25, 15)),
        SermonTemplate("topical", "Topical sermon", "ርዕሰ ጉዳያዊ ስብከት", "Trace one biblical topic through carefully chosen passages.", "አንድን የመጽሐፍ ቅዱስ ርዕስ በተመረጡ ክፍሎች ይከታተሉ።", listOf("Define the topic", "Biblical foundation", "What Scripture teaches", "Common misunderstanding", "Faithful response"), listOf("Define the question and boundaries of the topic.", "Establish the primary passage and its context.", "Compare supporting passages in their own contexts.", "Correct a misunderstanding with Scripture.", "Apply the whole biblical teaching."), listOf(15, 20, 30, 15, 20)),
        SermonTemplate("narrative", "Narrative sermon", "ትረካዊ ስብከት", "Follow the story's setting, tension, turning point and resolution.", "የታሪኩን መነሻ፣ ግጭት፣ ለውጥና መፍትሔ ይከተሉ።", listOf("Setting and characters", "The tension", "The turning point", "Resolution and meaning", "Our response"), listOf("Locate the story in the book and its wider context.", "Describe the central tension using the text.", "Explain the decisive moment and God's action.", "Show how the story resolves and what it reveals.", "Apply the passage without forcing details."), listOf(15, 20, 25, 20, 20)),
        SermonTemplate("character", "Biblical character study", "የመጽሐፍ ቅዱስ ገጸ ባሕርይ ጥናት", "Study a person's life while keeping God's work and the text central.", "የሰውን ሕይወት ሲያጠኑ የእግዚአብሔርን ሥራና ጽሑፉን ማዕከል ያድርጉ።", listOf("Historical setting", "Faith and choices", "Failure or testing", "God's work and grace", "Lessons for today"), listOf("Identify the person's place in the biblical story.", "Examine decisions and motives the text reveals.", "Address failures or tests honestly.", "Highlight God's action rather than hero worship.", "Draw careful, text-based lessons."), listOf(15, 20, 20, 25, 20)),
        SermonTemplate("doctrinal", "Doctrinal sermon", "ትምህርተ እምነት ስብከት", "Explain a Christian doctrine from its primary texts and implications.", "አንድን የክርስትና እምነት ትምህርት ከዋና ጽሑፎቹና ከተግባራዊ ውጤቱ ጋር ያብራሩ።", listOf("Question and definition", "Primary biblical text", "Supporting biblical witness", "Meaning for faith", "Practice and hope"), listOf("State the question and define terms carefully.", "Explain the doctrine from its primary passage.", "Bring supporting texts in context.", "Clarify what the doctrine means and does not mean.", "Show its implications for worship and life."), listOf(10, 25, 20, 25, 20)),
        SermonTemplate("evangelistic", "Evangelistic sermon", "ወንጌላዊ ስብከት", "Present the gospel clearly and invite a thoughtful response.", "ወንጌሉን በግልጽ ያቅርቡና በትህትና ምላሽ ይጋብዙ።", listOf("Human need", "God's character and promise", "Christ and the gospel", "Response of faith", "Invitation and next steps"), listOf("Describe the need with compassion, not shame.", "Show God's holiness, love and promise from Scripture.", "Explain Christ's work using the chosen text.", "Clarify repentance, faith and grace.", "Invite a response without pressure or manipulation."), listOf(15, 20, 30, 20, 15)),
        SermonTemplate("devotional", "Devotional sermon", "የመንፈሳዊ ሕይወት ስብከት", "Lead listeners from careful reading to prayerful practice.", "አድማጮችን ከጥንቃቄ ንባብ ወደ ጸሎትና ተግባር ይምሩ።", listOf("Read and observe", "What the passage reveals", "Personal reflection", "Practice this week", "Prayerful close"), listOf("Read the passage and notice repeated details.", "Explain what it reveals about God and people.", "Offer reflection questions grounded in the text.", "Give one or two realistic practices.", "Close with a Scripture-shaped prayer."), listOf(15, 25, 20, 25, 15)),
        SermonTemplate("biblical-theology", "Biblical theology", "መጽሐፍ ቅዱሳዊ ሥነ መለኮት", "Trace a theme within its book and across the biblical story.", "ጭብጡን በመጽሐፉና በመጽሐፍ ቅዱስ ታሪክ ውስጥ ይከታተሉ።", listOf("Theme in its first context", "Development in the book", "Wider biblical storyline", "Fulfilment in Christ", "Church and life today"), listOf("Define the theme from the selected text.", "Trace how the book develops the theme.", "Connect other passages without flattening context.", "Explain the relationship to Christ and the gospel.", "Apply the theme to the church today."), listOf(15, 20, 25, 20, 20)),
        SermonTemplate("problem-solution", "Problem and biblical response", "ችግርና መጽሐፍ ቅዱሳዊ መፍትሔ", "Address a real-life question through a passage's actual message.", "የሕይወት ጥያቄን በጽሑፉ እውነተኛ መልእክት ይመልሱ።", listOf("Name the question", "What the text says", "God's answer", "Practicing the answer", "Hope and encouragement"), listOf("Describe the concern accurately and pastorally.", "Read the passage in context before applying it.", "Explain the biblical answer and its limits.", "Offer specific and compassionate next steps.", "End with hope rooted in Scripture."), listOf(15, 20, 25, 25, 15)),
        SermonTemplate("seasonal", "Seasonal or special occasion", "የወቅትና የልዩ በዓል ስብከት", "Connect the occasion to a passage without reducing Scripture to the event.", "የልዩ ወቅቱን ከጽሑፉ ጋር ያገናኙ፤ ቃሉን ግን ለዝግጅቱ ብቻ አታጥቡት።", listOf("Occasion and biblical setting", "Central passage", "Meaning of the occasion", "Community response", "Sending and blessing"), listOf("Name the occasion and its pastoral significance.", "Establish the passage's original context.", "Explain the connection carefully.", "Invite a shared response and concrete action.", "Close with a clear sending word."), listOf(10, 25, 25, 25, 15)),
        SermonTemplate("thanksgiving", "Thanksgiving and testimony", "የምስጋናና ምስክርነት ስብከት", "Shape gratitude around God's character and the testimony of Scripture.", "ምስጋናን በእግዚአብሔር ባሕርይና በቃሉ ምስክርነት ላይ ያቁሙ።", listOf("Remember God's faithfulness", "Read the testimony text", "Give thanks with discernment", "Share and serve", "Commit the future to God"), listOf("Set the testimony in its real context.", "Explain the passage's reason for gratitude.", "Distinguish gratitude from denying hardship.", "Invite generous service and encouragement.", "Close with trust and thanksgiving."), listOf(15, 20, 20, 25, 20))
    )

    fun find(id: String): SermonTemplate = templates.firstOrNull { it.id == id } ?: templates.first()

    /** Localizes only untouched generated blank-point labels; user-edited headings remain unchanged. */
    fun displaySectionHeading(section: SermonSection, english: Boolean): String {
        if (!section.id.startsWith("blank-")) return section.heading
        val generatedIndex = section.id.removePrefix("blank-").toIntOrNull() ?: return section.heading
        val englishDefault = "Main point $generatedIndex"
        val amharicDefault = "ዋና ነጥብ $generatedIndex"
        return when (section.heading) {
            englishDefault, amharicDefault -> if (english) englishDefault else amharicDefault
            else -> section.heading
        }
    }

    fun createBlankPlan(allowedMinutes: Int = 40): SermonPlan {
        val allowed = allowedMinutes.coerceAtLeast(1)
        val target = recommendedMinutes(allowed)
        val timeParts = allocateMinutes(target, listOf(10, 80, 10))
        val minutes = allocateMinutes(timeParts[1], listOf(1, 1, 1))
        return SermonPlan(
            templateId = "blank",
            allowedMinutes = allowed,
            targetMinutes = target,
            introductionMinutes = timeParts[0],
            conclusionMinutes = timeParts[2],
            sections = (1..3).map { index ->
                SermonSection(
                    id = "blank-$index",
                    heading = "Main point $index",
                    purpose = "",
                    minutes = minutes[index - 1]
                )
            }
        )
    }

    fun createPlan(templateId: String, allowedMinutes: Int = 40): SermonPlan {
        val template = find(templateId)
        val target = recommendedMinutes(allowedMinutes)
        val timeParts = allocateMinutes(target, listOf(10, 80, 10))
        val minutes = allocateMinutes(timeParts[1], template.weights)
        return SermonPlan(
            templateId = template.id,
            allowedMinutes = allowedMinutes.coerceAtLeast(1),
            targetMinutes = target,
            introductionMinutes = timeParts[0],
            conclusionMinutes = timeParts[2],
            sections = template.sectionHeadings.mapIndexed { index, heading ->
                SermonSection(
                    id = "${template.id}-${index + 1}",
                    heading = heading,
                    purpose = template.sectionPurposes[index],
                    minutes = minutes[index]
                )
            }
        )
    }

    fun recommendedMinutes(allowedMinutes: Int): Int {
        val allowed = allowedMinutes.coerceAtLeast(1)
        val lower = (allowed * 0.80).roundToInt()
        val upper = (allowed * 0.90).toInt().coerceAtLeast(lower)
        return (allowed * 0.85).roundToInt().coerceIn(lower, upper)
    }

    fun targetRange(allowedMinutes: Int): IntRange {
        val allowed = allowedMinutes.coerceAtLeast(1)
        val lower = (allowed * 0.80).roundToInt()
        val upper = (allowed * 0.90).toInt().coerceAtLeast(lower)
        return lower..upper
    }

    fun allocateMinutes(total: Int, weights: List<Int>): List<Int> {
        require(weights.isNotEmpty() && weights.all { it >= 0 } && weights.sum() > 0)
        val safeTotal = total.coerceAtLeast(0)
        val weightSum = weights.sum()
        val exact = weights.map { safeTotal.toDouble() * it / weightSum }
        val base = exact.map { floor(it).toInt() }.toMutableList()
        var remainder = safeTotal - base.sum()
        exact.indices.sortedByDescending { exact[it] - base[it] }.forEach { index ->
            if (remainder > 0) {
                base[index] += 1
                remainder -= 1
            }
        }
        return base
    }
}

object SermonPlanCodec {
    private const val FORMAT = "qal-sermon-plan-v1"

    fun encode(plan: SermonPlan): String {
        val sections = JSONArray()
        plan.sections.forEach { section ->
            sections.put(JSONObject()
                .put("id", section.id)
                .put("heading", section.heading)
                .put("purpose", section.purpose)
                .put("minutes", section.minutes)
                .put("mainReference", section.mainReference)
                .put("supportingReferences", section.supportingReferences)
                .put("contextNotes", section.contextNotes)
                .put("mainPoints", section.mainPoints)
                .put("deliveryNotes", section.deliveryNotes)
                .put("application", section.application)
                .put("mainVerseText", section.mainVerseText)
                .put("supportingVerseText", section.supportingVerseText))
        }
        return JSONObject()
            .put("format", FORMAT)
            .put("templateId", plan.templateId)
            .put("allowedMinutes", plan.allowedMinutes)
            .put("targetMinutes", plan.targetMinutes)
            .put("title", plan.title)
            .put("mainPassage", plan.mainPassage)
            .put("mainPassageText", plan.mainPassageText)
            .put("audience", plan.audience)
            .put("purpose", plan.purpose)
            .put("centralTruth", plan.centralTruth)
            .put("introduction", plan.introduction)
            .put("introductionMinutes", plan.introductionMinutes)
            .put("conclusion", plan.conclusion)
            .put("conclusionMinutes", plan.conclusionMinutes)
            .put("sections", sections)
            .put("speakerNotes", plan.speakerNotes)
            .toString()
    }

    fun decodeOrNull(encoded: String): SermonPlan? = runCatching {
        val json = JSONObject(encoded)
        require(json.optString("format") == FORMAT)
        val sections = json.optJSONArray("sections") ?: JSONArray()
        SermonPlan(
            templateId = json.getString("templateId"),
            allowedMinutes = json.optInt("allowedMinutes", 40).coerceAtLeast(1),
            targetMinutes = json.optInt("targetMinutes", 34).coerceAtLeast(1),
            title = json.optString("title"),
            mainPassage = json.optString("mainPassage"),
            mainPassageText = json.optString("mainPassageText"),
            audience = json.optString("audience"),
            purpose = json.optString("purpose"),
            centralTruth = json.optString("centralTruth"),
            introduction = json.optString("introduction"),
            introductionMinutes = json.optInt("introductionMinutes", 0).coerceAtLeast(0),
            conclusion = json.optString("conclusion"),
            conclusionMinutes = json.optInt("conclusionMinutes", 0).coerceAtLeast(0),
            sections = (0 until sections.length()).map { index ->
                val item = sections.getJSONObject(index)
                SermonSection(
                    id = item.optString("id", "section-$index"),
                    heading = item.optString("heading"),
                    purpose = item.optString("purpose"),
                    minutes = item.optInt("minutes").coerceAtLeast(0),
                    mainReference = item.optString("mainReference"),
                    supportingReferences = item.optString("supportingReferences"),
                    contextNotes = item.optString("contextNotes"),
                    mainPoints = item.optString("mainPoints"),
                    deliveryNotes = item.optString("deliveryNotes"),
                    application = item.optString("application"),
                    mainVerseText = item.optString("mainVerseText"),
                    supportingVerseText = item.optString("supportingVerseText")
                )
            },
            speakerNotes = json.optString("speakerNotes")
        )
    }.getOrNull()
}

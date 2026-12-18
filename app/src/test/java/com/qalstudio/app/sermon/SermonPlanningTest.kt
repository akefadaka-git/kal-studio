package com.qalstudio.app.sermon

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SermonPlanningTest {
    @Test
    fun fortyMinuteSlotTargetsThirtyFourMinutesWithSafeBuffer() {
        assertEquals(34, SermonTemplateCatalog.recommendedMinutes(40))
        assertEquals(32..36, SermonTemplateCatalog.targetRange(40))
        assertEquals(6, 40 - SermonTemplateCatalog.recommendedMinutes(40))
    }

    @Test
    fun everyGuidedTemplateHasCompleteTimedSections() {
        assertTrue(SermonTemplateCatalog.templates.size >= 10)
        SermonTemplateCatalog.templates.forEach { template ->
            val plan = SermonTemplateCatalog.createPlan(template.id, 40)
            assertTrue(plan.sections.size >= 4)
            assertEquals(34, plan.introductionMinutes + plan.sections.sumOf { it.minutes } + plan.conclusionMinutes)
            assertTrue(plan.sections.all { it.heading.isNotBlank() && it.purpose.isNotBlank() && it.minutes > 0 })
        }
    }

    @Test
    fun blankSermonStartsWithEditableEmptyPointsAndCompleteTimeBudget() {
        val blank = SermonTemplateCatalog.createBlankPlan(40)
        assertEquals("blank", blank.templateId)
        assertEquals(34, blank.targetMinutes)
        assertEquals(34, blank.introductionMinutes + blank.sections.sumOf { it.minutes } + blank.conclusionMinutes)
        assertTrue(blank.sections.all { it.mainReference.isEmpty() && it.contextNotes.isEmpty() && it.mainPoints.isEmpty() })
    }

    @Test
    fun generatedBlankPointHeadingsFollowSelectedLanguageButPreserveUserEdits() {
        val blank = SermonTemplateCatalog.createBlankPlan(40)
        val first = blank.sections.first()
        assertEquals("Main point 1", SermonTemplateCatalog.displaySectionHeading(first, true))
        assertEquals("ዋና ነጥብ 1", SermonTemplateCatalog.displaySectionHeading(first, false))
        assertEquals("Main point 2", SermonTemplateCatalog.displaySectionHeading(blank.sections[1], true))
        assertEquals("ዋና ነጥብ 2", SermonTemplateCatalog.displaySectionHeading(blank.sections[1], false))
        assertEquals("My own heading", SermonTemplateCatalog.displaySectionHeading(first.copy(heading = "My own heading"), false))
    }

    @Test
    fun allocationsAlwaysSumToRequestedTarget() {
        listOf(1, 7, 15, 32, 34, 36, 60, 90, 120).forEach { target ->
            val allocation = SermonTemplateCatalog.allocateMinutes(target, listOf(10, 20, 30, 25, 15))
            assertEquals(target, allocation.sum())
            assertTrue(allocation.all { it >= 0 })
        }
    }

    @Test
    fun planCodecPreservesScriptureReferencesNotesAndTiming() {
        val original = SermonTemplateCatalog.createPlan("expository", 40).copy(
            title = "The True Vine",
            mainPassage = "John 15:1-8",
            mainPassageText = "I am the true vine.",
            centralTruth = "Abide in Christ and bear fruit.",
            sections = SermonTemplateCatalog.createPlan("expository", 40).sections.mapIndexed { index, section ->
                section.copy(
                    mainReference = if (index == 0) "John 15:1-8" else "John 15:${index + 1}",
                    supportingReferences = "Psalm 1:1-3; Galatians 5:22-23",
                    contextNotes = "Read the paragraph in context.",
                    mainPoints = "Observe, explain, and support the point from the passage.",
                    application = "Practice the truth this week.",
                    mainVerseText = "Abide in me.",
                    supportingVerseText = "The fruit of the Spirit is love."
                )
            }
        )
        val decoded = SermonPlanCodec.decodeOrNull(SermonPlanCodec.encode(original))
        assertNotNull(decoded)
        assertEquals(original, decoded)
    }

    @Test
    fun legacyPlainTextOutlineIsNotMisreadAsStructuredPlan() {
        assertNull(SermonPlanCodec.decodeOrNull("Old free-form sermon notes"))
    }

    @Test
    fun recommendedTimeNeverExceedsAllowedTime() {
        (1..240).forEach { allowed ->
            val target = SermonTemplateCatalog.recommendedMinutes(allowed)
            assertTrue(target <= allowed)
            assertTrue(target in SermonTemplateCatalog.targetRange(allowed))
        }
    }
}

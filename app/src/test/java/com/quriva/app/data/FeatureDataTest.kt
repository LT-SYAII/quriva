package com.quriva.app.data

import android.app.Application
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
class FeatureDataTest {
    @Test fun everyBundledCollectionEntryHasBothCatalogLabels() {
        val context: Application = RuntimeEnvironment.getApplication()
        val readings = IslamicContentRepository.content(context)
        val names = IslamicContentRepository.asmaulHusna(context)
        assertEquals(97, readings.size)
        assertEquals(99, names.size)
        for (english in listOf(false, true)) {
            assertTrue(readings.all { it.displayTitle(english).isNotBlank() && it.displayCategory(english).isNotBlank() })
            assertTrue(names.all { it.displayMeaning(english).isNotBlank() })
        }
        assertEquals("Doa Sebelum Tidur", readings.first().displayTitle(false))
        assertEquals("Before sleeping", readings.first().displayTitle(true))
    }

    @Test fun remindersCountLocalDatesAndUseTheCalendarEventLabels() {
        val late = Calendar.getInstance().apply { clear(); set(2026, Calendar.DECEMBER, 31, 23, 50) }
        val midnight = (late.clone() as Calendar).apply { add(Calendar.MINUTE, 10) }
        assertEquals(1L, IslamicCalendar.calendarDaysUntil(late.timeInMillis, midnight.timeInMillis))
        assertEquals(0L, IslamicCalendar.calendarDaysUntil(midnight.timeInMillis, late.timeInMillis))
        val eid = IslamicCalendar.events.single { it.id == "eid-fitr" }
        assertEquals("Idulfitri", eid.displayName(false))
        assertEquals("Eid al-Fitr", eid.displayName(true))
    }

    @Test fun keyboardReferencesRespectChapterBoundaries() {
        val context: Application = RuntimeEnvironment.getApplication()
        assertEquals(2 to 255, QuranRepository.validVerseReference(context, " 002:255 "))
        assertEquals(114 to 6, QuranRepository.validVerseReference(context, "114:6"))
        for (invalid in listOf("1:0", "0:1", "1:8", "2:287", "115:1", "1:", "Allah")) {
            assertNull(invalid, QuranRepository.validVerseReference(context, invalid))
        }
    }
}

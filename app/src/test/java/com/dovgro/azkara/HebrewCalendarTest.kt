package com.dovgro.azkara

import com.dovgro.azkara.core.*
import com.ibm.icu.util.GregorianCalendar
import com.ibm.icu.util.HebrewCalendar as IcuHebrew
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HebrewCalendarTest {
    // ICU months are 0-based from Tishri; ADAR_1 (5) exists only in leap years.
    private fun icuToMine(year: Int, icuMonth: Int): Int = when (icuMonth) {
        0 -> 7; 1 -> 8; 2 -> 9; 3 -> 10; 4 -> 11
        5 -> 12            // Adar I
        6 -> if (HebrewCalendar.isLeap(year)) 13 else 12
        else -> icuMonth - 6 // 7 Nisan → 1 … 12 Elul → 6
    }

    // ICU4J 76 gets Heshvan 5806 wrong (30 days; hebcal and the arithmetic calendar say 29), so only
    // compare where it is reliable and pin the disputed range against hebcal below.
    @Test fun matchesIcuFor1900To2040() {
        val cal = IcuHebrew()
        var d = LocalDate.of(1900, 1, 1)
        val end = LocalDate.of(2040, 12, 31)
        while (!d.isAfter(end)) {
            cal.set(java.util.Calendar.ERA, 0)
            val g = GregorianCalendar(d.year, d.monthValue - 1, d.dayOfMonth)
            cal.timeInMillis = g.timeInMillis
            val y = cal.get(java.util.Calendar.YEAR)
            val expected = HDate(y, icuToMine(y, cal.get(java.util.Calendar.MONTH)), cal.get(java.util.Calendar.DAY_OF_MONTH))
            val actual = HebrewCalendar.fromGregorian(d)
            assertEquals("for $d", expected, actual)
            assertEquals(d, HebrewCalendar.toGregorian(actual))
            d = d.plusDays(1)
        }
    }

    @Test fun knownDates() {
        // verified with `hebcal -d`
        assertEquals(HDate(5806, 8, 29), HebrewCalendar.fromGregorian(LocalDate.of(2045, 11, 9)))
        assertEquals(HDate(5806, 9, 1), HebrewCalendar.fromGregorian(LocalDate.of(2045, 11, 10)))
        assertEquals(HDate(5785, 7, 1), HebrewCalendar.fromGregorian(LocalDate.of(2024, 10, 3)))
        assertEquals(HDate(5786, 7, 1), HebrewCalendar.fromGregorian(LocalDate.of(2025, 9, 23)))
        assertEquals(HDate(5784, 1, 15), HebrewCalendar.fromGregorian(LocalDate.of(2024, 4, 23)))
    }

    @Test fun gematria() {
        assertEquals("כ״ח", HebrewFormat.gematria(28))
        assertEquals("טו", HebrewFormat.gematria(15).replace("״", ""))
        assertEquals("ט״ו", HebrewFormat.gematria(15))
        assertEquals("ט״ז", HebrewFormat.gematria(16))
        assertEquals("תשפ״ה", HebrewFormat.gematria(5785))
        assertEquals("א׳", HebrewFormat.gematria(1))
        assertEquals("כ״ח בחשוון תשפ״ה", HebrewFormat.format(HDate(5785, 8, 28)))
        assertEquals("ה׳ באדר ב׳ תשפ״ה".replace("תשפ״ה", "תשפ״ד"), HebrewFormat.format(HDate(5784, 13, 5)))
    }

    @Test fun yahrzeitAdarRules() {
        // died in Adar of a regular year (5785) → Adar II in leap year 5787? 5784 is leap (7*5784+1)%19
        val death = HDate(5785, 12, 10)
        assertEquals(true, HebrewCalendar.isLeap(5787))
        assertEquals(HDate(5787, 13, 10), HebrewCalendar.yahrzeit(death, 5787))
        assertEquals(HDate(5786, 12, 10), HebrewCalendar.yahrzeit(death, 5786))
        // died in Adar II → Adar in regular year
        assertEquals(HDate(5786, 12, 7), HebrewCalendar.yahrzeit(HDate(5784, 13, 7), 5786))
        // Adar I 30 in a regular year → Shevat 30
        assertEquals(HDate(5786, 11, 30), HebrewCalendar.yahrzeit(HDate(5784, 12, 30), 5786))
        // Adar I stays in Adar I in leap year
        assertEquals(HDate(5787, 12, 7), HebrewCalendar.yahrzeit(HDate(5784, 12, 7), 5787))
    }

    @Test fun yahrzeitShortMonths() {
        // find a year with short Heshvan and one with short Kislev
        val shortHeshvan = (5780..5800).first { !HebrewCalendar.longHeshvan(it) }
        assertEquals(HDate(shortHeshvan, 8, 29), HebrewCalendar.yahrzeit(HDate(5700, 8, 30), shortHeshvan))
        val shortKislev = (5780..5800).first { HebrewCalendar.shortKislev(it) }
        assertEquals(HDate(shortKislev, 9, 29), HebrewCalendar.yahrzeit(HDate(5700, 9, 30), shortKislev))
    }

    @Test fun nextYahrzeitIsAfterDeathAndNotBeforeFrom() {
        val deathG = LocalDate.of(2020, 3, 1)
        val death = HebrewCalendar.fromGregorian(deathG)
        val first = HebrewCalendar.nextYahrzeit(death, deathG)
        assertEquals(death.year + 1, HebrewCalendar.fromGregorian(first).year)
        val today = LocalDate.of(2026, 11, 28)
        val ny = HebrewCalendar.nextYahrzeit(death, today)
        assertTrue(!ny.isBefore(today) && ny.isBefore(today.plusDays(385)))
        assertEquals(ny, HebrewCalendar.nextYahrzeit(death, ny)) // on the day itself it is still "next"
    }
}

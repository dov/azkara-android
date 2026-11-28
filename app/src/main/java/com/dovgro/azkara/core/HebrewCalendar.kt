package com.dovgro.azkara.core

import java.time.LocalDate

/**
 * Hebrew date. Months are numbered from Nisan: Nisan=1 … Elul=6, Tishri=7, Heshvan=8, Kislev=9, Tevet=10,
 * Shevat=11, Adar=12 (Adar I in a leap year), Adar II=13. The year starts at Tishri.
 */
data class HDate(val year: Int, val month: Int, val day: Int)

/** Pure-Kotlin Hebrew calendar (arithmetic calendar, after Reingold & Dershowitz). */
object HebrewCalendar {
    private const val EPOCH = -1373427L          // R.D. of 1 Tishri, AM 1
    private const val RD_OF_UNIX_EPOCH = 719163L // R.D. of 1970-01-01

    const val NISAN = 1; const val TISHRI = 7; const val HESHVAN = 8; const val KISLEV = 9
    const val TEVET = 10; const val SHEVAT = 11; const val ADAR = 12; const val ADAR_II = 13

    fun isLeap(y: Int) = Math.floorMod(7 * y + 1, 19) < 7
    fun lastMonth(y: Int) = if (isLeap(y)) 13 else 12

    private fun elapsedDays(y: Int): Long {
        val months = Math.floorDiv(235L * y - 234, 19)
        val parts = 12084 + 13753 * months
        val day = 29 * months + Math.floorDiv(parts, 25920)
        return if (Math.floorMod(3 * (day + 1), 7L) < 3) day + 1 else day
    }

    private fun newYear(y: Int): Long {
        val ny0 = elapsedDays(y - 1); val ny1 = elapsedDays(y); val ny2 = elapsedDays(y + 1)
        val delay = when {
            ny2 - ny1 == 356L -> 2
            ny1 - ny0 == 382L -> 1
            else -> 0
        }
        return EPOCH + ny1 + delay
    }

    fun daysInYear(y: Int) = (newYear(y + 1) - newYear(y)).toInt()
    fun longHeshvan(y: Int) = daysInYear(y) % 10 == 5
    fun shortKislev(y: Int) = daysInYear(y) % 10 == 3

    fun daysInMonth(y: Int, m: Int): Int = when {
        m == 2 || m == 4 || m == 6 || m == 10 || m == 13 -> 29
        m == ADAR && !isLeap(y) -> 29
        m == HESHVAN && !longHeshvan(y) -> 29
        m == KISLEV && shortKislev(y) -> 29
        else -> 30
    }

    /** Months of [y] in calendar order, starting with Tishri. */
    fun monthsInOrder(y: Int): List<Int> = (7..lastMonth(y)).toList() + (1..6).toList()

    fun toFixed(d: HDate): Long {
        var r = newYear(d.year) + d.day - 1
        for (m in monthsInOrder(d.year)) {
            if (m == d.month) break
            r += daysInMonth(d.year, m)
        }
        return r
    }

    fun fromFixed(fixed: Long): HDate {
        var y = (Math.floorDiv((fixed - EPOCH) * 98496, 35975351L)).toInt() // approx - 1
        while (newYear(y + 1) <= fixed) y++
        var rem = (fixed - newYear(y)).toInt()
        for (m in monthsInOrder(y)) {
            val dim = daysInMonth(y, m)
            if (rem < dim) return HDate(y, m, rem + 1)
            rem -= dim
        }
        error("unreachable")
    }

    fun fromGregorian(d: LocalDate) = fromFixed(d.toEpochDay() + RD_OF_UNIX_EPOCH)
    fun toGregorian(h: HDate): LocalDate = LocalDate.ofEpochDay(toFixed(h) - RD_OF_UNIX_EPOCH)

    // ------------------------------------------------------------------ yahrzeit

    /**
     * The Hebrew date of the yahrzeit in [year] for a death on [death] (customs as commonly followed):
     *  - Heshvan 30 / Kislev 30 in a year where that month has only 29 days → the 29th;
     *  - Adar in a regular year → Adar II in a leap year (Adar I stays Adar I; in a regular year both → Adar);
     *  - Adar I 30 in a regular year → Shevat 30.
     */
    fun yahrzeit(death: HDate, year: Int): HDate {
        var m = death.month; var d = death.day
        when {
            m == HESHVAN && d == 30 && !longHeshvan(year) -> d = 29
            m == KISLEV && d == 30 && shortKislev(year) -> d = 29
            m == ADAR_II && !isLeap(year) -> m = ADAR
            m == ADAR && !isLeap(death.year) && isLeap(year) -> m = ADAR_II
            m == ADAR && isLeap(death.year) && !isLeap(year) -> {
                if (d == 30) { m = SHEVAT } // Adar I 30 → Shevat 30
            }
        }
        return HDate(year, m, d)
    }

    /** First yahrzeit (Gregorian, daytime date) falling on or after [from]; null if death is not before that. */
    fun nextYahrzeit(death: HDate, from: LocalDate): LocalDate {
        val hy = fromGregorian(from).year
        var y = maxOf(hy, death.year + 1)
        while (true) {
            val g = toGregorian(yahrzeit(death, y))
            if (!g.isBefore(from)) return g
            y++
        }
    }
}

object HebrewFormat {
    private val monthNames = mapOf(
        1 to "ניסן", 2 to "אייר", 3 to "סיוון", 4 to "תמוז", 5 to "אב", 6 to "אלול",
        7 to "תשרי", 8 to "חשוון", 9 to "כסלו", 10 to "טבת", 11 to "שבט", 12 to "אדר", 13 to "אדר ב׳",
    )

    fun monthName(year: Int, month: Int): String = when {
        month == 12 && HebrewCalendar.isLeap(year) -> "אדר א׳"
        else -> monthNames.getValue(month)
    }

    private val units = listOf("", "א", "ב", "ג", "ד", "ה", "ו", "ז", "ח", "ט")
    private val tens = listOf("", "י", "כ", "ל", "מ", "נ", "ס", "ע", "פ", "צ")
    private val hundreds = listOf("", "ק", "ר", "ש", "ת")

    /** Hebrew numeral with geresh / gershayim, e.g. 28 → כ״ח, 5785 → (thousands dropped) תשפ״ה. */
    fun gematria(n0: Int): String {
        var n = n0 % 1000
        val sb = StringBuilder()
        while (n >= 400) { sb.append('ת'); n -= 400 }
        if (n >= 100) { sb.append(hundreds[n / 100]); n %= 100 }
        when (n) {
            15 -> sb.append("טו")
            16 -> sb.append("טז")
            else -> { sb.append(tens[n / 10]); sb.append(units[n % 10]) }
        }
        val s = sb.toString()
        return if (s.length == 1) "$s׳" else s.dropLast(1) + "״" + s.last()
    }

    /** e.g. כ״ח בחשוון תשפ״ה */
    fun format(h: HDate): String =
        "${gematria(h.day)} ב${monthName(h.year, h.month)} ${gematria(h.year)}"
}

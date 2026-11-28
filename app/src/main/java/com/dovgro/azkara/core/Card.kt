package com.dovgro.azkara.core

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * One deceased person. [death] is the Hebrew date (the canonical one, used for the yahrzeit);
 * [gregorian] is the civil date that was entered or derived. [afterSunset] records that the person
 * passed away after nightfall, in which case [death] is one day after [gregorian].
 */
data class Card(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val female: Boolean,
    val death: HDate? = null,
    val gregorian: LocalDate? = null,
    val afterSunset: Boolean = false,
    val hasPhoto: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    /** e.g. אזכרה-כרטיס-פלוני-בן-פלונית.zip (niqqud and punctuation dropped, spaces become dashes). */
    fun shareFileName(): String {
        val base = Search.stripMarks(name.replace('\u05BE', ' '))
            .map { if (it.isLetterOrDigit()) it else ' ' }.joinToString("")
            .trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString("-")
        return "אזכרה-כרטיס-" + base.ifEmpty { id.take(8) } + ".zip"
    }

    fun nextYahrzeit(today: LocalDate): LocalDate? = death?.let { HebrewCalendar.nextYahrzeit(it, today) }

    fun daysToYahrzeit(today: LocalDate): Long? = nextYahrzeit(today)?.let { ChronoUnit.DAYS.between(today, it) }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("name", name); put("female", female)
        death?.let { put("hebrew", JSONArray(listOf(it.year, it.month, it.day))) }
        gregorian?.let { put("gregorian", it.toString()) }
        put("afterSunset", afterSunset); put("hasPhoto", hasPhoto); put("updatedAt", updatedAt)
    }

    companion object {
        fun fromJson(o: JSONObject): Card = Card(
            id = o.getString("id"),
            name = o.getString("name"),
            female = o.optBoolean("female"),
            death = o.optJSONArray("hebrew")?.let { HDate(it.getInt(0), it.getInt(1), it.getInt(2)) },
            gregorian = o.optString("gregorian").takeIf { it.isNotEmpty() }?.let { LocalDate.parse(it) },
            afterSunset = o.optBoolean("afterSunset"),
            hasPhoto = o.optBoolean("hasPhoto"),
            updatedAt = o.optLong("updatedAt"),
        )

        fun listToJson(cards: List<Card>): String =
            JSONObject().put("version", 1).put("cards", JSONArray(cards.map { it.toJson() })).toString(1)

        fun listFromJson(json: String): List<Card> {
            val arr = JSONObject(json).getJSONArray("cards")
            return (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
        }

        fun isValidId(id: String) = id.matches(Regex("[A-Za-z0-9-]{1,64}"))
    }
}

/** Death-date entry helpers shared by the editor and tests. */
object DeathDates {
    /** Hebrew date for a death on civil date [d]; after nightfall the Hebrew day is the next one. */
    fun hebrewFor(d: LocalDate, afterSunset: Boolean): HDate =
        HebrewCalendar.fromGregorian(if (afterSunset) d.plusDays(1) else d)

    fun isValid(h: HDate): Boolean =
        h.month in 1..HebrewCalendar.lastMonth(h.year) && h.day in 1..HebrewCalendar.daysInMonth(h.year, h.month)
}

/** Merge rule for imports: new ids are added, existing ones are replaced only by a newer copy. */
object Merge {
    data class Result(val cards: List<Card>, val added: List<Card>, val updated: List<Card>, val skipped: Int)

    fun merge(existing: List<Card>, incoming: List<Card>): Result {
        val map = LinkedHashMap(existing.associateBy { it.id })
        val added = ArrayList<Card>(); val updated = ArrayList<Card>(); var skipped = 0
        for (c in incoming) {
            val cur = map[c.id]
            when {
                cur == null -> { map[c.id] = c; added += c }
                c.updatedAt > cur.updatedAt -> { map[c.id] = c; updated += c }
                else -> skipped++
            }
        }
        return Result(map.values.toList(), added, updated, skipped)
    }
}

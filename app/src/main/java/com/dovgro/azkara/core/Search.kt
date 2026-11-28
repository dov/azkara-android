package com.dovgro.azkara.core

/** Name matching that ignores niqqud, final-letter forms, quotes and case. */
object Search {
    private val finals = mapOf('ך' to 'כ', 'ם' to 'מ', 'ן' to 'נ', 'ף' to 'פ', 'ץ' to 'צ')

    /** [s] without niqqud / cantillation marks. */
    fun stripMarks(s: String): String = s.filter { it !in '\u0591'..'\u05C7' && it != '\u200D' }

    fun normalize(s: String): String = buildString {
        for (c in s) when {
            c in '\u0591'..'\u05C7' || c == '\u200D' || c == '"' || c == '\'' || c == '״' || c == '׳' -> {}
            else -> append(finals[c] ?: c.lowercaseChar())
        }
    }.trim()

    /** True when every word of [query] occurs in [name]. An empty query matches everything. */
    fun matches(name: String, query: String): Boolean {
        val n = normalize(name)
        return normalize(query).split(Regex("\\s+")).filter { it.isNotEmpty() }.all { n.contains(it) }
    }
}

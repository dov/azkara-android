package com.dovgro.azkara.core

import org.json.JSONObject

/** Psalm 119 split into its 22 alphabetical stanzas (8 verses each), keyed by the Hebrew letter. */
class Psalm119(val stanzas: Map<Char, String>) {
    companion object {
        fun fromJson(json: String): Psalm119 {
            val st = JSONObject(json).getJSONObject("stanzas")
            val map = HashMap<Char, String>()
            for (k in st.keys()) map[k[0]] = st.getString(k)
            return Psalm119(map)
        }
    }
}

object Acrostic {
    private val finals = mapOf('ך' to 'כ', 'ם' to 'מ', 'ן' to 'נ', 'ף' to 'פ', 'ץ' to 'צ')

    private fun isHebrewLetter(c: Char) = c in 'א'..'ת'
    /** Niqqud, cantillation, dots, ZWJ… that belong to the preceding letter. */
    private fun isMark(c: Char) = c in '֑'..'ׇ' || c == '‍'

    /** Letters of [name], with final forms normalised; everything that is not a Hebrew letter is skipped. */
    fun letters(name: String): List<Char> =
        name.filter { isHebrewLetter(it) }.map { finals[it] ?: it }

    /** The paragraphs of the acrostic block for [name]: one Psalm 119 stanza per letter with a drop-cap. */
    fun paragraphs(name: String, psalm: Psalm119): List<Paragraph> =
        letters(name).mapNotNull { letter ->
            val stanza = psalm.stanzas[letter] ?: return@mapNotNull null
            // drop-cap = first base letter plus all its vowel/dot marks
            var i = 1
            while (i < stanza.length && isMark(stanza[i])) i++
            Paragraph(
                listOf(
                    Run(stanza.substring(0, i), Face.Frank, bold = true, scale = 1.44f),
                    Run(stanza.substring(i), Face.Frank),
                )
            )
        }
}

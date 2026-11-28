package com.dovgro.azkara.core

/** Font families used by the prayer texts. */
enum class Face { Frank, Aharoni }

/** A run of text with uniform styling. [scale] is relative to the base font size (null = 1). */
data class Run(
    val text: String,
    val face: Face = Face.Frank,
    val bold: Boolean = false,
    val scale: Float? = null,
)

enum class Kind { Title, Heading, Body }

data class Paragraph(val runs: List<Run>, val kind: Kind = Kind.Body) {
    val plainText: String get() = runs.joinToString("") { it.text }
}

/**
 * Parser for the small subset of Pango markup used by the family's prayer files:
 * `<span face= weight= size=>`, `<b>`, `<i>` (nesting allowed). One input line becomes one [Paragraph].
 */
object Markup {
    private data class Style(val face: Face?, val bold: Boolean?, val scale: Float?)

    private val tagRe = Regex("<(/?)(span|b|i)([^>]*)>")
    private val attrRe = Regex("""(\w+)\s*=\s*"([^"]*)"""")

    private val sizes = mapOf(
        "xx-small" to 0.58f, "x-small" to 0.69f, "small" to 0.83f, "medium" to 1f,
        "large" to 1.2f, "x-large" to 1.44f, "xx-large" to 1.73f,
    )

    fun parseLine(line: String): Paragraph {
        val stack = ArrayList<Style>()
        stack.add(Style(null, null, null))
        val runs = ArrayList<Run>()
        var pos = 0

        fun emit(text: String) {
            if (text.isEmpty()) return
            val face = stack.asReversed().firstNotNullOfOrNull { it.face } ?: Face.Frank
            val bold = stack.asReversed().firstNotNullOfOrNull { it.bold } ?: false
            val scale = stack.asReversed().firstNotNullOfOrNull { it.scale }
            runs.add(Run(text, face, bold, scale))
        }

        for (m in tagRe.findAll(line)) {
            emit(line.substring(pos, m.range.first))
            pos = m.range.last + 1
            val closing = m.groupValues[1] == "/"
            val tag = m.groupValues[2]
            if (closing) {
                if (stack.size > 1) stack.removeAt(stack.size - 1)
                continue
            }
            when (tag) {
                "b" -> stack.add(Style(null, true, null))
                "i" -> stack.add(Style(null, null, null))
                else -> {
                    var face: Face? = null
                    var bold: Boolean? = null
                    var scale: Float? = null
                    for (a in attrRe.findAll(m.groupValues[3])) {
                        val v = a.groupValues[2]
                        when (a.groupValues[1]) {
                            "face", "font_family", "font" ->
                                face = if (v.contains("Aharoni", ignoreCase = true)) Face.Aharoni else Face.Frank
                            "weight", "font_weight" -> bold = v.equals("bold", true) || v == "700"
                            "size", "font_size" -> scale = sizes[v] // numeric sizes (pango units) are ignored
                        }
                    }
                    stack.add(Style(face, bold, scale))
                }
            }
        }
        emit(line.substring(pos))

        val first = runs.firstOrNull()
        val kind = when {
            first != null && first.face == Face.Aharoni && runs.all { it.face == Face.Aharoni } ->
                if ((first.scale ?: 1f) >= 1.15f) Kind.Title else Kind.Heading
            else -> Kind.Body
        }
        return Paragraph(runs, kind)
    }
}

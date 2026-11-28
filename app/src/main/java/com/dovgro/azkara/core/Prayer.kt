package com.dovgro.azkara.core

/** Builds the prayer for one deceased person from a template (see tools/build_texts.py). */
object Prayer {
    const val NAME = "{name}"
    const val ACROSTIC_NAME = "{acrostic:name}"
    const val ACROSTIC_NESHAMA = "{acrostic:neshama}"

    fun build(template: String, name: String, psalm: Psalm119): List<Paragraph> {
        val out = ArrayList<Paragraph>()
        for (line in template.lines()) {
            val t = line.trim()
            if (t.isEmpty()) continue
            when (t) {
                ACROSTIC_NAME -> out += Acrostic.paragraphs(name, psalm)
                ACROSTIC_NESHAMA -> out += Acrostic.paragraphs("נשמה", psalm)
                else -> {
                    val p = Markup.parseLine(line)
                    out += p.copy(runs = p.runs.map { it.copy(text = it.text.replace(NAME, name)) })
                }
            }
        }
        return out
    }
}

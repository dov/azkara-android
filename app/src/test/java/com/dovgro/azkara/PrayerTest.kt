package com.dovgro.azkara

import com.dovgro.azkara.core.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class PrayerTest {
    private fun asset(n: String) = File("src/main/assets/$n").readText()
    private fun fixture(n: String) = javaClass.classLoader!!.getResource(n)!!.readText()
    private val psalm = Psalm119.fromJson(asset("psalm119.json"))
    private fun strip(s: String) = s.replace(Regex("<[^>]*>"), "")
    private fun nospace(s: String) = s.filter { !it.isWhitespace() }

    @Test fun lettersNormalizeFinalsAndSkipNonHebrew() {
        assertEquals("פלוניבנפלונית".toList(), Acrostic.letters("פלוני בן פלונית"))
        assertEquals("מכנפצ".toList(), Acrostic.letters("םךןףץ"))
        assertEquals("אלה".toList(), Acrostic.letters("אֵלָה ג׳ו".take(5)))
        assertEquals("גו".toList(), Acrostic.letters("ג'ו"))
    }

    @Test fun twentyTwoStanzasWithEightVerses() {
        assertEquals(22, psalm.stanzas.size)
        for ((k, v) in psalm.stanzas) {
            assertTrue("verses in $k", v.count { it == '׃' } >= 8 && v.endsWith('׃'))
            assertTrue(v.startsWith(k.toString()) || k in "כמנפצ")
        }
    }

    /** The נשמה acrostic must reproduce, word for word, the block in both printed booklets. */
    @Test fun neshamaMatchesOriginalBooklets() {
        for (f in listOf("male-sample.mu", "female-sample.mu")) {
            val lines = fixture(f).lines()
            val h = lines.indexOfFirst { strip(it).contains("אתיות נשמה") && !strip(it).contains("משנה") }
            val block = lines.drop(h + 1).filter { it.isNotBlank() }.take(4).map { nospace(strip(it)) }
            val mine = Acrostic.paragraphs("נשמה", psalm).map { nospace(it.plainText) }
            assertEquals(f, block, mine)
        }
    }

    @Test fun dropCapKeepsNiqqud() {
        val p = Acrostic.paragraphs("שה", psalm)
        val cap = p[0].runs[0].text
        assertEquals('ש', cap[0]); assertTrue(cap.contains('\u05C2')); assertTrue(cap.contains('\u05B8'))
        assertEquals(1.44f, p[0].runs[0].scale)
        assertEquals("ה", p[1].runs[0].text.take(1))
    }

    @Test fun templatesBuildForBothGenders() {
        for ((t, word) in listOf("prayer_male.mu" to "הנפטר", "prayer_female.mu" to "הנפטרת")) {
            val ps = Prayer.build(asset(t), "פלוני בן אלמונית", psalm)
            val all = ps.joinToString("\n") { it.plainText }
            assertFalse(all.contains("{"))
            assertTrue(all.contains("לעלוי נשמת $word פלוני בן אלמונית"))
            assertEquals(Kind.Title, ps[0].kind)
            assertEquals(Face.Aharoni, ps[0].runs[0].face)
            // 8 name letters (פ ל ו נ י ב נ ... ) + 4 נשמה
            val dropcaps = ps.count { it.runs.size == 2 && it.runs[0].scale == 1.44f }
            assertTrue(dropcaps >= 4 + Acrostic.letters("פלוני בן אלמונית").size)
        }
    }

    @Test fun markupNestingAndSizes() {
        val p = Markup.parseLine("""<span face="Frank Ruehl CLM" size="17600">a<span face="Aharoni" weight="Bold" size="small">b</span>c<b>d</b></span>""")
        assertEquals(listOf("a", "b", "c", "d"), p.runs.map { it.text })
        assertEquals(Face.Aharoni, p.runs[1].face)
        assertTrue(p.runs[1].bold)
        assertEquals(0.83f, p.runs[1].scale)
        assertNull(p.runs[0].scale)
        assertTrue(p.runs[3].bold)
    }
}

package com.dovgro.azkara

import com.dovgro.azkara.core.Search
import org.junit.Assert.*
import org.junit.Test

class SearchTest {
    @Test fun ignoresNiqqudAndFinals() {
        assertTrue(Search.matches("פְּלוֹנִי בֶּן פְּלוֹנִית", "פלוני"))
        assertTrue(Search.matches("פלוני בן פלונית", "פְּלוֹנִי"))
        assertTrue(Search.matches("אברהם", "אברהם"))
        assertTrue(Search.matches("אברהמ", "אברהם"))   // final mem vs mem
        assertTrue(Search.matches("פלוני בן פלונית", "פלונית פלוני")) // every word, any order
        assertFalse(Search.matches("אלה בת אלמוני", "פלוני"))
        assertTrue(Search.matches("אלה", ""))
    }
}

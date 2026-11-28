package com.dovgro.azkara

import com.dovgro.azkara.core.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class CardTest {
    private val c = Card(id = "a-1", name = "פלוני בן פלונית", female = false, death = HDate(5785, 8, 28),
        gregorian = LocalDate.of(2024, 11, 29), afterSunset = true, hasPhoto = true, updatedAt = 5)

    @Test fun jsonRoundTrip() = assertEquals(listOf(c), Card.listFromJson(Card.listToJson(listOf(c))))

    @Test fun mergeAddsNewAndOnlyReplacesWithNewer() {
        val older = c.copy(name = "old", updatedAt = 1); val newer = c.copy(name = "new", updatedAt = 9)
        assertEquals(1, Merge.merge(emptyList(), listOf(c)).added.size)
        assertEquals("new", Merge.merge(listOf(c), listOf(newer)).cards.single().name)
        assertEquals(1, Merge.merge(listOf(c), listOf(older)).skipped)
        assertEquals("פלוני בן פלונית", Merge.merge(listOf(c), listOf(older)).cards.single().name)
    }

    @Test fun idValidationBlocksPathTricks() {
        assertTrue(Card.isValidId("3f2a-9c"))
        assertFalse(Card.isValidId("../x")); assertFalse(Card.isValidId(""))
    }

    @Test fun shareFileName() {
        assertEquals("אזכרה-כרטיס-פלוני-בן-פלונית.zip", c.shareFileName())
        assertEquals("אזכרה-כרטיס-פלוני-בן-פלונית.zip", c.copy(name = " פְּלוֹנִי  בֶּן־פְּלוֹנִית\"/ ").shareFileName())
        assertEquals("אזכרה-כרטיס-a-1.zip", c.copy(name = "?!").shareFileName())
    }
}

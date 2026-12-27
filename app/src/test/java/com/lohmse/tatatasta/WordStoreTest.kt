package com.lohmse.tatatasta

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WordStoreTest {

    private lateinit var store: WordStore

    @Before
    fun setup() {
        store = WordStore(ApplicationProvider.getApplicationContext())
    }

    @Test
    fun addWord_learnsAndRanksByFrequency() {
        store.addWord("Hallo")
        store.addWord("Hallo")
        store.addWord("Halle")
        val suggestions = store.suggestions("hal", 5)
        assertEquals("hallo", suggestions.first())
        assertTrue(suggestions.contains("halle"))
    }

    @Test
    fun addWord_ignoresShortAndNonLetters() {
        store.addWord("a")
        store.addWord("123")
        store.addWord(" ")
        assertTrue(store.suggestions("a", 5).isEmpty())
        assertTrue(store.suggestions("1", 5).isEmpty())
    }

    @Test
    fun bigrams_learnContextTransitions() {
        store.addWord("ich")
        store.addWord("gehe")
        store.addWord("gehe")
        store.addWord("essen")
        assertEquals(listOf("gehe"), store.contextSuggestions("ich", 5))
    }

    @Test
    fun resetContext_clearsLastWord() {
        store.addWord("ich")
        store.addWord("gehe")
        store.resetContext()
        store.addWord("essen")
        assertTrue(store.contextSuggestions("ich", 5).isNotEmpty())
        assertTrue(store.contextSuggestions("gehe", 5).isEmpty())
    }

    @Test
    fun compoundSuggestions_buildsCompoundsFromComponents() {
        repeat(3) { store.addWord("kühl") }
        repeat(3) { store.addWord("schrank") }
        val suggestions = store.compoundSuggestions("kühls", 5)
        assertTrue("erwartet: kühlschrank in $suggestions", suggestions.contains("kühlschrank"))
    }

    @Test
    fun compoundSuggestions_respectsFugenS() {
        repeat(3) { store.addWord("schiff") }
        repeat(3) { store.addWord("fahrt") }
        val suggestions = store.compoundSuggestions("schifff", 5)
        assertTrue("erwartet: schifffahrt in $suggestions", suggestions.contains("schifffahrt"))
    }

    @Test
    fun compoundSuggestions_ignoresShortPrefixes() {
        repeat(3) { store.addWord("ab") }
        repeat(3) { store.addWord("cd") }
        assertTrue(store.compoundSuggestions("ab", 5).isEmpty())
    }

    @Test
    fun tapOffset_requiresMinTaps() {
        repeat(4) { store.recordTap(113, 5f, -2f) }
        assertNull(store.tapOffset(113))
        store.recordTap(113, 5f, -2f)
        val offset = store.tapOffset(113)
        assertNotNull(offset)
        assertEquals(5f, offset!!.first, 0.001f)
        assertEquals(-2f, offset.second, 0.001f)
    }
}

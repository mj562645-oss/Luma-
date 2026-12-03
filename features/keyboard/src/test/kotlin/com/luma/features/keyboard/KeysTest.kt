package com.luma.features.keyboard

import com.luma.features.keyboard.model.EnterAction
import com.luma.features.keyboard.model.KeyLayouts
import org.junit.Assert.assertEquals
import org.junit.Test

class KeysTest {

    @Test
    fun `enter action maps from ime action codes`() {
        assertEquals(EnterAction.DONE, EnterAction.fromImeAction(6))
        assertEquals(EnterAction.GO, EnterAction.fromImeAction(2))
        assertEquals(EnterAction.NEXT, EnterAction.fromImeAction(5))
        assertEquals(EnterAction.SEARCH, EnterAction.fromImeAction(3))
        assertEquals(EnterAction.SEND, EnterAction.fromImeAction(4))
        assertEquals(EnterAction.NEWLINE, EnterAction.fromImeAction(0))
        assertEquals(EnterAction.NEWLINE, EnterAction.fromImeAction(99))
    }

    @Test
    fun `letters and symbols have four rows each`() {
        assertEquals(4, KeyLayouts.letters().size)
        assertEquals(4, KeyLayouts.symbols().size)
        assertEquals(4, KeyLayouts.emoji.size)
        assertEquals(10, KeyLayouts.letters()[0].size)
    }
}

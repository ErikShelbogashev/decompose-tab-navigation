package ru.erxxshll6y.lib.component

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NavigationStateTest {
    private fun state(vararg tabs: String, selected: Int?) = NavigationState(tabs.toList(), selected)

    @Test
    fun selectIgnoresOutOfBounds() {
        assertEquals(state("a", "b", selected = 0), state("a", "b", selected = 0).select(2))
        assertEquals(state("a", "b", selected = 1), state("a", "b", selected = 0).select(1))
    }

    @Test
    fun closeBeforeSelectedKeepsSameTabSelected() {
        assertEquals(state("b", "c", selected = 1), state("a", "b", "c", selected = 2).close(0))
    }

    @Test
    fun closeSelectedPicksNeighbour() {
        assertEquals(state("a", "c", selected = 1), state("a", "b", "c", selected = 1).close(1))
        assertEquals(state("a", "b", selected = 1), state("a", "b", "c", selected = 2).close(2))
    }

    @Test
    fun closeLastTabClearsSelection() {
        assertNull(state("a", selected = 0).close(0).index)
    }

    @Test
    fun boundsAreCheckedAgainstCurrentState() {
        // Было 3 вкладки, одну закрыли: индекс 2 больше не валиден.
        val afterClose = state("a", "b", "c", selected = 0).close(0)
        assertEquals(afterClose, afterClose.close(2))
        assertEquals(afterClose, afterClose.move(0, 2))
    }

    @Test
    fun moveKeepsSelectionOnSameTab() {
        assertEquals(state("b", "c", "a", selected = 2), state("a", "b", "c", selected = 0).move(0, 2))
        assertEquals(state("b", "a", "c", selected = 0), state("a", "b", "c", selected = 1).move(0, 1))
        assertEquals(state("c", "a", "b", selected = 2), state("a", "b", "c", selected = 1).move(2, 0))
        assertEquals(state("b", "a", "c", selected = 2), state("a", "b", "c", selected = 2).move(0, 1))
    }
}

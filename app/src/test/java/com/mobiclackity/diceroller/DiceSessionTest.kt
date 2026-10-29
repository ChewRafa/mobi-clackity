package com.mobiclackity.diceroller

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class DiceSessionTest {

    @Test
    fun incrementStopsAtMax() {
        val session = DiceSession(Random(1))
        repeat(MAX_DICE_PER_TYPE + 5) { session.increment(DieType.D6) }
        assertEquals(MAX_DICE_PER_TYPE, session.state.value.quantities[DieType.D6])
    }

    @Test
    fun decrementFloorsAtZero() {
        val session = DiceSession(Random(1))
        session.decrement(DieType.D6)
        assertEquals(0, session.state.value.quantities[DieType.D6])
        session.increment(DieType.D6)
        session.decrement(DieType.D6)
        assertEquals(0, session.state.value.quantities[DieType.D6])
    }

    @Test
    fun rollWithNoDiceDoesNothing() {
        val session = DiceSession(Random(1))
        assertNull(session.beginRoll())
        assertTrue(session.state.value.history.isEmpty())
        assertFalse(session.state.value.isRolling)
    }

    @Test
    fun finishRollRecordsFormulaIncludingModifier() {
        val session = DiceSession(Random(1), now = { 42L })
        session.increment(DieType.D6)
        session.increment(DieType.D6)
        session.increment(DieType.D20)
        repeat(3) { session.incrementModifier() }

        val pending = session.beginRoll()
        assertNotNull(pending)
        pending!!
        assertTrue(session.state.value.isRolling)
        assertEquals(pending.total, session.state.value.total)

        val settled = session.finishRoll(pending.token)
        assertNotNull(settled)
        val entry = session.state.value.history.single()
        assertEquals("2D6 + 1D20 + 3", entry.formula)
        assertEquals(42L, entry.timestamp)
        assertEquals(pending.total, entry.total)
        val diceSum = entry.results.values.flatten().sum()
        assertEquals(diceSum + 3, entry.total)
        assertFalse(session.state.value.isRolling)
    }

    @Test
    fun formulaOmitsZeroModifierAndKeepsTheSignOfAPenalty() {
        assertEquals("1D4", formatRollFormula(mapOf(DieType.D4 to listOf(3)), 0))
        assertEquals("1D4 + 2", formatRollFormula(mapOf(DieType.D4 to listOf(3)), 2))
        assertEquals("1D4 - 2", formatRollFormula(mapOf(DieType.D4 to listOf(3)), -2))
    }

    @Test
    fun clearDuringRollDropsTheResult() {
        val session = DiceSession(Random(1))
        session.increment(DieType.D20)
        val pending = session.beginRoll()!!
        session.clear()
        assertNull(session.finishRoll(pending.token))
        assertTrue(session.state.value.history.isEmpty())
        assertEquals(0, session.state.value.quantities[DieType.D20])
        assertEquals(0, session.state.value.modifier)
        assertFalse(session.state.value.isRolling)
    }

    @Test
    fun secondRollWhileRollingIsIgnored() {
        val session = DiceSession(Random(1))
        session.increment(DieType.D8)
        val first = session.beginRoll()!!
        assertNull(session.beginRoll())
        session.finishRoll(first.token)
        assertEquals(1, session.state.value.history.size)
    }

    @Test
    fun clearKeepsEarlierHistory() {
        val session = DiceSession(Random(2), now = { 1L })
        session.increment(DieType.D2)
        val pending = session.beginRoll()!!
        session.finishRoll(pending.token)
        session.clear()
        assertEquals(1, session.state.value.history.size)
        assertEquals(0, session.state.value.modifier)
        assertEquals(0, session.state.value.total)
    }

    @Test
    fun naturalTwentyAndNaturalOneAreReportedForD20Only() {
        val crit = DiceSession(ConstantIntRandom(38))
        crit.increment(DieType.D20)
        val critRoll = crit.beginRoll()!!
        assertEquals(20, critRoll.results.getValue(DieType.D20).single())
        val critSettled = crit.finishRoll(critRoll.token)!!
        assertTrue(critSettled.hasNatural20)
        assertFalse(critSettled.hasNatural1)

        val fumble = DiceSession(ConstantIntRandom(0))
        fumble.increment(DieType.D20)
        fumble.increment(DieType.D6)
        val fumbleRoll = fumble.beginRoll()!!
        assertEquals(1, fumbleRoll.results.getValue(DieType.D20).single())
        assertEquals(1, fumbleRoll.results.getValue(DieType.D6).single())
        val fumbleSettled = fumble.finishRoll(fumbleRoll.token)!!
        assertFalse(fumbleSettled.hasNatural20)
        assertTrue(fumbleSettled.hasNatural1)
    }
}

/** Returns a fixed [nextInt] so [Random.nextInt] with a range is deterministic. */
private class ConstantIntRandom(private val raw: Int) : Random() {
    override fun nextBits(bitCount: Int): Int = raw
    override fun nextInt(): Int = raw
}

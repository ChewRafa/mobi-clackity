package com.mobiclackity.diceroller

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.abs
import kotlin.random.Random

/** How long the roll animation and the history write stay in step. */
const val ROLL_ANIMATION_MILLIS = 800

/** Upper bound for a single die type so a quantity cannot grow without limit. */
const val MAX_DICE_PER_TYPE = 20

/**
 * A roll that has been generated and is waiting out the animation window.
 * [token] is invalidated by [DiceSession.clear] so a cancelled roll is not recorded.
 */
data class PendingRoll(
    val token: Int,
    val dieCount: Int,
    val results: Map<DieType, List<Int>>,
    val modifier: Int,
    val total: Int
)

/** Outcome of a roll that was allowed to finish, used to choose follow-up sounds. */
data class SettledRoll(
    val hasNatural20: Boolean,
    val hasNatural1: Boolean
)

/**
 * Dice selection, roll totals, and history.
 *
 * Sound and the animation delay live in [DiceViewModel]. This type only decides
 * whether a roll is still the active one when the delay ends.
 */
class DiceSession(
    private val random: Random = Random.Default,
    private val now: () -> Long = { System.currentTimeMillis() }
) {
    private val _state = MutableStateFlow(DiceUiState())
    val state: StateFlow<DiceUiState> = _state.asStateFlow()

    private var activeToken = 0
    private var pending: PendingRoll? = null

    fun increment(type: DieType) {
        _state.update { current ->
            val currentQ = current.quantities[type] ?: 0
            if (currentQ >= MAX_DICE_PER_TYPE) current
            else current.copy(quantities = current.quantities + (type to currentQ + 1))
        }
    }

    fun decrement(type: DieType) {
        _state.update { current ->
            val currentQ = current.quantities[type] ?: 0
            if (currentQ <= 0) current
            else current.copy(quantities = current.quantities + (type to currentQ - 1))
        }
    }

    fun incrementModifier() {
        _state.update { current -> current.copy(modifier = current.modifier + 1) }
    }

    fun decrementModifier() {
        _state.update { current -> current.copy(modifier = current.modifier - 1) }
    }

    /**
     * Generates the final faces immediately and marks the session as rolling.
     * Returns null when nothing is selected or a roll is already in progress.
     */
    fun beginRoll(): PendingRoll? {
        val current = _state.value
        if (current.isRolling) return null
        val activeDice = current.quantities.filter { it.value > 0 }
        if (activeDice.isEmpty()) return null

        val results = activeDice.mapValues { (type, count) ->
            List(count) { random.nextInt(1, type.sides + 1) }
        }
        val total = results.values.flatten().sum() + current.modifier
        activeToken += 1
        val pendingRoll = PendingRoll(
            token = activeToken,
            dieCount = activeDice.values.sum(),
            results = results,
            modifier = current.modifier,
            total = total
        )
        pending = pendingRoll
        _state.update {
            it.copy(
                isRolling = true,
                currentResults = results,
                total = total
            )
        }
        return pendingRoll
    }

    /**
     * Records [token] if it is still the active roll. A cleared or superseded
     * roll returns null and leaves history unchanged.
     */
    fun finishRoll(token: Int): SettledRoll? {
        val pendingRoll = pending
        if (pendingRoll == null || pendingRoll.token != token || token != activeToken) return null
        if (!_state.value.isRolling) return null

        val entry = RollEntry(
            formula = formatRollFormula(pendingRoll.results, pendingRoll.modifier),
            results = pendingRoll.results,
            modifier = pendingRoll.modifier,
            total = pendingRoll.total,
            timestamp = now()
        )
        pending = null
        _state.update { current ->
            current.copy(
                isRolling = false,
                history = listOf(entry) + current.history
            )
        }
        val d20Results = pendingRoll.results[DieType.D20].orEmpty()
        return SettledRoll(
            hasNatural20 = d20Results.any { it == 20 },
            hasNatural1 = d20Results.any { it == 1 }
        )
    }

    fun clear() {
        activeToken += 1
        pending = null
        _state.update { current ->
            current.copy(
                quantities = DieType.entries.associateWith { 0 },
                modifier = 0,
                currentResults = emptyMap(),
                total = 0,
                isRolling = false
            )
        }
    }
}

/** Compact formula such as "2D6 + 1D20 + 3". */
fun formatRollFormula(results: Map<DieType, List<Int>>, modifier: Int): String {
    val diceFormula = results.filter { it.value.isNotEmpty() }
        .entries
        .joinToString(" + ") { (type, values) -> "${values.size}${type.label}" }
    return if (modifier == 0) {
        diceFormula
    } else {
        val sign = if (modifier > 0) "+" else "-"
        "$diceFormula $sign ${abs(modifier)}"
    }
}

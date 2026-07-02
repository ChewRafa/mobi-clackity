package com.mobiclackity.diceroller

import android.app.Application
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * Standard D&D dice types used in the application.
 * Each enum value defines its side count and display label.
 */
enum class DieType(val sides: Int, val label: String) {
    D2(2, "D2"),
    D4(4, "D4"),
    D6(6, "D6"),
    D8(8, "D8"),
    D10(10, "D10"),
    D12(12, "D12"),
    D20(20, "D20"),
    D100(100, "D100")
}

/**
 * Represents the complete UI state for the dice roller screen.
 *
 * @property quantities     Current count of each die type selected by the user.
 * @property isRolling      True while the roll animation is active (≈800ms).
 * @property currentResults Final random values generated for the current roll.
 * @property total          Sum of all individual die values in the current roll.
 * @property history        Chronological list of past roll entries (newest first).
 */
data class DiceUiState(
    val quantities: Map<DieType, Int> = DieType.entries.associateWith { 0 },
    val modifier: Int = 0,
    val isRolling: Boolean = false,
    val currentResults: Map<DieType, List<Int>> = emptyMap(),
    val total: Int = 0,
    val history: List<RollEntry> = emptyList()
)

/**
 * A single entry in the roll history log.
 *
 * @property formula     Human-readable formula, e.g. "2d6 + 1d20".
 * @property breakdowns  Individual die results, e.g. "D6: [4, 2] | D20: [17]".
 * @property total       Grand total sum of all dice in this roll.
 * @property timestamp   Millis since epoch for ordering purposes.
 */
data class RollEntry(
    val formula: String,
    val breakdowns: String,
    val results: Map<DieType, List<Int>>,
    val modifier: Int,
    val total: Int,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * ViewModel managing dice selection, rolling logic, animation state, and history.
 *
 * Public API:
 *  - [state]       — Observable [StateFlow] emitting [DiceUiState].
 *  - [increment]   — Increase quantity for a die type by 1.
 *  - [roll]        — Roll all currently selected dice with an 800ms animation window.
 *  - [clear]       — Reset all quantities to zero and clear current results.
 */
class DiceViewModel(application: Application) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(DiceUiState())
    val state: StateFlow<DiceUiState> = _state.asStateFlow()

    private val soundPool: SoundPool
    private var dieSoundId = 0
    private var diceSoundId = 0
    private var criticalHitSoundId = 0
    private var quackSoundId = 0

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        soundPool = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(attrs)
            .build()
        dieSoundId = soundPool.load(application, R.raw.die_roll, 1)
        diceSoundId = soundPool.load(application, R.raw.dice_roll, 1)
        criticalHitSoundId = soundPool.load(application, R.raw.critical_hit, 1)
        quackSoundId = soundPool.load(application, R.raw.quack, 1)
    }

    override fun onCleared() {
        super.onCleared()
        soundPool.release()
    }

    // -----------------------------------------------------------------------
    //  Quantity mutations
    // -----------------------------------------------------------------------

    fun increment(type: DieType) {
        _state.update { current ->
            val currentQ = current.quantities[type] ?: 0
            current.copy(
                quantities = current.quantities + (type to currentQ + 1)
            )
        }
    }

    fun incrementModifier() {
        _state.update { current ->
            current.copy(modifier = current.modifier + 1)
        }
    }

    fun decrementModifier() {
        _state.update { current ->
            current.copy(modifier = current.modifier - 1)
        }
    }

    // -----------------------------------------------------------------------
    //  Roll action
    // -----------------------------------------------------------------------

    /**
     * Rolls all active dice (quantity > 0).
     *
     * 1. Generates the final random results immediately.
     * 2. Sets [isRolling] to true so the UI can drive the animation.
     * 3. After an 800 ms delay (matching the animation duration),
     *    finalises the state and appends the [RollEntry] to history.
     *
     * The animation itself is handled entirely in the Compose layer
     * (see [DiceRollerScreen]) — the ViewModel only acts as the
     * source-of-truth for timing.
     */
    fun roll() {
        val currentState = _state.value
        val activeDice = currentState.quantities.filter { it.value > 0 }
        if (activeDice.isEmpty()) return

        val totalDieCount = activeDice.values.sum()
        val soundId = if (totalDieCount == 1) dieSoundId else diceSoundId
        if (soundId != 0) {
            soundPool.play(soundId, 1f, 1f, 1, 0, 1f)
        }

        // Pre-compute every die value so final results are deterministic
        // before the animation even starts.
        val results = activeDice.mapValues { (type, count) ->
            List(count) { Random.nextInt(1, type.sides + 1) }
        }

        val diceTotal = results.values.flatten().sum()
        val total = diceTotal + currentState.modifier

        // Emit rolling state — UI will observe this and start the animation.
        _state.update { current ->
            current.copy(
                isRolling = true,
                currentResults = results,
                total = total
            )
        }

        // After the animation window elapses, settle on final values and
        // persist to history.
        viewModelScope.launch {
            delay(800L)

            val d20Results = results[DieType.D20]
            if (d20Results != null) {
                if (d20Results.any { it == 20 }) {
                    soundPool.play(criticalHitSoundId, 1f, 1f, 1, 0, 1f)
                }
                if (d20Results.any { it == 1 }) {
                    soundPool.play(quackSoundId, 1f, 1f, 1, 0, 1f)
                }
            }

            _state.update { current ->
                val entry = RollEntry(
                    formula = buildFormula(results, currentState.modifier),
                    breakdowns = buildBreakdowns(results),
                    results = results,
                    modifier = currentState.modifier,
                    total = total
                )
                current.copy(
                    isRolling = false,
                    history = listOf(entry) + current.history
                )
            }
        }
    }

    // -----------------------------------------------------------------------
    //  Clear action
    // -----------------------------------------------------------------------

    fun clear() {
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

    // -----------------------------------------------------------------------
    //  Formatting helpers
    // -----------------------------------------------------------------------

    private fun buildFormula(results: Map<DieType, List<Int>>, modifier: Int): String {
        val diceFormula = results.filter { it.value.isNotEmpty() }
            .map { (type, values) -> "${values.size}${type.label}" }
            .joinToString(" + ")
        return if (modifier != 0) {
            "$diceFormula ${if (modifier > 0) "+" else ""}$modifier"
        } else diceFormula
    }

    private fun buildBreakdowns(results: Map<DieType, List<Int>>): String =
        results.filter { it.value.isNotEmpty() }
            .map { (type, values) -> "${type.label}: [${values.joinToString(", ")}]" }
            .joinToString(" | ")
}

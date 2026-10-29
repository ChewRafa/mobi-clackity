package com.mobiclackity.diceroller

import android.app.Application
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.Collections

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
 * @property modifier       Flat bonus or penalty added to the dice total.
 * @property isRolling      True while the roll animation is active.
 * @property currentResults Final random values generated for the current roll.
 * @property total          Sum of all individual die values plus [modifier].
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
 * @property formula    Human-readable formula, e.g. "2D6 + 1D20 + 3".
 * @property results    Individual faces for each die type that was rolled.
 * @property modifier   Modifier applied to this roll.
 * @property total      Grand total of all dice plus [modifier].
 * @property timestamp  Millis since epoch when the roll was recorded.
 */
data class RollEntry(
    val formula: String,
    val results: Map<DieType, List<Int>>,
    val modifier: Int,
    val total: Int,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * ViewModel managing dice selection, rolling, animation timing, sound, and history.
 *
 * Public API:
 *  - [state]              — Observable [StateFlow] emitting [DiceUiState].
 *  - [increment]          — Increase quantity for a die type by 1, up to [MAX_DICE_PER_TYPE].
 *  - [decrement]          — Decrease quantity for a die type by 1, floored at 0.
 *  - [roll]               — Roll all currently selected dice.
 *  - [clear]              — Reset quantities, modifier, and the in-progress roll.
 */
class DiceViewModel(application: Application) : AndroidViewModel(application) {

    private val session = DiceSession()
    val state: StateFlow<DiceUiState> = session.state

    private val soundPool: SoundPool
    private val loadedSoundIds = Collections.synchronizedSet(mutableSetOf<Int>())
    private var dieSoundId = 0
    private var diceSoundId = 0
    private var criticalHitSoundId = 0
    private var quackSoundId = 0
    private var rollJob: Job? = null

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        soundPool = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(attrs)
            .build()
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) loadedSoundIds.add(sampleId)
        }
        dieSoundId = soundPool.load(application, R.raw.die_roll, 1)
        diceSoundId = soundPool.load(application, R.raw.dice_roll, 1)
        criticalHitSoundId = soundPool.load(application, R.raw.critical_hit, 1)
        quackSoundId = soundPool.load(application, R.raw.quack, 1)
    }

    override fun onCleared() {
        rollJob?.cancel()
        super.onCleared()
        soundPool.release()
    }

    fun increment(type: DieType) = session.increment(type)

    fun decrement(type: DieType) = session.decrement(type)

    fun incrementModifier() = session.incrementModifier()

    fun decrementModifier() = session.decrementModifier()

    /**
     * Rolls all active dice (quantity > 0).
     *
     * Final faces are chosen immediately. The UI animates for [ROLL_ANIMATION_MILLIS],
     * then the same delay records the roll. [clear] cancels that work so a discarded
     * roll is not appended to history.
     */
    fun roll() {
        val pending = session.beginRoll() ?: return
        rollJob?.cancel()
        rollJob = viewModelScope.launch {
            launch {
                val soundId = if (pending.dieCount == 1) dieSoundId else diceSoundId
                awaitAndPlay(soundId)
            }
            delay(ROLL_ANIMATION_MILLIS.toLong())
            val settled = session.finishRoll(pending.token) ?: return@launch
            if (settled.hasNatural20) launch { awaitAndPlay(criticalHitSoundId) }
            if (settled.hasNatural1) launch { awaitAndPlay(quackSoundId) }
        }
    }

    /**
     * Resets quantities, the modifier, and the current result.
     * An in-flight roll is cancelled and is not written to history.
     */
    fun clear() {
        rollJob?.cancel()
        rollJob = null
        session.clear()
    }

    private suspend fun awaitAndPlay(soundId: Int) {
        if (soundId == 0) return
        val deadline = System.nanoTime() + SOUND_LOAD_TIMEOUT_NANOS
        while (soundId !in loadedSoundIds) {
            if (System.nanoTime() >= deadline) return
            delay(SOUND_LOAD_POLL_MILLIS)
        }
        soundPool.play(soundId, 1f, 1f, 1, 0, 1f)
    }

    private companion object {
        const val SOUND_LOAD_TIMEOUT_NANOS = 2_000_000_000L
        const val SOUND_LOAD_POLL_MILLIS = 20L
    }
}

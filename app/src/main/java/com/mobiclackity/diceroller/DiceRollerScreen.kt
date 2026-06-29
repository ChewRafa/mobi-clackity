package com.mobiclackity.diceroller

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

// =============================================================================
//  Top-Level Screen
// =============================================================================

/**
 * Root composable for the dice roller.
 *
 * Attaches [DiceViewModel] and observes [DiceUiState], drives the roll
 * animation via [Animatable], and composes the three main sections:
 * selection grid, action buttons, results + history.
 */
@Composable
fun DiceRollerScreen(
    viewModel: DiceViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()

    // -- Animation state -------------------------------------------------------
    // Animatable drives the roll progress from 0f → 1f over 800ms.
    // The ViewModel's delay(800L) keeps isRolling = true for the same duration,
    // so the animation and state transition are synchronised.
    val animationProgress = remember { Animatable(0f) }

    LaunchedEffect(state.isRolling) {
        if (state.isRolling) {
            animationProgress.snapTo(0f)
            animationProgress.animateTo(
                1f,
                animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing)
            )
        } else {
            animationProgress.snapTo(0f)
        }
    }

    // -- Cycling display values during rolling ---------------------------------
    // Every ~50ms we generate fresh random numbers for active dice, creating
    // the visual "spinning numbers" illusion.  When rolling ends, we settle
    // on the actual final results.
    var displayValues by remember { mutableStateOf<Map<DieType, List<Int>>>(emptyMap()) }

    LaunchedEffect(state.isRolling) {
        if (state.isRolling) {
            while (true) {
                displayValues = state.currentResults.mapValues { (type, _) ->
                    val count = state.quantities[type] ?: 0
                    if (count > 0) {
                        List(count) { Random.nextInt(1, type.sides + 1) }
                    } else emptyList()
                }
                kotlinx.coroutines.delay(50L)
            }
        } else {
            displayValues = state.currentResults
        }
    }

    // -- Layout ----------------------------------------------------------------
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "D&D Dice Roller",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(16.dp))

        DiceSelectionGrid(
            quantities = state.quantities,
            isRolling = state.isRolling,
            animationProgress = animationProgress.value,
            displayValues = displayValues,
            onIncrement = viewModel::increment,
            onDecrement = viewModel::decrement
        )

        Spacer(Modifier.height(20.dp))

        ActionButtons(
            onRoll = viewModel::roll,
            onClear = viewModel::clear,
            isRolling = state.isRolling,
            hasActiveDice = state.quantities.any { it.value > 0 }
        )

        Spacer(Modifier.height(12.dp))

        // Results banner — only visible when there is a finished roll to show.
        AnimatedVisibility(
            visible = state.currentResults.isNotEmpty() && !state.isRolling,
            enter = fadeIn() + slideInVertically { it / 2 }
        ) {
            ResultsBanner(
                results = state.currentResults,
                total = state.total
            )
        }

        Spacer(Modifier.height(20.dp))

        // History section
        if (state.history.isNotEmpty()) {
            Text(
                text = "Roll History",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))

            state.history.forEach { entry ->
                HistoryItem(entry)
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

// =============================================================================
//  Dice Selection Grid
// =============================================================================

/**
 * Displays all seven die types in a 4-column + 3-column grid layout.
 *
 * Renders two rows inside a [Column]; the first row holds D4–D10,
 * the second holds D12–D100.
 */
@Composable
private fun DiceSelectionGrid(
    quantities: Map<DieType, Int>,
    isRolling: Boolean,
    animationProgress: Float,
    displayValues: Map<DieType, List<Int>>,
    onIncrement: (DieType) -> Unit,
    onDecrement: (DieType) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Row 1: D4, D6, D8, D10
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DieType.entries.take(4).forEach { type ->
                val value = displayValues[type]?.let { vals ->
                    if (vals.isNotEmpty()) vals.sum().toString() else ""
                } ?: ""
                DieSelectorCard(
                    type = type,
                    quantity = quantities[type] ?: 0,
                    isRolling = isRolling,
                    animationProgress = animationProgress,
                    value = value,
                    modifier = Modifier.weight(1f),
                    onIncrement = { onIncrement(type) },
                    onDecrement = { onDecrement(type) }
                )
            }
        }

        // Row 2: D12, D20, D100 (centred with an empty spacer filling the 4th slot)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DieType.entries.drop(4).forEach { type ->
                val value = displayValues[type]?.let { vals ->
                    if (vals.isNotEmpty()) vals.sum().toString() else ""
                } ?: ""
                DieSelectorCard(
                    type = type,
                    quantity = quantities[type] ?: 0,
                    isRolling = isRolling,
                    animationProgress = animationProgress,
                    value = value,
                    modifier = Modifier.weight(1f),
                    onIncrement = { onIncrement(type) },
                    onDecrement = { onDecrement(type) }
                )
            }
            // Empty spacer to maintain alignment with the 4-column grid above
            Spacer(Modifier.weight(1f))
        }
    }
}

// =============================================================================
//  Individual Die Selector Card
// =============================================================================

/**
 * A single die card showing the geometric silhouette, a quantity stepper,
 * and — during/after a roll — the computed value.
 *
 * Animation behaviour:
 *  - **Rotation**: Z-axis spin proportional to [animationProgress] (0 → 1080°).
 *  - **Bounce**:   Scale oscillates between 0.85 and 1.15 using a sine wave
 *                  with frequency 6× over the animation duration.
 *  - **Colour**:   Die face fades to a desaturated tint while rolling.
 */
@Composable
private fun DieSelectorCard(
    type: DieType,
    quantity: Int,
    isRolling: Boolean,
    animationProgress: Float,
    value: String,
    modifier: Modifier = Modifier,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit
) {
    // 3 full Z-axis rotations over the animation window.
    val rotation = if (isRolling) animationProgress * 1080f else 0f

    // Sine bounce: 6 complete cycles (0→1→0→1→… →0) across the 800 ms window.
    // sin(0) = 0  → scale = 1.0
    // sin(PI/2) → scale = 1.15 (peak)
    // sin(3PI/2) → scale = 0.85 (trough)
    val bounceScale = 1f + 0.15f * sin(animationProgress.toDouble() * PI * 6).toFloat()
    val scale = if (isRolling) bounceScale else 1f

    val dieColor = type.dieColor()
    val animatedFillColor by animateColorAsState(
        targetValue = if (isRolling) dieColor.copy(alpha = 0.55f) else dieColor,
        animationSpec = tween(300)
    )

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(6.dp)
        ) {
            // Animated die face
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .graphicsLayer {
                        rotationZ = rotation
                        scaleX = scale
                        scaleY = scale
                        rotationX = if (isRolling) animationProgress * 45f else 0f
                        rotationY = if (isRolling) animationProgress * 30f else 0f
                    },
                contentAlignment = Alignment.Center
            ) {
                DiceFace(
                    type = type,
                    value = value,
                    fillColor = animatedFillColor,
                    isRolling = isRolling
                )
            }

            // Quantity stepper
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                IconButton(
                    onClick = onDecrement,
                    enabled = !isRolling && quantity > 0,
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(
                        Icons.Default.Remove,
                        contentDescription = "Decrease ${type.label}",
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = quantity.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(20.dp),
                    textAlign = TextAlign.Center
                )
                IconButton(
                    onClick = onIncrement,
                    enabled = !isRolling,
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = "Increase ${type.label}",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Text(
                text = type.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

// =============================================================================
//  Die Face Drawing (Canvas + Text overlay)
// =============================================================================

/**
 * Draws the geometric silhouette for [type] on a Canvas, then overlays
 * the current [value] text in the centre.
 *
 * Drawing order:
 *  1. Outer path (fill with [fillColor]).
 *  2. Inner concentric path (fill with a lighter accent shade for depth).
 *  3. Dark stroke around the outer path.
 *  4. Optional decorative "pips" (small circles) when rolling to enhance
 *     the tumble effect.
 */
@Composable
private fun DiceFace(
    type: DieType,
    value: String,
    fillColor: Color,
    isRolling: Boolean
) {
    Box(contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val path = type.buildPath(size)
            val innerPath = type.buildInnerPath(size)
            val accent = type.accentColor()

            // Outer shape fill
            drawPath(path, color = fillColor, style = Fill)

            // Inner decorative inset
            drawPath(innerPath, color = accent.copy(alpha = 0.30f), style = Fill)

            // Outer stroke
            drawPath(path, color = Color.Black.copy(alpha = 0.60f), style = Stroke(width = 2.5f))

            // Rolling pips — small circles scattered inside the face
            if (isRolling) {
                val pipColor = Color.White.copy(alpha = 0.35f)
                for (i in 0 until 4) {
                    val offset = type.randomPipOffset(size, i)
                    drawCircle(pipColor, radius = 3f, center = offset)
                }
            }
        }

        // Die value text (empty string when quantity == 0)
        if (value.isNotEmpty()) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )
        }
    }
}

// =============================================================================
//  Action Buttons
// =============================================================================

/**
 * Row containing the ROLL and CLEAR buttons.
 */
@Composable
private fun ActionButtons(
    onRoll: () -> Unit,
    onClear: () -> Unit,
    isRolling: Boolean,
    hasActiveDice: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Button(
            onClick = onRoll,
            enabled = !isRolling && hasActiveDice,
            modifier = Modifier.weight(1f).height(52.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary
            )
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(text = if (isRolling) "Rolling…" else "ROLL", fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
            onClick = onClear,
            enabled = !isRolling,
            modifier = Modifier.weight(0.5f).height(52.dp)
        ) {
            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(4.dp))
            Text("Clear")
        }
    }
}

// =============================================================================
//  Results Banner
// =============================================================================

/**
 * Displays the grand total and per-die breakdown for the current roll.
 */
@Composable
private fun ResultsBanner(
    results: Map<DieType, List<Int>>,
    total: Int
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Total: $total",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(Modifier.height(6.dp))
            results.filter { it.value.isNotEmpty() }.forEach { (type, values) ->
                Text(
                    text = "${type.label}: [${values.joinToString(", ")}]",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                )
            }
        }
    }
}

// =============================================================================
//  History Item
// =============================================================================

/**
 * A single card in the roll history list showing formula, breakdown, and total.
 */
@Composable
private fun HistoryItem(entry: RollEntry) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = entry.formula,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = entry.breakdowns,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Total: ${entry.total}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

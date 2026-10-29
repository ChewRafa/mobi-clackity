package com.mobiclackity.diceroller

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInBounce
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
    viewModel: DiceViewModel = viewModel(),
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    val state by viewModel.state.collectAsState()

    // -- Animation state -------------------------------------------------------
    var showAboutDialog by remember { mutableStateOf(false) }

    // Animatable drives the roll progress from 0f → 1f over ROLL_ANIMATION_MILLIS.
    // The ViewModel waits the same duration before recording history.
    val animationProgress = remember { Animatable(0f) }

    LaunchedEffect(state.isRolling) {
        if (state.isRolling) {
            animationProgress.snapTo(0f)
            animationProgress.animateTo(
                1f,
                animationSpec = tween(
                    durationMillis = ROLL_ANIMATION_MILLIS,
                    easing = EaseInBounce
                )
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
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(30.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Clackity Dice",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = CircleShape
                        )
                ) {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                        contentDescription = if (isDarkTheme) "Switch to light mode" else "Switch to dark mode",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { showAboutDialog = true },
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = CircleShape
                        )
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = "About",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        DiceSelectionGrid(
            quantities = state.quantities,
            isRolling = state.isRolling,
            animationProgress = animationProgress.value,
            displayValues = displayValues,
            onIncrement = viewModel::increment,
            onDecrement = viewModel::decrement
        )

        Spacer(Modifier.height(12.dp))

        ModifierWidget(
            modifier = state.modifier,
            onIncrement = viewModel::incrementModifier,
            onDecrement = viewModel::decrementModifier
        )

        Spacer(Modifier.height(12.dp))

        ActionButtons(
            onRoll = viewModel::roll,
            onClear = {
                viewModel.clear()
                displayValues = emptyMap()
            },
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
                total = state.total,
                rollModifier = state.modifier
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

    if (showAboutDialog) {
        AboutDialog(onDismiss = { showAboutDialog = false })
    }
}

// =============================================================================
//  Dice Selection Grid
// =============================================================================

/**
 * Displays all eight die types in two rows of four.
 *
 * The first row holds D2–D8, the second holds D10–D100.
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val remaining = DieType.entries.drop(4)
            remaining.forEach { type ->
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
            if (remaining.size < 4) {
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

// =============================================================================
//  Individual Die Selector Card
// =============================================================================

/**
 * A single die card showing the geometric silhouette, quantity count,
 * and — during/after a roll — the computed value.
 *
 * Tap the die face or the plus control to add one, up to [MAX_DICE_PER_TYPE].
 * The minus control removes one. Clear resets every die and the modifier.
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
    val rotation = if (isRolling) animationProgress * 1080f else 0f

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
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .graphicsLayer {
                        rotationZ = rotation
                        scaleX = scale
                        scaleY = scale
                        rotationX = if (isRolling) animationProgress * 45f else 0f
                        rotationY = if (isRolling) animationProgress * 30f else 0f
                    }
                    .then(
                        if (!isRolling && quantity < MAX_DICE_PER_TYPE) {
                            Modifier.clickable(onClickLabel = "Add one ${type.label}") {
                                onIncrement()
                            }
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                DiceFace(
                    type = type,
                    value = value,
                    fillColor = animatedFillColor,
                    isRolling = isRolling
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                val canDecrement = !isRolling && quantity > 0
                val canIncrement = !isRolling && quantity < MAX_DICE_PER_TYPE
                val controlTint = MaterialTheme.colorScheme.onSurfaceVariant
                Icon(
                    Icons.Default.Remove,
                    contentDescription = "Decrease ${type.label}",
                    tint = controlTint.copy(alpha = if (canDecrement) 1f else 0.38f),
                    modifier = Modifier
                        .size(22.dp)
                        .clickable(enabled = canDecrement, onClick = onDecrement)
                )
                Text(
                    text = quantity.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
                Icon(
                    Icons.Default.Add,
                    contentDescription = "Increase ${type.label}",
                    tint = controlTint.copy(alpha = if (canIncrement) 1f else 0.38f),
                    modifier = Modifier
                        .size(22.dp)
                        .clickable(enabled = canIncrement, onClick = onIncrement)
                )
            }

            Text(
                text = type.label,
                style = MaterialTheme.typography.bodyMedium,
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

        if (value.isNotEmpty()) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Modifier widget showing a stepper for the dice roll modifier.
 */
@Composable
private fun ModifierWidget(
    modifier: Int,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Modifier",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.width(16.dp))
            IconButton(
                onClick = onDecrement,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease modifier", modifier = Modifier.size(24.dp))
            }
            Text(
                text = when {
                    modifier > 0 -> "+$modifier"
                    modifier < 0 -> modifier.toString()
                    else -> "0"
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(64.dp),
                textAlign = TextAlign.Center
            )
            IconButton(
                onClick = onIncrement,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Increase modifier", modifier = Modifier.size(24.dp))
            }
        }
    }
}

// =============================================================================
//  Action Buttons
// =============================================================================

/**
 * Stacked ROLL and CLEAR buttons.
 */
@Composable
private fun ActionButtons(
    onRoll: () -> Unit,
    onClear: () -> Unit,
    isRolling: Boolean,
    hasActiveDice: Boolean
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Button(
            onClick = onRoll,
            enabled = !isRolling && hasActiveDice,
            modifier = Modifier.fillMaxWidth().height(52.dp),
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
            modifier = Modifier.fillMaxWidth().height(52.dp)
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
    total: Int,
    rollModifier: Int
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
            if (rollModifier != 0) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Modifier: ${if (rollModifier > 0) "+" else ""}$rollModifier",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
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
 * A single card in the roll history list, styled like the live results
 * banner but using gray tones instead of purple.
 */
@Composable
private fun HistoryItem(entry: RollEntry) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Total: ${entry.total}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (entry.formula.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = entry.formula,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(6.dp))
            entry.results.filter { it.value.isNotEmpty() }.forEach { (type, values) ->
                Text(
                    text = "${type.label}: [${values.joinToString(", ")}]",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                )
            }
        }
    }
}

// =============================================================================
//  About Dialog
// =============================================================================

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("About Clackity Dice", fontWeight = FontWeight.Bold)
        },
        text = {
            Column {
                Text(   
                    text = "A dice roller for tabletop RPGs.",
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(Modifier.height(12.dp))
                Text("Version ${BuildConfig.VERSION_NAME}")
                Spacer(Modifier.height(8.dp))
                Text("© 2026 ChewRafaDev")
                Spacer(Modifier.height(8.dp))
                Text("License: MIT")
                Spacer(Modifier.height(8.dp))
                Text("codeberg.org/chewrafa/mobi-clackity")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

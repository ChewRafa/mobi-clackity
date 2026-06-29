package com.mobiclackity.diceroller

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Defines the 2D geometric silhouette path for each die type.
 *
 * Polygon vertex computation:
 *   For an N-sided regular polygon centered at (cx, cy) with given radius,
 *   each vertex is at angle = startAngle + i * (2*PI/N).
 *   The path is built by calling lineTo() for each successive vertex.
 *
 * D2  → Perfect Circle          (drawn via addOval — same as D100)
 * D4  → Equilateral Triangle   (3 vertices, point-up)
 * D6  → Regular Square         (4 vertices, axis-aligned)
 * D8  → Diamond / Point-up Square  (4 vertices, rotated 45°)
 * D10 → Regular Decagon        (10 vertices)
 * D12 → Regular Pentagon       (5 vertices)
 * D20 → Regular Hexagon        (6 vertices — 2D silhouette of an icosahedron)
 * D100 → Perfect Circle         (drawn via addOval)
 */
fun DieType.buildPath(size: Size): Path {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val radius = minOf(size.width, size.height) / 2f * 0.80f

    if (this == DieType.D100 || this == DieType.D2) {
        return Path().apply {
            addOval(
                Rect(
                    cx - radius, cy - radius,
                    cx + radius, cy + radius
                )
            )
        }
    }

    val sides = when (this) {
        DieType.D4 -> 3
        DieType.D6 -> 4
        DieType.D8 -> 4
        DieType.D10 -> 10
        DieType.D12 -> 5
        DieType.D20 -> 6
        else -> 0
    }

    val startAngle = when (this) {
        DieType.D6 -> -PI / 4.0
        else -> -PI / 2.0
    }

    return Path().apply {
        for (i in 0 until sides) {
            val angle = startAngle + i * (2.0 * PI / sides)
            val x = (cx + radius * cos(angle)).toFloat()
            val y = (cy + radius * sin(angle)).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}

/**
 * Distinguishable fill color for each die type.
 */
fun DieType.dieColor(): Color = when (this) {
    DieType.D2 -> Color(0xFFFDD835)   // Gold
    DieType.D4 -> Color(0xFFE53935)   // Red
    DieType.D6 -> Color(0xFF1E88E5)   // Blue
    DieType.D8 -> Color(0xFF43A047)   // Green
    DieType.D10 -> Color(0xFF8E24AA)  // Purple
    DieType.D12 -> Color(0xFFFB8C00)  // Orange
    DieType.D20 -> Color(0xFF00ACC1)  // Cyan
    DieType.D100 -> Color(0xFFD81B60) // Pink
}

/**
 * Returns the on-path color (position offset) to decorate the die face.
 * This gives a subtle edge-highlight / pip effect on the geometric face.
 */
fun DieType.accentColor(): Color = when (this) {
    DieType.D2 -> Color(0xFFFFF9C4)   // Light Gold
    DieType.D4 -> Color(0xFFEF9A9A)
    DieType.D6 -> Color(0xFF90CAF9)
    DieType.D8 -> Color(0xFFA5D6A7)
    DieType.D10 -> Color(0xFFCE93D8)
    DieType.D12 -> Color(0xFFFFCC80)
    DieType.D20 -> Color(0xFF80DEEA)
    DieType.D100 -> Color(0xFFF48FB1)
}

/**
 * Builds a smaller concentric path used as a decorative inset on the die face.
 */
fun DieType.buildInnerPath(size: Size): Path {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val radius = minOf(size.width, size.height) / 2f * 0.50f

    if (this == DieType.D100 || this == DieType.D2) {
        return Path().apply {
            addOval(
                Rect(
                    cx - radius, cy - radius,
                    cx + radius, cy + radius
                )
            )
        }
    }

    val sides = when (this) {
        DieType.D4 -> 3
        DieType.D6 -> 4
        DieType.D8 -> 4
        DieType.D10 -> 10
        DieType.D12 -> 5
        DieType.D20 -> 6
        else -> 0
    }

    val startAngle = when (this) {
        DieType.D6 -> -PI / 4.0
        else -> -PI / 2.0
    }

    return Path().apply {
        for (i in 0 until sides) {
            val angle = startAngle + i * (2.0 * PI / sides)
            val x = (cx + radius * cos(angle)).toFloat()
            val y = (cy + radius * sin(angle)).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}

/**
 * Computes a random Offset within the die shape bounds,
 * used to scatter decorative pips on the face when showing a result.
 */
fun DieType.randomPipOffset(size: Size, index: Int): Offset {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val spread = minOf(size.width, size.height) / 2f * 0.45f
    val angle = index * 1.3 + index * 0.7
    val r = (index % 5 + 1) * spread / 6f
    return Offset(
        cx + r * cos(angle).toFloat() * 0.6f,
        cy + r * sin(angle).toFloat() * 0.6f
    )
}

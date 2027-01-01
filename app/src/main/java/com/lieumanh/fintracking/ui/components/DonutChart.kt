package com.lieumanh.fintracking.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlin.math.atan2
import kotlin.math.hypot

internal data class DonutSegment(
    val key: String,
    val fraction: Double,
    val color: Color,
    val actionLabel: String? = null
)

private data class DonutArc(val segment: DonutSegment, val start: Double, val end: Double)

@Composable
internal fun DonutChart(
    segments: List<DonutSegment>,
    description: String,
    onSelect: (String) -> Unit,
    modifier: Modifier,
    selectedKey: String? = null,
    selectionDescription: String? = null,
    showGaps: Boolean = false,
    centerContent: @Composable () -> Unit
) {
    val select by rememberUpdatedState(onSelect)
    val arcs = remember(segments) {
        var start = 0.0
        segments.map { segment ->
            val end = (start + segment.fraction * 360.0).coerceIn(start, 360.0)
            DonutArc(segment, start, end).also { start = end }
        }
    }
    val actions = remember(segments) {
        segments.mapNotNull { segment ->
            segment.actionLabel?.let { label ->
                CustomAccessibilityAction(label) { select(segment.key); true }
            }
        }
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(
            Modifier.fillMaxSize()
                .semantics {
                    contentDescription = description
                    customActions = actions
                    selectionDescription?.let { stateDescription = it }
                }
                .pointerInput(arcs) {
                    detectTapGestures { point ->
                        val delta = point - Offset(size.width / 2f, size.height / 2f)
                        val radius = minOf(size.width, size.height) / 2f
                        val distance = hypot(delta.x, delta.y)
                        if (distance in (radius - 26.dp.toPx())..radius) {
                            val angle = (Math.toDegrees(atan2(delta.y.toDouble(), delta.x.toDouble())) + 450) % 360
                            val arc = arcs.firstOrNull { angle < it.end } ?: arcs.lastOrNull()
                            arc?.segment?.key?.let(select)
                        }
                    }
                }
        ) {
            val diameter = size.minDimension - 24.dp.toPx()
            val topLeft = center - Offset(diameter / 2, diameter / 2)
            arcs.forEach { arc ->
                val selected = selectedKey == arc.segment.key
                val sweep = arc.end - arc.start
                val gap = if (showGaps && arcs.size > 1) minOf(2.0, sweep / 4) else 0.0
                drawArc(
                    color = arc.segment.color.copy(alpha = if (selectedKey == null || selected) 1f else 0.35f),
                    startAngle = (arc.start - 90 + gap / 2).toFloat(),
                    sweepAngle = (sweep - gap).toFloat(),
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(diameter, diameter),
                    style = Stroke(width = (if (selected) 24.dp else 20.dp).toPx())
                )
            }
        }
        centerContent()
    }
}

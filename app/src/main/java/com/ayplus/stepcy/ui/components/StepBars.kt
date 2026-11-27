package com.ayplus.stepcy.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ayplus.stepcy.domain.usecase.DayCell

/**
 * One bar per day. Missing data is a hollow dot, a recorded zero is a flat dash,
 * so the two never look the same.
 */
@Composable
fun StepBars(
    cells: List<DayCell>,
    goal: Int,
    description: String,
    modifier: Modifier = Modifier,
    selected: String? = null,
    onSelect: ((String) -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val tap = if (onSelect == null) {
        Modifier
    } else {
        Modifier.pointerInput(cells, onSelect) {
            detectTapGestures { offset ->
                if (cells.isNotEmpty()) {
                    val index = (offset.x / (size.width.toFloat() / cells.size)).toInt()
                    onSelect(cells[index.coerceIn(0, cells.lastIndex)].dateKey)
                }
            }
        }
    }
    Canvas(modifier.then(tap).semantics { contentDescription = description }) {
        if (cells.isEmpty()) return@Canvas
        val highest = maxOf(goal.toLong(), cells.maxOf { it.record?.steps ?: 0L }).coerceAtLeast(1)
        val slot = size.width / cells.size
        val barWidth = slot * 0.66f
        val base = size.height - 6.dp.toPx()
        cells.forEachIndexed { i, cell ->
            val x = i * slot + (slot - barWidth) / 2
            val record = cell.record
            val isSelected = cell.dateKey == selected
            if (isSelected) {
                drawRoundRect(colors.surfaceVariant, Offset(i * slot, 0f), Size(slot, size.height), CornerRadius(6.dp.toPx()))
            }
            when {
                record == null -> drawCircle(
                    colors.outline,
                    radius = minOf(barWidth / 2, 3.dp.toPx()),
                    center = Offset(x + barWidth / 2, base),
                    style = Stroke(1.dp.toPx()),
                )
                record.steps == 0L -> drawRect(colors.onSurfaceVariant, Offset(x, base - 1.dp.toPx()), Size(barWidth, 2.dp.toPx()))
                else -> {
                    val height = (record.steps.toFloat() / highest * base).coerceAtLeast(3.dp.toPx())
                    drawRoundRect(
                        if (record.steps >= record.goalSteps) colors.secondary else colors.primary,
                        Offset(x, base - height),
                        Size(barWidth, height),
                        CornerRadius(minOf(barWidth / 2, 5.dp.toPx())),
                    )
                }
            }
        }
        val goalY = base - goal.toFloat() / highest * base
        drawLine(
            colors.outline,
            Offset(0f, goalY),
            Offset(size.width, goalY),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx())),
        )
    }
}

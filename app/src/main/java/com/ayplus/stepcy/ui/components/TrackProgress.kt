package com.ayplus.stepcy.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Goal progress drawn as one lap of a running track. */
@Composable
fun TrackProgress(
    progress: Float,
    goalMet: Boolean,
    description: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    // Compose honours the system "remove animations" setting.
    val animated by animateFloatAsState(progress, label = "progress")
    val colors = MaterialTheme.colorScheme
    val fill = if (goalMet) colors.secondary else colors.primary

    Box(
        modifier.aspectRatio(1.45f).semantics(mergeDescendants = true) { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val width = 22.dp.toPx()
            val lap = stadium(width / 2)
            drawPath(lap, colors.surfaceVariant, style = Stroke(width))
            drawPath(stadium(width + 7.dp.toPx()), colors.outlineVariant, style = Stroke(1.dp.toPx()))
            if (animated > 0f) {
                val measure = PathMeasure()
                measure.setPath(lap, false)
                val done = Path()
                measure.getSegment(0f, measure.length * animated.coerceAtMost(1f), done, true)
                drawPath(done, fill, style = Stroke(width, cap = StrokeCap.Round))
            }
        }
        content()
    }
}

/** Starts at the bottom centre and runs clockwise. */
private fun DrawScope.stadium(inset: Float): Path {
    val left = inset
    val top = inset
    val right = size.width - inset
    val bottom = size.height - inset
    val radius = (bottom - top) / 2f
    return Path().apply {
        moveTo(size.width / 2f, bottom)
        lineTo(left + radius, bottom)
        arcTo(Rect(left, top, left + 2 * radius, bottom), 90f, 180f, false)
        lineTo(right - radius, top)
        arcTo(Rect(right - 2 * radius, top, right, bottom), 270f, 180f, false)
        close()
    }
}

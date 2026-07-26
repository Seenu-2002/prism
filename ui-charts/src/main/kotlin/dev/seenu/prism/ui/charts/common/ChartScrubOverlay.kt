package dev.seenu.prism.ui.charts.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.ui.charts.contract.ChartTheme
import kotlin.math.roundToInt

/**
 * The element currently under the scrub finger.
 *
 * @property anchor Canvas-space position to anchor the tooltip to (top of the element).
 * @property point  The data point being scrubbed.
 */
internal data class ScrubTarget(val anchor: Offset, val point: DataPoint)

/**
 * A floating tooltip rendered as a Compose overlay above the chart Canvas.
 *
 * Unlike the canvas-drawn selection tooltip, this is a real composable layer: it is
 * never clipped to the data point and, when placed as a sibling of the Canvas inside
 * the scrollable content Box, it tracks the scrubbed element through horizontal scroll.
 *
 * Positioning uses [graphicsLayer], which exposes the measured tooltip `size` so the
 * box can be centered on [ScrubTarget.anchor], floated just above it, and clamped to
 * `[0, canvasWidthPx]` horizontally and to the top edge vertically — all without state.
 *
 * Renders nothing when [target] is `null`.
 *
 * @param target          The scrubbed element, or `null` to hide.
 * @param theme           Supplies tooltip colors and corner radius.
 * @param canvasWidthPx   Width of the canvas in pixels, used to clamp the tooltip.
 * @param valueFormatter  Optional callback to format the value text. If provided,
 *                        it is applied to the point value. If it throws or returns null, the
 *                        default formatted value is used.
 * @param modifier        Optional modifier.
 */
@Composable
internal fun ChartScrubOverlay(
    target: ScrubTarget?,
    theme: ChartTheme,
    canvasWidthPx: Float,
    valueFormatter: ((String) -> String)? = null,
    modifier: Modifier = Modifier
) {
    if (target == null) return
    val anchorX = target.anchor.x
    val anchorY = target.anchor.y

    val rawValue = formatAxisValue(target.point.value)
    val displayValue = try {
        valueFormatter?.invoke(rawValue) ?: rawValue
    } catch (e: Exception) {
        rawValue
    }

    Column(
        modifier = modifier
            .offset { IntOffset(anchorX.roundToInt(), anchorY.roundToInt()) }
            .graphicsLayer {
                val gapPx = 8.dp.toPx()
                val halfW = size.width / 2f
                val left = (anchorX - halfW)
                    .coerceIn(0f, (canvasWidthPx - size.width).coerceAtLeast(0f))
                val top = (anchorY - size.height - gapPx).coerceAtLeast(0f)
                translationX = left - anchorX
                translationY = top - anchorY
            }
            .background(theme.tooltipBackgroundColor, RoundedCornerShape(theme.tooltipCornerRadius))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        BasicText(
            text = target.point.label,
            style = TextStyle(fontSize = 10.sp, color = theme.tooltipTextColor)
        )
        BasicText(
            text = displayValue,
            style = TextStyle(
                fontSize = 12.sp,
                color = theme.tooltipTextColor,
                fontWeight = FontWeight.SemiBold
            )
        )
    }
}

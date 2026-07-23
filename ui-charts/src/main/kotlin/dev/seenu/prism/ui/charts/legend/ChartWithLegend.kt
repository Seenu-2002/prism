package dev.seenu.prism.ui.charts.legend

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import dev.seenu.prism.ui.charts.common.LegendEntry
import dev.seenu.prism.ui.charts.contract.ChartTheme
import dev.seenu.prism.ui.charts.contract.LegendPosition

/**
 * Wraps a chart [plot] with a [PrismChartLegend] positioned outside the plot area.
 *
 * When [ChartTheme.showLegend] is `false` the plot is placed in a [Box] that fills the
 * available space and [entries] / [onLegendItemClick] are ignored.
 *
 * Foundation-only (no Material3). Layout containers used: [Column], [Row], [Box].
 *
 * @param theme             Supplies legend position, orientation, max-extent, and visibility flag.
 * @param modifier          Applied to the outermost layout container.
 * @param entries           Legend items to pass to [PrismChartLegend].
 * @param onLegendItemClick Optional click callback forwarded to [PrismChartLegend].
 * @param plot              The chart canvas composable occupying the remaining space.
 */
@Composable
internal fun ChartWithLegend(
    theme: ChartTheme,
    modifier: Modifier,
    entries: List<LegendEntry>,
    onLegendItemClick: ((String) -> Unit)?,
    plot: @Composable () -> Unit,
) {
    if (theme.showLegend) {
        val legend: @Composable () -> Unit = {
            PrismChartLegend(
                entries = entries,
                orientation = theme.legendOrientation,
                theme = theme,
                onItemClick = onLegendItemClick,
                modifier = legendCellModifier(theme.legendPosition, theme.legendMaxExtentDp),
            )
        }
        when (theme.legendPosition) {
            LegendPosition.Bottom -> Column(modifier) {
                Box(Modifier.weight(1f).fillMaxWidth()) { plot() }
                legend()
            }
            LegendPosition.Top -> Column(modifier) {
                legend()
                Box(Modifier.weight(1f).fillMaxWidth()) { plot() }
            }
            LegendPosition.Right -> Row(modifier) {
                Box(Modifier.weight(1f).fillMaxHeight()) { plot() }
                legend()
            }
            LegendPosition.Left -> Row(modifier) {
                legend()
                Box(Modifier.weight(1f).fillMaxHeight()) { plot() }
            }
        }
    } else {
        Box(modifier.fillMaxSize()) { plot() }
    }
}

@Composable
private fun legendCellModifier(position: LegendPosition, maxExtent: Dp): Modifier = when (position) {
    LegendPosition.Top, LegendPosition.Bottom -> Modifier.fillMaxWidth().heightIn(max = maxExtent)
    LegendPosition.Left, LegendPosition.Right -> Modifier.fillMaxHeight().widthIn(max = maxExtent)
}

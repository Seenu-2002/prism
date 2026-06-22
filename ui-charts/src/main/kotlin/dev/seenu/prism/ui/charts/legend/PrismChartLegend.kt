package dev.seenu.prism.ui.charts.legend

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import dev.seenu.prism.ui.charts.common.LegendEntry
import dev.seenu.prism.ui.charts.contract.ChartTheme
import dev.seenu.prism.ui.charts.contract.LegendOrientation
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme

/**
 * A scrollable, orientable legend rendered outside the chart plot.
 *
 * Foundation-only (no Material3). [Horizontal][LegendOrientation.Horizontal] lays items in a
 * horizontally-scrolling [Row]; [Vertical][LegendOrientation.Vertical] in a vertically-scrolling
 * [Column]. Each item is a color swatch + label; disabled entries render at
 * [ChartTheme.legendDisabledAlpha]. When [onItemClick] is non-null, items are clickable and emit
 * their [LegendEntry.label].
 *
 * Stateless: only [rememberScrollState] is ephemeral; no business state is owned here.
 *
 * @param entries     Legend items to display (see `legendEntriesFor`).
 * @param orientation Item flow / scroll direction.
 * @param theme       Supplies swatch size, spacing, label style, and disabled alpha.
 * @param onItemClick Optional click callback receiving the tapped entry's label.
 * @param modifier    Layout modifier (callers cap the extent, e.g. `heightIn`/`widthIn`).
 */
@Composable
fun PrismChartLegend(
    entries: List<LegendEntry>,
    orientation: LegendOrientation,
    theme: ChartTheme = DefaultPrismChartTheme(),
    onItemClick: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (entries.isEmpty()) return

    val itemContent: @Composable (LegendEntry) -> Unit = { entry ->
        val clickMod = if (onItemClick != null) {
            Modifier.clickable { onItemClick(entry.label) }
        } else {
            Modifier
        }
        Row(
            modifier = clickMod.alpha(if (entry.enabled) 1f else theme.legendDisabledAlpha),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(theme.legendSwatchSize)
                    .background(entry.color, RoundedCornerShape(2.dp))
            )
            Spacer(Modifier.width(theme.legendSwatchLabelGap))
            BasicText(text = entry.label, style = theme.legendLabelStyle)
        }
    }

    when (orientation) {
        LegendOrientation.Horizontal -> Row(
            modifier = modifier.horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            entries.forEachIndexed { i, entry ->
                if (i > 0) Spacer(Modifier.width(theme.legendItemSpacing))
                itemContent(entry)
            }
        }
        LegendOrientation.Vertical -> Column(
            modifier = modifier.verticalScroll(rememberScrollState()),
        ) {
            entries.forEachIndexed { i, entry ->
                if (i > 0) Spacer(Modifier.height(theme.legendItemSpacing))
                itemContent(entry)
            }
        }
    }
}

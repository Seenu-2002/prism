package dev.seenu.prism.ui.common

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Centralized selected-state visual token contract shared across Creator, Dashboard,
 * and Detail screens.
 *
 * This object owns the single selection language for the whole `:ui` module so that
 * selectable controls (table rows, x/y axis selectors, dashboard chart cards) and
 * non-clickable selection summaries (e.g. a detail datapoint summary) all render a
 * consistent selected/unselected treatment instead of ad hoc per-screen styling.
 *
 * Consumed primarily by [SelectableCardSurface].
 *
 * @see SelectableCardSurface
 */
internal object SelectionVisualSpec {

    /** Minimum visible border width applied to a selected surface. */
    val SelectedBorderWidth: Dp = 1.dp

    /**
     * Corner shape applied to selected and unselected surfaces alike, so that selection
     * never changes the silhouette of the surface, only its color/border/typography.
     */
    val SelectedShape: Shape = RoundedCornerShape(12.dp)

    /** Font weight applied to the primary label inside a selected surface. */
    val SelectedFontWeight: FontWeight = FontWeight.SemiBold

    /** Font weight applied to the primary label inside an unselected surface. */
    val UnselectedFontWeight: FontWeight = FontWeight.Normal

    /**
     * Tonal container color role used for a selected surface background.
     *
     * Uses the Material3 [androidx.compose.material3.ColorScheme.secondaryContainer] tonal
     * role so selection reads as a distinct, primary-tonal background without competing
     * with primary action surfaces (e.g. buttons).
     */
    @Composable
    @ReadOnlyComposable
    fun selectedContainerColor(): Color = MaterialTheme.colorScheme.secondaryContainer

    /** Border color role used to outline a selected surface. */
    @Composable
    @ReadOnlyComposable
    fun selectedBorderColor(): Color = MaterialTheme.colorScheme.primary

    /**
     * Determines whether a leading check icon should be rendered for a surface.
     *
     * The check icon is reserved for controls that are both selectable (clickable) and
     * currently selected. Non-clickable surfaces reuse the same color/border/typography
     * tokens (e.g. a read-only selected summary) but must never render the check icon,
     * since the icon communicates an actionable selected control, not a passive state.
     *
     * @param selected Whether the surface currently represents the selected state.
     * @param isClickable Whether the surface exposes a click/selectable interaction.
     * @return `true` only when both [selected] and [isClickable] are `true`.
     */
    fun shouldShowCheckIcon(selected: Boolean, isClickable: Boolean): Boolean =
        selected && isClickable
}

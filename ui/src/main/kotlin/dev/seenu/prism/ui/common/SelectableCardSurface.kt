package dev.seenu.prism.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/**
 * Reusable selected/unselected card shell shared by table rows, dashboard chart cards,
 * and non-clickable selection summaries (e.g. the detail datapoint summary).
 *
 * Applies the shared [SelectionVisualSpec] tokens for container color, border, and shape
 * so selection reads the same way everywhere it appears in `:ui`.
 *
 * Behavior differs based on [onClick]:
 * - When [onClick] is non-null, the surface is selectable: it exposes selected semantics
 *   via [Modifier.selectable] and renders a leading check icon while [selected] is `true`.
 * - When [onClick] is `null`, the surface is a purely visual, non-interactive shell: it
 *   reuses the same color/border/typography tokens but never exposes selectable semantics
 *   and never renders the check icon, since the icon and selectable role communicate an
 *   actionable control, not a passive summary.
 *
 * @param selected Whether this surface currently represents the selected state.
 * @param onClick Optional click handler. When non-null, the surface becomes selectable
 * and exposes selected semantics; when null, the surface renders as a non-interactive shell.
 * @param modifier [Modifier] applied to the outer surface.
 * @param content Composable content rendered alongside the optional leading check icon.
 */
@Composable
internal fun SelectableCardSurface(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val isClickable = onClick != null
    val showCheckIcon = SelectionVisualSpec.shouldShowCheckIcon(
        selected = selected,
        isClickable = isClickable
    )

    val containerColor = if (selected) {
        SelectionVisualSpec.selectedContainerColor()
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderColor = if (selected) {
        SelectionVisualSpec.selectedBorderColor()
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    var surfaceModifier = modifier
        .clip(SelectionVisualSpec.SelectedShape)
        .background(color = containerColor, shape = SelectionVisualSpec.SelectedShape)
        .border(
            width = SelectionVisualSpec.SelectedBorderWidth,
            color = borderColor,
            shape = SelectionVisualSpec.SelectedShape
        )

    if (onClick != null) {
        surfaceModifier = surfaceModifier.selectable(
            selected = selected,
            onClick = onClick,
            role = Role.Button
        )
    }

    Row(
        modifier = surfaceModifier.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (showCheckIcon) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("selectable-card-surface-check-icon")
            )
        }
        Box(modifier = Modifier.weight(1f)) {
            content()
        }
    }
}

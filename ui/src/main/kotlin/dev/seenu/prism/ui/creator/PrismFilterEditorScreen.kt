package dev.seenu.prism.ui.creator

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel

/**
 * Backwards-compatible entry point for the full-screen filter editor.
 */
@Composable
fun PrismFilterEditorScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    viewModel: ChartCreatorViewModel = viewModel()
) {
    PrismChartFilterEditorScreen(
        modifier = modifier,
        onBack = onBack,
        viewModel = viewModel
    )
}

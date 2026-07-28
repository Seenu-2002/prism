package dev.seenu.prism.ui.creator

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.seenu.prism.ui.creator.filter.FilterBuilderSection

/**
 * Full-screen editor for the creator session's shared filter draft.
 *
 * This screen edits the same [ChartCreatorViewModel] instance used by the main creator
 * summary screen, so changes are reflected immediately in the shared draft.
 *
 * @param modifier [Modifier] for layout customization.
 * @param onBack Callback when the user leaves the editor.
 * @param viewModel The shared [ChartCreatorViewModel] instance.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrismFilterEditorScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    viewModel: ChartCreatorViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val selectedTable = uiState.selectedTable ?: return

    BackHandler(onBack = onBack)

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Edit Filters") },
                actions = {
                    TextButton(onClick = onBack) {
                        Text("Done")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Filter changes are saved live in the shared creator session.",
                style = MaterialTheme.typography.bodyMedium
            )

            FilterBuilderSection(
                draft = uiState.filterDraft,
                columns = selectedTable.columns,
                validation = uiState.filterValidation,
                onAction = viewModel::onFilterAction
            )
        }
    }
}

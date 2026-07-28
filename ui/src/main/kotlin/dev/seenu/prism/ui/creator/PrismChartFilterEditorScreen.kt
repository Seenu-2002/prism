package dev.seenu.prism.ui.creator

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import dev.seenu.prism.ui.creator.filter.FilterBuilderSection
import dev.seenu.prism.ui.creator.filter.FilterTreeValidationState

/**
 * Full-screen editor for the creator session's shared filter draft.
 *
 * The editor uses the same [ChartCreatorViewModel] instance as the creator screen, so the
 * draft stays live while the editor is open. Done only closes the editor when the draft is
 * currently valid; Back always closes without touching the shared draft.
 *
 * @param modifier [Modifier] for layout customization.
 * @param onBack Callback invoked when the user leaves the editor.
 * @param viewModel The shared [ChartCreatorViewModel] instance.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrismChartFilterEditorScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    viewModel: ChartCreatorViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(Unit) {
        viewModel.refreshSchema()
    }

    val selectedTable = uiState.selectedTable
    if (selectedTable == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Select a table first to configure filters.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }
    val isDraftValid = uiState.filterValidation == FilterTreeValidationState.Valid

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Edit Filters") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = { if (isDraftValid) onBack() },
                        modifier = Modifier.testTag("filter-editor-done")
                    ) {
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
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .verticalScroll(rememberScrollState())
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Edit the shared filter draft. Changes are saved live as you work.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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

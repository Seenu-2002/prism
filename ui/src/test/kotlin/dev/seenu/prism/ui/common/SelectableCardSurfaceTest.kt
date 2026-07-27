package dev.seenu.prism.ui.common

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Semantics contract tests for [SelectableCardSurface].
 *
 * Verifies the shared selected-state primitive exposes selectable semantics only for
 * clickable usages, and never renders the leading check icon for non-clickable usages
 * (e.g. a read-only selected summary), per the shared selection UI contract.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class SelectableCardSurfaceTest {

    @get:Rule
    val rule = createComposeRule()

    private val cardTag = "selectable-card-surface"

    @Test
    fun selectedClickableCard_exposesSelectedSemantics() {
        rule.setContent {
            MaterialTheme {
                SelectableCardSurface(
                    selected = true,
                    onClick = {},
                    modifier = Modifier.testTag(cardTag)
                ) {
                    Text("Table A")
                }
            }
        }

        rule.onNodeWithTag(cardTag).assertIsSelected()
    }

    @Test
    fun nonSelectedClickableCard_doesNotExposeSelectedSemantics() {
        rule.setContent {
            MaterialTheme {
                SelectableCardSurface(
                    selected = false,
                    onClick = {},
                    modifier = Modifier.testTag(cardTag)
                ) {
                    Text("Table A")
                }
            }
        }

        rule.onNodeWithTag(cardTag).assertIsNotSelected()
    }

    @Test
    fun selectedNonClickableCard_doesNotExposeSelectableSemantics() {
        rule.setContent {
            MaterialTheme {
                SelectableCardSurface(
                    selected = true,
                    onClick = null,
                    modifier = Modifier.testTag(cardTag)
                ) {
                    Text("Jan 2026")
                }
            }
        }

        rule.onNodeWithTag(cardTag)
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
    }

    @Test
    fun selectedNonClickableCard_doesNotRenderCheckIcon() {
        rule.setContent {
            MaterialTheme {
                SelectableCardSurface(
                    selected = true,
                    onClick = null,
                    modifier = Modifier.testTag(cardTag)
                ) {
                    Text("Jan 2026")
                }
            }
        }

        rule.onNodeWithContentDescription("Selected", useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun selectedClickableCard_rendersCheckIcon() {
        rule.setContent {
            MaterialTheme {
                SelectableCardSurface(
                    selected = true,
                    onClick = {},
                    modifier = Modifier.testTag(cardTag)
                ) {
                    Text("Table A")
                }
            }
        }

        rule.onNodeWithContentDescription("Selected", useUnmergedTree = true)
            .assertExists()
    }
}

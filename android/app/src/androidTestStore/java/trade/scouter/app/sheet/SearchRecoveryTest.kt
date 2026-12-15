package trade.scouter.app.sheet

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import trade.scouter.app.data.Candidate
import trade.scouter.app.data.ResolveQuery
import trade.scouter.app.data.ResolveResponse
import trade.scouter.app.data.Verification
import trade.scouter.app.scanner.Detected
import trade.scouter.app.ui.theme.ScouterTheme

class SearchRecoveryTest {
    @get:Rule val compose = createComposeRule()

    @Test fun linkOffersScreenshotWithoutLookingItUpOrLosingInput() {
        var submitted = ""
        compose.setContent {
            ScouterTheme {
                HudStates(
                    SheetRequest(null, SheetRequest.SOURCE_SHARE, issue = InputIssue.LINK),
                    IntelState(), TokenListState(), HudActions(onSearch = { submitted = it }),
                )
            }
        }
        compose.onNodeWithText("Only the link came through").assertIsDisplayed()
        compose.onNodeWithText("Choose screenshot").assertIsDisplayed()
        val field = compose.onNodeWithContentDescription("Token ticker or contract address")
        field.performTextReplacement("just an example")
        field.performImeAction()
        compose.runOnIdle { assertEquals("", submitted) }
        field.assertTextContains("just an example").assertHeightIsAtLeast(48.dp)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, InputIssue.TEXT.detail))
        compose.onNodeWithText("Scout").assertHeightIsAtLeast(48.dp)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        val post = "Context ".repeat(12) + "Watch \$WIF"
        field.performTextReplacement(post)
        field.performImeAction()
        compose.runOnIdle { assertEquals(post, submitted) }
    }

    @Test fun noResultsPreserveTheQuery() {
        showCandidates(emptyList())
        compose.onNodeWithText("No matches for \$ZZQXJN").assertIsDisplayed()
        compose.onNodeWithText("Which \$ZZQXJN?").assertDoesNotExist()
        compose.onNodeWithContentDescription("Token ticker or contract address").assertTextContains("ZZQXJN")
    }

    @Test fun verifiedLookalikeIsLabeledSeparately() {
        showCandidates(listOf(Candidate("mint", "ZZQX", "Another token", scouterCheck = Verification.VERIFIED)))
        compose.onNodeWithText("No exact match for \$ZZQXJN").assertIsDisplayed()
        compose.onNodeWithText("Similar names").assertIsDisplayed()
    }

    private fun showCandidates(candidates: List<Candidate>) {
        val resolve = ResolveResponse(ResolveQuery("ticker", "ZZQXJN"), candidates)
        compose.setContent {
            ScouterTheme {
                HudStates(
                    SheetRequest(Detected.Cashtag("ZZQXJN"), SheetRequest.SOURCE_SEARCH),
                    IntelState(resolve = resolve, picking = true), TokenListState(), HudActions(),
                )
            }
        }
    }
}

package com.gamenight.scorer

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.gamenight.scorer.ui.AppNav
import com.gamenight.scorer.ui.GameNightTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Drives the real screens: home -> new event -> setup -> live scoring -> undo -> leaderboard. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UiSmokeTest {
    @get:Rule val rule = createComposeRule()

    private fun waitForText(text: String) =
        rule.waitUntil(10_000) { rule.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun createEventScoreUndoAndSeeLeaderboard() {
        rule.setContent { GameNightTheme(dark = true) { AppNav() } }

        waitForText("No events yet")
        rule.onNodeWithText("New event", useUnmergedTree = true).performClick()
        rule.onNodeWithText("Create", useUnmergedTree = true).performClick()

        // Setup screen shows the 4 default teams and the preloaded games.
        waitForText("Set up event")
        rule.onNodeWithText("Teams (4 of 8)", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("Start scoring", useUnmergedTree = true).performClick()

        // Live scoring: first game is "Head, Shoulders, Knees, Cup" with a "Won the duel +1" button.
        waitForText("Won the duel  +1")
        rule.onNodeWithText("Game 1 of 6  ▾", useUnmergedTree = true).assertIsDisplayed()
        rule.onAllNodesWithText("Won the duel  +1", useUnmergedTree = true)[0].performClick()
        rule.waitForIdle()
        rule.onAllNodesWithText("Won the duel  +1", useUnmergedTree = true)[0].performClick()
        rule.waitForIdle()
        // Team 1's card total went 0 -> 2 (saved straight to the database).
        waitForText("2")

        // Undo removes the last tap.
        rule.onNodeWithText("Undo last", useUnmergedTree = true).performClick()
        waitForText("Undid: Team 1 +1")
        waitForText("1") // total is back down to 1

        // Rules sheet
        rule.onNodeWithText("Rules", useUnmergedTree = true).performClick()
        waitForText("Scoring")

        // Leaderboard
        rule.onNodeWithText("Scores", useUnmergedTree = true).performClick()
        waitForText("Points per game")
        rule.onNodeWithText("🏆  Reveal winner", useUnmergedTree = true).performClick()
        waitForText("The winner is")
    }

    @Test
    fun libraryAndGameEditorOpen() {
        rule.setContent { GameNightTheme(dark = true) { AppNav() } }
        waitForText("No events yet")
        rule.onNodeWithText("Games", useUnmergedTree = true).performClick()
        waitForText("Game library")
        waitForText("Blind Throw and Catch")
        rule.onNodeWithText("New game", useUnmergedTree = true).performClick()
        waitForText("Game name")
        rule.onNodeWithText("Rank", useUnmergedTree = true).performClick()
        rule.onNodeWithText("+ Add place", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Count", useUnmergedTree = true).performScrollTo().performClick()
        waitForText(com.gamenight.scorer.data.ScoringType.COUNT.help)
    }
}

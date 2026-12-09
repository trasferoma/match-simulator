package org.tasktelemetry.matchsimulator.android.match

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.tasktelemetry.matchsimulator.android.selection.MatchViewMode

class MatchLayoutTest {

    private val bothControlStates = listOf(true, false)

    @Test
    fun highlightsWithTheFieldHiddenShowScoreboardStripButtonAndTheList() {
        for (controlled in bothControlStates) {
            val layout = MatchLayout.of(MatchViewMode.HIGHLIGHTS, fieldShown = false, hasControlledTeam = controlled)

            assertThat(layout).isEqualTo(
                MatchLayout(
                    scoreboard = true,
                    strip = true,
                    field = false,
                    replayLabel = false,
                    currentLine = false,
                    lineList = true,
                    dugoutButton = controlled,
                    stopPanel = false,
                ),
            )
        }
    }

    @Test
    fun highlightsWithTheFieldShownShowTheFieldTheLabelAndTheCurrentLineInsteadOfTheList() {
        for (controlled in bothControlStates) {
            val layout = MatchLayout.of(MatchViewMode.HIGHLIGHTS, fieldShown = true, hasControlledTeam = controlled)

            assertThat(layout).isEqualTo(
                MatchLayout(
                    scoreboard = true,
                    strip = true,
                    field = true,
                    replayLabel = true,
                    currentLine = true,
                    lineList = false,
                    dugoutButton = controlled,
                    stopPanel = false,
                ),
            )
        }
    }

    @Test
    fun fullMatchShowsScoreboardFieldCurrentLineAndNeitherStripLabelNorList() {
        for (controlled in bothControlStates) {
            val layout = MatchLayout.of(MatchViewMode.FULL_MATCH, fieldShown = true, hasControlledTeam = controlled)

            assertThat(layout).isEqualTo(
                MatchLayout(
                    scoreboard = true,
                    strip = false,
                    field = true,
                    replayLabel = false,
                    currentLine = true,
                    lineList = false,
                    dugoutButton = controlled,
                    stopPanel = false,
                ),
            )
        }
    }

    @Test
    fun fullMatchBeforeTheFieldIsShownKeepsTheCurrentLineAndNeverTheStripOrTheList() {
        val layout = MatchLayout.of(MatchViewMode.FULL_MATCH, fieldShown = false, hasControlledTeam = false)

        assertThat(layout.field).isFalse()
        assertThat(layout.currentLine).isTrue()
        assertThat(layout.strip).isFalse()
        assertThat(layout.replayLabel).isFalse()
        assertThat(layout.lineList).isFalse()
    }

    @Test
    fun theStripIsInEveryCaseOfHighlightsAndInNoCaseOfFullMatch() {
        for (fieldShown in listOf(true, false)) {
            for (controlled in bothControlStates) {
                val highlights = MatchLayout.of(MatchViewMode.HIGHLIGHTS, fieldShown, controlled)
                val fullMatch = MatchLayout.of(MatchViewMode.FULL_MATCH, fieldShown, controlled)

                assertThat(highlights.strip).isTrue()
                assertThat(fullMatch.strip).isFalse()
            }
        }
    }

    @Test
    fun theListIsAbsentWheneverTheFieldIsShown() {
        val modesWithAField = MatchViewMode.entries.filter { it != MatchViewMode.QUICK }
        for (mode in modesWithAField) {
            for (controlled in bothControlStates) {
                val layout = MatchLayout.of(mode, fieldShown = true, hasControlledTeam = controlled)

                assertThat(layout.lineList).isFalse()
            }
        }
    }

    @Test
    fun theQuickMatchShowsScoreboardTheListAndTheStopPanelWithoutStripFieldCurrentLineOrDugoutButton() {
        for (controlled in bothControlStates) {
            val layout = MatchLayout.of(MatchViewMode.QUICK, fieldShown = false, hasControlledTeam = controlled)

            assertThat(layout).isEqualTo(
                MatchLayout(
                    scoreboard = true,
                    strip = false,
                    field = false,
                    replayLabel = false,
                    currentLine = false,
                    lineList = true,
                    dugoutButton = false,
                    stopPanel = true,
                ),
            )
        }
    }

    @Test
    fun onlyTheQuickMatchHasAStopPanel() {
        for (mode in MatchViewMode.entries) {
            val layout = MatchLayout.of(mode, fieldShown = false, hasControlledTeam = true)

            assertThat(layout.stopPanel).isEqualTo(mode == MatchViewMode.QUICK)
        }
    }
}

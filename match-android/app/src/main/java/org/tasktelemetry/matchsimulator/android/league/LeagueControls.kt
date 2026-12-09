package org.tasktelemetry.matchsimulator.android.league

import org.tasktelemetry.matchsimulator.android.selection.MatchViewMode
import org.tasktelemetry.matchsimulator.summary.MatchSummary

interface LeagueControls : LineupControls {

    fun start(kind: LeagueStart)

    fun confirmOverwrite()

    fun cancelOverwrite()

    fun continueSaved()

    fun finishGenerationIntro()

    fun selectTeamGroup(index: Int)

    fun selectTeam(name: String)

    fun openTeamDetail(name: String)

    fun chooseSheetTeam()

    fun requestTeamConfirmation()

    fun cancelTeamConfirmation()

    fun confirmTeam()

    fun openNextMatch()

    fun openLineup()

    fun chooseViewMode(mode: MatchViewMode)

    fun play()

    fun finishMatch(matchKey: String, summary: MatchSummary)

    fun leaveResult()

    fun showRatings()

    fun leaveInstantResult()

    fun abandonMatch()

    fun openSeasonSummary()

    fun startNewSeason()

    fun openStandings()

    fun selectTable(index: Int)

    fun openSquad()

    fun openPlayer(index: Int)

    fun openLineupPlayer(index: Int)

    fun confirmExitWithoutSave()

    fun cancelExit()
}

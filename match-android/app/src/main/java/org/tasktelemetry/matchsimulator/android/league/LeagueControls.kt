package org.tasktelemetry.matchsimulator.android.league

import org.tasktelemetry.matchsimulator.android.selection.MatchViewMode
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingChoice
import org.tasktelemetry.matchsimulator.league.presentation.CupViewMode
import org.tasktelemetry.matchsimulator.summary.MatchSummary

interface LeagueControls : LineupControls {

    fun start(kind: LeagueStart)

    fun confirmOverwrite()

    fun cancelOverwrite()

    fun continueSaved()

    fun selectTeamGroup(index: Int)

    fun selectTeam(name: String)

    fun openTeamDetail(name: String)

    fun chooseSheetTeam()

    fun toggleTracking()

    fun requestTeamConfirmation()

    fun cancelTeamConfirmation()

    fun confirmTeam()

    fun openNextMatch()

    fun openLineup()

    fun chooseViewMode(mode: MatchViewMode)

    fun play()

    fun finishMatch(matchKey: String, summary: MatchSummary)

    fun leaveResult()

    fun continueAfterRoundSales()

    fun continueAfterManagementMessage()

    fun continueAfterTrackedTeams()

    fun continueAfterRecordNews()

    fun openRecords()

    fun requestRecordReset()

    fun confirmRecordReset()

    fun cancelRecordReset()

    fun showRatings()

    fun showAnalysis()

    fun abandonMatch()

    fun openSeasonSummary()

    fun startNewSeason()

    fun continueAfterSeasonStart()

    fun openStandings()

    fun selectTable(index: Int)

    fun openScorers()

    fun openGoalkeepers()

    fun selectLeadersGroup(index: Int)

    fun selectLeadersKind(kind: LeadersKind)

    fun openManagement()

    fun openFinances()

    fun openMarket()

    fun filterMarket(bandLabelIndex: Int, roleLabelIndex: Int)

    fun openMarketPlayer(playerId: Int)

    fun buyPlayer()

    fun listPlayer(percent: Int)

    fun withdrawPlayer()

    fun selectTerm(years: Int)

    fun offerRenewal(years: Int, amountThousands: Int)

    fun reopenTalks()

    fun openCoach()

    fun requestTraining(choice: TrainingChoice)

    fun confirmTraining()

    fun cancelTraining()

    fun openHistory()

    fun openCup()

    fun selectCupView(mode: CupViewMode)

    fun selectCupTurn(index: Int)

    fun openSquad()

    fun openPlayer(index: Int)

    fun openLineupPlayer(index: Int)

    fun openRatedPlayer(teamName: String, playerName: String)

    fun confirmExitWithoutSave()

    fun cancelExit()

    fun confirmSeasonEnd()

    fun cancelSeasonEnd()
}

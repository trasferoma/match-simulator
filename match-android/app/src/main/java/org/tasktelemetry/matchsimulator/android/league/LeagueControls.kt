package org.tasktelemetry.matchsimulator.android.league

import org.tasktelemetry.matchsimulator.android.selection.MatchViewMode
import org.tasktelemetry.matchsimulator.engine.state.Score

interface LeagueControls {

    fun start(kind: LeagueStart)

    fun confirmOverwrite()

    fun cancelOverwrite()

    fun continueSaved()

    fun selectTeam(name: String)

    fun confirmTeam()

    fun openNextMatch()

    fun chooseViewMode(mode: MatchViewMode)

    fun play()

    fun finishMatch(matchKey: String, officialScore: Score)

    fun leaveResult()

    fun abandonMatch()

    fun openStandings()

    fun selectTable(index: Int)

    fun openSquad()

    fun openPlayer(index: Int)

    fun confirmExitWithoutSave()

    fun cancelExit()

    fun back()
}

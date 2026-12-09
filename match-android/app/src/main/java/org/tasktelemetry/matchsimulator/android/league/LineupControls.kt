package org.tasktelemetry.matchsimulator.android.league

import org.tasktelemetry.matchsimulator.coach.human.LineupLetter

interface LineupControls {

    fun chooseFormation(index: Int)

    fun chooseStyle(index: Int)

    fun selectLetter(letter: LineupLetter)

    fun tapPlayer(index: Int)

    fun confirmLineup()

    fun back()
}

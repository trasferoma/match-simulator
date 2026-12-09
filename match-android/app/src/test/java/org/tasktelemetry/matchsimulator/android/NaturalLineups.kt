package org.tasktelemetry.matchsimulator.android

import org.tasktelemetry.matchsimulator.coach.config.CoachConfig
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter
import org.tasktelemetry.matchsimulator.coach.squad.Squad
import org.tasktelemetry.matchsimulator.league.availability.MatchSquad
import org.tasktelemetry.matchsimulator.league.lineup.LineupDesk

object NaturalLineups {

    fun draftFor(squad: Squad): LineupDraft {
        val matchSquad = MatchSquad.of(squad)
        val empty = LineupDesk.openEmpty(matchSquad, CoachConfig.defaults())
        val assignments = assignmentsOf(empty)
        val completed = assignments.fold(empty) { desk, assignment ->
            desk.selectLetter(assignment.second).tapPlayer(assignment.first)
        }
        return completed.completeDraft().orElseThrow()
    }

    fun assignmentsOf(desk: LineupDesk): List<Pair<Int, LineupLetter>> {
        val draft = desk.draft()
        val players = desk.matchSquad().squad().players()
        val remaining = LineupLetter.entries.associateWith { letter -> draft.requiredOf(letter) }.toMutableMap()
        val assignments = mutableListOf<Pair<Int, LineupLetter>>()
        players.forEachIndexed { index, player ->
            val letter = LineupLetter.of(player.role())
            if (takeOne(remaining, letter)) {
                assignments.add(index to letter)
            }
        }
        val assignedIndexes = assignments.map { assignment -> assignment.first }
        players.indices.filter { index -> index !in assignedIndexes }.forEach { index ->
            if (takeOne(remaining, LineupLetter.RESERVE)) {
                assignments.add(index to LineupLetter.RESERVE)
            }
        }
        return assignments
    }

    private fun takeOne(remaining: MutableMap<LineupLetter, Int>, letter: LineupLetter): Boolean {
        val left = remaining.getValue(letter)
        if (left == 0) {
            return false
        }
        remaining[letter] = left - 1
        return true
    }
}

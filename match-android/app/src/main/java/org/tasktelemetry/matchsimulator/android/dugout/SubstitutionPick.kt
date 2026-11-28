package org.tasktelemetry.matchsimulator.android.dugout

import org.tasktelemetry.matchsimulator.dugout.RosterKind

data class SubstitutionPick(val leavingNumber: Int? = null) {

    fun isLeaving(number: Int): Boolean = leavingNumber == number

    fun tapped(kind: RosterKind, number: Int): SubstitutionStep = when (kind) {
        RosterKind.ON_PITCH -> SubstitutionStep.Picking(afterTapOnPitch(number))
        RosterKind.ON_BENCH -> afterTapOnBench(number)
        RosterKind.UNAVAILABLE -> SubstitutionStep.Picking(this)
    }

    private fun afterTapOnPitch(number: Int): SubstitutionPick =
        if (isLeaving(number)) SubstitutionPick() else SubstitutionPick(number)

    private fun afterTapOnBench(number: Int): SubstitutionStep {
        val leaving = leavingNumber ?: return SubstitutionStep.Picking(this)
        return SubstitutionStep.Ready(leaving, number)
    }
}

sealed interface SubstitutionStep {

    data class Picking(val pick: SubstitutionPick) : SubstitutionStep

    data class Ready(val leavingNumber: Int, val enteringNumber: Int) : SubstitutionStep
}

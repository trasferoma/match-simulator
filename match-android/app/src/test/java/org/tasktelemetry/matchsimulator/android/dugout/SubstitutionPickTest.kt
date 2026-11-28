package org.tasktelemetry.matchsimulator.android.dugout

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.tasktelemetry.matchsimulator.dugout.RosterKind

class SubstitutionPickTest {

    @Test
    fun theFirstTapOnAPlayerOnThePitchSelectsHimAsTheOneLeaving() {
        val step = SubstitutionPick().tapped(RosterKind.ON_PITCH, 4)

        assertThat(step).isEqualTo(SubstitutionStep.Picking(SubstitutionPick(4)))
    }

    @Test
    fun aSecondTapOnTheSamePlayerDeselectsHim() {
        val step = SubstitutionPick(4).tapped(RosterKind.ON_PITCH, 4)

        assertThat(step).isEqualTo(SubstitutionStep.Picking(SubstitutionPick()))
    }

    @Test
    fun aTapOnAnotherPlayerOnThePitchMovesTheSelection() {
        val step = SubstitutionPick(4).tapped(RosterKind.ON_PITCH, 7)

        assertThat(step).isEqualTo(SubstitutionStep.Picking(SubstitutionPick(7)))
    }

    @Test
    fun aTapOnTheBenchAfterTheSelectionCompletesTheSubstitution() {
        val step = SubstitutionPick(4).tapped(RosterKind.ON_BENCH, 15)

        assertThat(step).isEqualTo(SubstitutionStep.Ready(4, 15))
    }

    @Test
    fun aTapOnTheBenchWithoutASelectionChangesNothing() {
        val step = SubstitutionPick().tapped(RosterKind.ON_BENCH, 15)

        assertThat(step).isEqualTo(SubstitutionStep.Picking(SubstitutionPick()))
    }

    @Test
    fun aTapOnAnUnavailablePlayerChangesNothing() {
        val step = SubstitutionPick(4).tapped(RosterKind.UNAVAILABLE, 20)

        assertThat(step).isEqualTo(SubstitutionStep.Picking(SubstitutionPick(4)))
    }
}

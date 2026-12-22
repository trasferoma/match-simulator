package org.tasktelemetry.matchsimulator.league.management.morale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.league.management.ApprovalChange;
import org.tasktelemetry.matchsimulator.league.management.ApprovalReason;

class TeamMoraleTest {

    private final MoraleProfile profile = MoraleProfile.defaults();

    @ParameterizedTest
    @CsvSource({"100,-150,0", "900,250,1000", "500,62,562", "500,-150,350", "400,-100,300"})
    void theChangesAreSummedAndCutToTheScaleWithoutAnyLimitOnTheDrop(
            int startTenths, int deltaTenths, int expectedTenths) {
        TeamMorale morale = new TeamMorale(startTenths, 0, 0);
        List<ApprovalChange> changes = List.of(new ApprovalChange(ApprovalReason.MATCH_WON, deltaTenths, List.of()));

        TeamMorale applied = morale.applying(changes, profile);

        assertThat(applied.valueTenths()).isEqualTo(expectedTenths);
    }

    @ParameterizedTest
    @CsvSource({"100,-150,0", "900,250,1000", "500,-20,480", "500,20,520"})
    void aDirectShiftIsSummedAndCutToTheScaleLeavingTheStreaks(int startTenths, int deltaTenths, int expectedTenths) {
        TeamMorale morale = new TeamMorale(startTenths, 3, 0);

        TeamMorale shifted = morale.shiftedBy(deltaTenths, profile);

        assertThat(shifted).isEqualTo(new TeamMorale(expectedTenths, 3, 0));
    }

    @Test
    void severalChangesAreSummedAndTheStreaksStayAsTheyWere() {
        TeamMorale morale = new TeamMorale(500, 3, 0);
        ApprovalChange won = new ApprovalChange(ApprovalReason.MATCH_WON, 62, List.of());
        ApprovalChange surprise = new ApprovalChange(ApprovalReason.MATCH_WON, 20, List.of());

        TeamMorale applied = morale.applying(List.of(won, surprise), profile);

        assertThat(applied).isEqualTo(new TeamMorale(582, 3, 0));
    }

    @Test
    void theOpeningIsTheNeutralValueWithNoStreaks() {
        assertThat(TeamMorale.opening()).isEqualTo(new TeamMorale(500, 0, 0));
    }

    @Test
    void bothStreaksRunningAtTheSameTimeAreRejected() {
        assertThatThrownBy(() -> new TeamMorale(500, 1, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("streaks");
    }

    @Test
    void aNegativeValueIsRejected() {
        assertThatThrownBy(() -> new TeamMorale(-1, 0, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("negative");
    }
}

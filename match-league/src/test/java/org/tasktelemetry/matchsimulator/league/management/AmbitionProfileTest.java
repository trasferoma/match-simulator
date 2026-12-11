package org.tasktelemetry.matchsimulator.league.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.Ambition;

class AmbitionProfileTest {

    private final AmbitionProfile profile = AmbitionProfile.defaults();

    @Test
    void aGroupOfTwentySplitsInTitleHighTableMidTableAndSurvival() {
        List<Ambition> ambitions = ambitionsOfGroupOf(20);

        assertThat(ambitions.subList(0, 2)).containsOnly(Ambition.TITLE);
        assertThat(ambitions.subList(2, 6)).containsOnly(Ambition.HIGH_TABLE);
        assertThat(ambitions.subList(6, 14)).containsOnly(Ambition.MID_TABLE);
        assertThat(ambitions.subList(14, 20)).containsOnly(Ambition.SURVIVAL);
    }

    @Test
    void aGroupOfEightHasOneTitleOneHighTableFourMidTableAndTwoSurvival() {
        assertThat(ambitionsOfGroupOf(8)).containsExactly(Ambition.TITLE, Ambition.HIGH_TABLE, Ambition.MID_TABLE,
                Ambition.MID_TABLE, Ambition.MID_TABLE, Ambition.MID_TABLE, Ambition.SURVIVAL, Ambition.SURVIVAL);
    }

    @Test
    void aGroupOfSixHasOneTitleOneHighTableTwoMidTableAndTwoSurvival() {
        assertThat(ambitionsOfGroupOf(6)).containsExactly(Ambition.TITLE, Ambition.HIGH_TABLE, Ambition.MID_TABLE,
                Ambition.MID_TABLE, Ambition.SURVIVAL, Ambition.SURVIVAL);
    }

    @Test
    void aGroupOfFourHasOneTitleNoHighTableTwoMidTableAndOneSurvival() {
        assertThat(ambitionsOfGroupOf(4)).containsExactly(Ambition.TITLE, Ambition.MID_TABLE, Ambition.MID_TABLE,
                Ambition.SURVIVAL);
    }

    @Test
    void theFirstPositionAlwaysFightsForTheTitleWhateverTheSizeOfTheGroup() {
        List<Integer> sizes = List.of(1, 2, 3, 4, 6, 8, 10, 20, 38);

        for (int groupSize : sizes) {
            assertThat(profile.ambitionAt(1, groupSize)).as("group of " + groupSize).isEqualTo(Ambition.TITLE);
        }
    }

    @Test
    void theAmbitionNeverRaisesGoingDownTheTableWhateverTheSizeOfTheGroup() {
        for (int groupSize = 1; groupSize <= 40; groupSize++) {
            List<Ambition> ambitions = ambitionsOfGroupOf(groupSize);
            for (int position = 1; position < groupSize; position++) {
                int current = ambitions.get(position - 1).ordinal();
                int next = ambitions.get(position).ordinal();
                assertThat(next).as("group of " + groupSize + ", position " + position).isGreaterThanOrEqualTo(current);
            }
        }
    }

    @Test
    void thePositionMustBeInsideTheGroup() {
        assertThatIllegalArgumentException().isThrownBy(() -> profile.ambitionAt(0, 20))
                .withMessageContaining("found 0");
        assertThatIllegalArgumentException().isThrownBy(() -> profile.ambitionAt(21, 20))
                .withMessageContaining("found 21");
    }

    @Test
    void theSharesMustGrowFromTheTitleToTheMidTableInsideTheWholeGroup() {
        assertThatIllegalArgumentException().isThrownBy(() -> new AmbitionProfile(0, 30, 70));
        assertThatIllegalArgumentException().isThrownBy(() -> new AmbitionProfile(30, 30, 70));
        assertThatIllegalArgumentException().isThrownBy(() -> new AmbitionProfile(10, 70, 70));
        assertThatIllegalArgumentException().isThrownBy(() -> new AmbitionProfile(10, 30, 100));
    }

    private List<Ambition> ambitionsOfGroupOf(int groupSize) {
        return IntStream.rangeClosed(1, groupSize)
                .mapToObj(position -> profile.ambitionAt(position, groupSize))
                .toList();
    }
}

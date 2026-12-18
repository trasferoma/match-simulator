package org.tasktelemetry.matchsimulator.league.management.message;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ManagementMessageProfileTest {

    private static final double SURPRISE = 0.75;
    private static final double LEAGUE_FACTOR = 0.90;
    private static final double CUP_FACTOR = 1.3;
    private static final int GAP = 10;
    private static final int ROUNDS = 5;

    @Test
    void theDefaultsAreValid() {
        ManagementMessageProfile profile = ManagementMessageProfile.defaults();

        assertThat(profile).isEqualTo(new ManagementMessageProfile(SURPRISE, LEAGUE_FACTOR, CUP_FACTOR, GAP, ROUNDS));
    }

    @ParameterizedTest
    @ValueSource(doubles = {0, -0.1, 1.01, Double.NaN, Double.POSITIVE_INFINITY})
    void aMatchSurpriseOutsideZeroExcludedAndOneIsRejected(double surprise) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ManagementMessageProfile(surprise, LEAGUE_FACTOR, CUP_FACTOR, GAP, ROUNDS))
                .withMessageContaining("match minimum surprise");
    }

    @Test
    void aMatchSurpriseOfOneIsAccepted() {
        ManagementMessageProfile profile = new ManagementMessageProfile(1, LEAGUE_FACTOR, CUP_FACTOR, GAP, ROUNDS);

        assertThat(profile.matchMinSurprise()).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0, -1, Double.NaN, Double.POSITIVE_INFINITY})
    void aLeagueFactorNotFiniteOrNotPositiveIsRejected(double factor) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ManagementMessageProfile(SURPRISE, factor, CUP_FACTOR, GAP, ROUNDS))
                .withMessageContaining("league milestone minimum factor");
    }

    @ParameterizedTest
    @ValueSource(doubles = {0, -1, Double.NaN, Double.POSITIVE_INFINITY})
    void aCupFactorNotFiniteOrNotPositiveIsRejected(double factor) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ManagementMessageProfile(SURPRISE, LEAGUE_FACTOR, factor, GAP, ROUNDS))
                .withMessageContaining("cup milestone minimum factor");
    }

    @Test
    void aCupFactorBelowTheLeagueOneIsRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ManagementMessageProfile(SURPRISE, 1.2, 1.1, GAP, ROUNDS))
                .withMessageContaining("must not be below the league one");
    }

    @Test
    void aCupFactorEqualToTheLeagueOneIsAccepted() {
        ManagementMessageProfile profile = new ManagementMessageProfile(SURPRISE, 1.2, 1.2, GAP, ROUNDS);

        assertThat(profile.cupMilestoneMinFactor()).isEqualTo(1.2);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -3})
    void aLeaderGapBelowOneIsRejected(int gap) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ManagementMessageProfile(SURPRISE, LEAGUE_FACTOR, CUP_FACTOR, gap, ROUNDS))
                .withMessageContaining("leader minimum gap");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -3})
    void leaderRoundsBelowOneAreRejected(int rounds) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ManagementMessageProfile(SURPRISE, LEAGUE_FACTOR, CUP_FACTOR, GAP, rounds))
                .withMessageContaining("leader minimum rounds");
    }
}

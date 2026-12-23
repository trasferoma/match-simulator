package org.tasktelemetry.matchsimulator.league.economy.clubsize;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.economy.ClubSize;
import org.tasktelemetry.matchsimulator.league.economy.ClubSizeTrack;

class ClubSizeReviewTest {

    private static final ClubSeasonOutcome OUTCOME = new ClubSeasonOutcome(5, 5, 2, false, false);
    private static final ClubSizeVerdict GROWN = new ClubSizeVerdict(ClubSize.SMALL, ClubSize.MEDIUM,
            ClubSizeChangeReason.UNEXPECTED_PROMOTION, ClubSizeTrack.none(), OUTCOME);
    private static final ClubSizeVerdict SHRUNK = new ClubSizeVerdict(ClubSize.LARGE, ClubSize.MEDIUM,
            ClubSizeChangeReason.LONG_STAY_IN_LOWEST_SERIES, ClubSizeTrack.none(), OUTCOME);
    private static final ClubSizeVerdict STILL = new ClubSizeVerdict(ClubSize.MEDIUM, ClubSize.MEDIUM,
            ClubSizeChangeReason.UNCHANGED, new ClubSizeTrack(1, 0), OUTCOME);

    private static ClubSizeReview review() {
        Map<String, ClubSizeVerdict> verdicts = new LinkedHashMap<>();
        verdicts.put("zeta", SHRUNK);
        verdicts.put("alfa", STILL);
        verdicts.put("beta", GROWN);
        return new ClubSizeReview(verdicts);
    }

    @Test
    void theChangesAreOnlyTheVerdictsWithAChangeInInsertionOrder() {
        assertThat(review().changes()).containsExactly(Map.entry("zeta", SHRUNK), Map.entry("beta", GROWN));
    }

    @Test
    void aTeamWithoutChangeOrMissingHasNoChange() {
        ClubSizeReview review = review();

        assertThat(review.changeOf("alfa")).isEmpty();
        assertThat(review.changeOf("missing")).isEmpty();
        assertThat(review.changeOf("beta")).contains(GROWN);
    }

    @Test
    void theVerdictOfATeamWithoutChangeIsStillThere() {
        ClubSizeReview review = review();

        assertThat(review.verdictOf("alfa")).contains(STILL);
        assertThat(review.verdictOf("missing")).isEmpty();
    }

    @Test
    void theReviewKeepsACopyThatCannotBeModified() {
        Map<String, ClubSizeVerdict> verdicts = new LinkedHashMap<>();
        verdicts.put("beta", GROWN);
        ClubSizeReview review = new ClubSizeReview(verdicts);
        verdicts.clear();

        assertThat(review.verdictByTeam()).containsOnlyKeys("beta");
        assertThatThrownBy(() -> review.verdictByTeam().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void theEmptyReviewHasNoVerdicts() {
        assertThat(ClubSizeReview.none().verdictByTeam()).isEmpty();
        assertThat(ClubSizeReview.none().changes()).isEmpty();
    }

    @Test
    void aMissingReviewIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> new ClubSizeReview(null));
    }

    @Test
    void aVerdictWithAReasonThatContradictsTheSizesIsRejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> new ClubSizeVerdict(ClubSize.SMALL, ClubSize.MEDIUM,
                ClubSizeChangeReason.UNCHANGED, ClubSizeTrack.none(), OUTCOME));
        assertThatIllegalArgumentException().isThrownBy(() -> new ClubSizeVerdict(ClubSize.SMALL, ClubSize.SMALL,
                ClubSizeChangeReason.UNEXPECTED_PROMOTION, ClubSizeTrack.none(), OUTCOME));
    }

    @Test
    void aVerdictThatJumpsTwoStepsIsRejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> new ClubSizeVerdict(ClubSize.SMALL, ClubSize.LARGE,
                ClubSizeChangeReason.FAR_ABOVE_EXPECTATIONS, ClubSizeTrack.none(), OUTCOME));
    }
}

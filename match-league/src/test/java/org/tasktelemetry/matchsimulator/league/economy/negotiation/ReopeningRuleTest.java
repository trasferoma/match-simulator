package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ReopeningRuleTest {

    private static final int ROUND_COUNT = 38;

    private final ReopeningRule rule = ReopeningRule.of(NegotiationProfile.defaults().reopening());

    private RenewalTalks talksBrokenToReopenAfter(int reopenRound) {
        return NegotiationSamples.openTalks().broken(reopenRound);
    }

    @Test
    void theReopeningRoundIsTheClosedRoundsPlusTheWait() {
        assertThat(rule.reopenAfterRounds(0)).isEqualTo(4);
        assertThat(rule.reopenAfterRounds(10)).isEqualTo(14);
    }

    @Test
    void brokenTalksCanBeReopenedOnceTheClosedRoundsReachTheReopeningRound() {
        RenewalTalks talks = talksBrokenToReopenAfter(14);

        assertThat(rule.canReopenNow(talks, 13, ROUND_COUNT)).isFalse();
        assertThat(rule.canReopenNow(talks, 14, ROUND_COUNT)).isTrue();
        assertThat(rule.canReopenNow(talks, 20, ROUND_COUNT)).isTrue();
    }

    @Test
    void theSeasonBeingOverMeansTheTalksCannotBeReopened() {
        RenewalTalks talks = talksBrokenToReopenAfter(34);

        assertThat(rule.canReopenNow(talks, 37, ROUND_COUNT)).isTrue();
        assertThat(rule.canReopenNow(talks, 38, ROUND_COUNT)).isFalse();
    }

    @Test
    void talksThatAreNotBrokenCannotBeReopened() {
        RenewalTalks open = NegotiationSamples.openTalks();
        RenewalTalks closed = talksBrokenToReopenAfter(5).closed();

        assertThat(rule.canReopenNow(open, 20, ROUND_COUNT)).isFalse();
        assertThat(rule.canReopenNow(closed, 20, ROUND_COUNT)).isFalse();
    }

    @Test
    void talksCanEverBeReopenedWhenTheReopeningRoundFallsBeforeTheEnd() {
        assertThat(rule.canEverReopen(talksBrokenToReopenAfter(14), ROUND_COUNT)).isTrue();
        assertThat(rule.canEverReopen(talksBrokenToReopenAfter(37), ROUND_COUNT)).isTrue();
    }

    @Test
    void talksCanNeverBeReopenedWhenTheReopeningRoundIsTheEndOrLater() {
        assertThat(rule.canEverReopen(talksBrokenToReopenAfter(38), ROUND_COUNT)).isFalse();
        assertThat(rule.canEverReopen(talksBrokenToReopenAfter(40), ROUND_COUNT)).isFalse();
    }

    @Test
    void aBreakAtRoundThirtySixOfThirtyEightIsNeverReopenable() {
        int reopenRound = rule.reopenAfterRounds(36);
        RenewalTalks talks = talksBrokenToReopenAfter(reopenRound);

        assertThat(rule.canEverReopen(talks, ROUND_COUNT)).isFalse();
        assertThat(rule.canReopenNow(talks, 37, ROUND_COUNT)).isFalse();
    }

    @Test
    void talksThatAreNotBrokenCanNeverBeReopened() {
        RenewalTalks open = NegotiationSamples.openTalks();

        assertThat(rule.canEverReopen(open, ROUND_COUNT)).isFalse();
    }
}

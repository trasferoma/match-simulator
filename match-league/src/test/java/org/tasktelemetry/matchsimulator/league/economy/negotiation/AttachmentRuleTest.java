package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.economy.DemandMotive;
import org.tasktelemetry.matchsimulator.league.economy.DemandReason;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

class AttachmentRuleTest {

    private static final PlayerKey ROSSI = new PlayerKey("Reds", "Rossi");
    private static final PlayerKey VERDI = new PlayerKey("Reds", "Verdi");
    private static final int NEUTRAL_PLAYED = 50;
    private static final int NEUTRAL_GAP = 15;

    private final AttachmentRule rule = AttachmentRule.of(NegotiationProfile.defaults().attachment());

    @Test
    void aPlayerWhoPlayedHalfOfTheAvailableMinutesHasNoPlayingTimeMotive() {
        AttachmentBook book = bookOf(NEUTRAL_PLAYED, NEUTRAL_GAP);

        assertThat(rule.motivesFor(book, ROSSI)).isEmpty();
        assertThat(rule.totalPointsFor(book, ROSSI)).isZero();
    }

    @Test
    void aPlayerWhoPlayedEverythingIsARegularStarterWithMinusFivePoints() {
        AttachmentBook book = bookOf(100, NEUTRAL_GAP);

        assertThat(rule.motivesFor(book, ROSSI)).containsExactly(motive(DemandReason.REGULAR_STARTER, -5));
        assertThat(rule.totalPointsFor(book, ROSSI)).isEqualTo(-5);
    }

    @Test
    void aPlayerWhoNeverPlayedWantsMoreWithPlusFivePoints() {
        AttachmentBook book = bookOf(0, NEUTRAL_GAP);

        assertThat(rule.motivesFor(book, ROSSI)).containsExactly(motive(DemandReason.LITTLE_PLAYING_TIME, 5));
        assertThat(rule.totalPointsFor(book, ROSSI)).isEqualTo(5);
    }

    @Test
    void thePlayingTimePointsAreLinearBetweenTheNeutralShareAndTheExtremes() {
        assertThat(rule.totalPointsFor(bookOf(90, NEUTRAL_GAP), ROSSI)).isEqualTo(-4);
        assertThat(rule.totalPointsFor(bookOf(75, NEUTRAL_GAP), ROSSI)).isEqualTo(-2);
        assertThat(rule.totalPointsFor(bookOf(60, NEUTRAL_GAP), ROSSI)).isEqualTo(-1);
        assertThat(rule.totalPointsFor(bookOf(40, NEUTRAL_GAP), ROSSI)).isEqualTo(1);
        assertThat(rule.totalPointsFor(bookOf(25, NEUTRAL_GAP), ROSSI)).isEqualTo(3);
        assertThat(rule.totalPointsFor(bookOf(10, NEUTRAL_GAP), ROSSI)).isEqualTo(4);
    }

    @Test
    void aPlayerAtOrBelowTheComfortableGapFeelsAtHomeWithMinusFivePoints() {
        AttachmentBook atTheThreshold = bookOf(NEUTRAL_PLAYED, 5);
        AttachmentBook farBelow = bookOf(NEUTRAL_PLAYED, -30);

        assertThat(rule.motivesFor(atTheThreshold, ROSSI)).containsExactly(
                motive(DemandReason.COMFORTABLE_IN_TEAM, -5));
        assertThat(rule.motivesFor(farBelow, ROSSI)).containsExactly(motive(DemandReason.COMFORTABLE_IN_TEAM, -5));
        assertThat(rule.totalPointsFor(farBelow, ROSSI)).isEqualTo(-5);
    }

    @Test
    void aPlayerAtOrAboveTheOutgrownGapThinksHeIsWorthMoreWithPlusFivePoints() {
        AttachmentBook atTheThreshold = bookOf(NEUTRAL_PLAYED, 25);
        AttachmentBook farAbove = bookOf(NEUTRAL_PLAYED, 60);

        assertThat(rule.motivesFor(atTheThreshold, ROSSI)).containsExactly(motive(DemandReason.OUTGROWN_TEAM, 5));
        assertThat(rule.motivesFor(farAbove, ROSSI)).containsExactly(motive(DemandReason.OUTGROWN_TEAM, 5));
        assertThat(rule.totalPointsFor(farAbove, ROSSI)).isEqualTo(5);
    }

    @Test
    void theLevelPointsAreLinearBetweenTheTwoThresholds() {
        assertThat(rule.totalPointsFor(bookOf(NEUTRAL_PLAYED, 10), ROSSI)).isEqualTo(-2);
        assertThat(rule.totalPointsFor(bookOf(NEUTRAL_PLAYED, 15), ROSSI)).isZero();
        assertThat(rule.totalPointsFor(bookOf(NEUTRAL_PLAYED, 20), ROSSI)).isEqualTo(3);
        assertThat(rule.totalPointsFor(bookOf(NEUTRAL_PLAYED, 23), ROSSI)).isEqualTo(4);
    }

    @Test
    void theMidpointOfTheLevelGapHasNoMotive() {
        AttachmentBook book = bookOf(NEUTRAL_PLAYED, NEUTRAL_GAP);

        assertThat(rule.motivesFor(book, ROSSI)).isEmpty();
    }

    @Test
    void theTotalGoesFromMinusTenToPlusTen() {
        AttachmentBook mostAttached = bookOf(100, -30);
        AttachmentBook leastAttached = bookOf(0, 40);

        assertThat(rule.totalPointsFor(mostAttached, ROSSI)).isEqualTo(-10);
        assertThat(rule.totalPointsFor(leastAttached, ROSSI)).isEqualTo(10);
    }

    @Test
    void bothIngredientsGiveTheirMotivesInTheOrderOfTheReasons() {
        AttachmentBook book = bookOf(100, 40);

        List<DemandMotive> motives = rule.motivesFor(book, ROSSI);

        assertThat(motives).containsExactly(motive(DemandReason.REGULAR_STARTER, -5),
                motive(DemandReason.OUTGROWN_TEAM, 5));
        assertThat(rule.totalPointsFor(book, ROSSI)).isZero();
    }

    @Test
    void aPlayerWithoutAnEntryHasNoMotivesAndNoPoints() {
        AttachmentBook book = bookOf(100, 40);

        assertThat(rule.motivesFor(book, VERDI)).isEmpty();
        assertThat(rule.totalPointsFor(book, VERDI)).isZero();
        assertThat(rule.motivesFor(AttachmentBook.EMPTY, ROSSI)).isEmpty();
        assertThat(rule.totalPointsFor(AttachmentBook.EMPTY, ROSSI)).isZero();
    }

    @Test
    void theValuesComeFromTheProfile() {
        AttachmentProfile profile = new AttachmentProfile(40, 8, 10, 30, 6, 90);
        AttachmentRule customRule = AttachmentRule.of(profile);

        assertThat(customRule.totalPointsFor(bookOf(100, 20), ROSSI)).isEqualTo(-8);
        assertThat(customRule.totalPointsFor(bookOf(0, 20), ROSSI)).isEqualTo(8);
        assertThat(customRule.totalPointsFor(bookOf(40, 40), ROSSI)).isEqualTo(6);
        assertThat(customRule.totalPointsFor(bookOf(40, 0), ROSSI)).isEqualTo(-6);
    }

    @Test
    void theSameInputGivesTheSameAnswer() {
        AttachmentBook book = bookOf(73, 17);

        assertThat(rule.motivesFor(book, ROSSI)).isEqualTo(rule.motivesFor(book, ROSSI));
        assertThat(rule.totalPointsFor(book, ROSSI)).isEqualTo(rule.totalPointsFor(book, ROSSI));
    }

    @Test
    void theNullInputsAreRefused() {
        AttachmentBook book = bookOf(NEUTRAL_PLAYED, NEUTRAL_GAP);

        assertThatNullPointerException().isThrownBy(() -> AttachmentRule.of(null));
        assertThatNullPointerException().isThrownBy(() -> rule.motivesFor(null, ROSSI));
        assertThatNullPointerException().isThrownBy(() -> rule.motivesFor(book, null));
        assertThatNullPointerException().isThrownBy(() -> rule.totalPointsFor(null, ROSSI));
        assertThatNullPointerException().isThrownBy(() -> rule.totalPointsFor(book, null));
    }

    private static AttachmentBook bookOf(int playedPercent, int levelGapPercent) {
        Map<PlayerKey, Attachment> entries = new LinkedHashMap<>();
        entries.put(ROSSI, new Attachment(playedPercent, levelGapPercent));
        return AttachmentBook.of(entries);
    }

    private static DemandMotive motive(DemandReason reason, int percent) {
        return new DemandMotive(reason, percent);
    }
}

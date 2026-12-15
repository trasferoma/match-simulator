package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PatienceRuleTest {

    private final PatienceRule rule = PatienceRule.of(NegotiationProfile.defaults().patience());

    @Test
    void theInitialPatienceIsThreeWithoutAttachment() {
        assertThat(rule.initialFor(0)).isEqualTo(3);
    }

    @Test
    void aPlayerAttachedToTheTeamHasOnePatienceMoreFromTheThreshold() {
        assertThat(rule.initialFor(-5)).isEqualTo(4);
        assertThat(rule.initialFor(-10)).isEqualTo(4);
        assertThat(rule.initialFor(-4)).isEqualTo(3);
    }

    @Test
    void aPlayerWhoOutgrewTheTeamHasOnePatienceLessFromTheThreshold() {
        assertThat(rule.initialFor(5)).isEqualTo(2);
        assertThat(rule.initialFor(10)).isEqualTo(2);
        assertThat(rule.initialFor(4)).isEqualTo(3);
    }

    @Test
    void theInitialPatienceIsNeverBelowOne() {
        PatienceProfile shortPatience = new PatienceProfile(1, 1, 1, 5, 2, 1);
        PatienceRule shortRule = PatienceRule.of(shortPatience);

        assertThat(shortRule.initialFor(10)).isEqualTo(1);
        assertThat(shortRule.initialFor(0)).isEqualTo(1);
    }

    @Test
    void threeOrMoreIsAvailableTwoIsImpatientOneIsTired() {
        assertThat(rule.moodOf(4)).isEqualTo(TalksMood.AVAILABLE);
        assertThat(rule.moodOf(3)).isEqualTo(TalksMood.AVAILABLE);
        assertThat(rule.moodOf(2)).isEqualTo(TalksMood.IMPATIENT);
        assertThat(rule.moodOf(1)).isEqualTo(TalksMood.TIRED);
    }

    @Test
    void noPatienceLeftIsStillTired() {
        assertThat(rule.moodOf(0)).isEqualTo(TalksMood.TIRED);
    }

    @Test
    void theMoodThresholdsComeFromTheProfile() {
        PatienceProfile patient = new PatienceProfile(5, 1, 1, 5, 4, 2);
        PatienceRule patientRule = PatienceRule.of(patient);

        assertThat(patientRule.moodOf(5)).isEqualTo(TalksMood.AVAILABLE);
        assertThat(patientRule.moodOf(4)).isEqualTo(TalksMood.IMPATIENT);
        assertThat(patientRule.moodOf(3)).isEqualTo(TalksMood.IMPATIENT);
        assertThat(patientRule.moodOf(2)).isEqualTo(TalksMood.TIRED);
    }
}

package org.tasktelemetry.matchsimulator.league.history;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.leaders.GroupPodium;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.transition.CupResultKind;
import org.tasktelemetry.matchsimulator.league.transition.CupSummary;

class SeasonRecordTest {

    @Test
    void aRecordKeepsNumberRatingsAndOutcome() {
        CupSummary noCup = new CupSummary(CupResultKind.NOT_IN_CUP, 0, 0);
        Optional<UserSeasonOutcome> outcome = Optional.of(new UserSeasonOutcome("B", 4, noCup));

        SeasonRecord record = new SeasonRecord(2, RatingLedger.EMPTY, outcome);

        assertThat(record.seasonNumber()).isEqualTo(2);
        assertThat(record.ratings()).isEqualTo(RatingLedger.EMPTY);
        assertThat(record.userOutcome()).isEqualTo(outcome);
    }

    @Test
    void aRecordWithoutOutcomeIsAccepted() {
        SeasonRecord record = new SeasonRecord(1, RatingLedger.EMPTY, Optional.empty());

        assertThat(record.userOutcome()).isEmpty();
    }

    @Test
    void aNumberBelowOneIsRejected() {
        assertThatThrownBy(() -> new SeasonRecord(0, RatingLedger.EMPTY, Optional.empty()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("record season number starts from 1, was 0");
    }

    @Test
    void missingComponentsAreRejectedIncludingTheOptional() {
        assertThatNullPointerException()
                .isThrownBy(() -> new SeasonRecord(1, null, Optional.empty()))
                .withMessage("record ratings must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new SeasonRecord(1, RatingLedger.EMPTY, null))
                .withMessage("record user outcome must not be null");
    }

    @Test
    void aRecordBuiltWithoutPodiumsHasNoPodiums() {
        SeasonRecord record = new SeasonRecord(1, RatingLedger.EMPTY, Optional.empty());

        assertThat(record.podiums()).isEqualTo(SeasonPodiums.none());
        assertThat(record.podiums().groups()).isEmpty();
    }

    @Test
    void aRecordKeepsTheGivenPodiums() {
        GroupPodium groupPodium = new GroupPodium("A", 1, List.of(), List.of());
        SeasonPodiums podiums = new SeasonPodiums(List.of(groupPodium));

        SeasonRecord record = new SeasonRecord(1, RatingLedger.EMPTY, Optional.empty(), podiums);

        assertThat(record.podiums()).isEqualTo(podiums);
    }

    @Test
    void missingPodiumsAreRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> new SeasonRecord(1, RatingLedger.EMPTY, Optional.empty(), null))
                .withMessage("record podiums must not be null");
    }
}

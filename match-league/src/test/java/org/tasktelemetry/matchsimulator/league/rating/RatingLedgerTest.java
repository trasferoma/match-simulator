package org.tasktelemetry.matchsimulator.league.rating;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.OptionalInt;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.summary.PlayerRating;

class RatingLedgerTest {

    private static final int MINIMUM_MINUTES = 20;
    private static final PlayerId REDS_ROSSI = PlayerId.of(1);
    private static final PlayerId REDS_BIANCHI = PlayerId.of(2);
    private static final PlayerId REDS_VERDI = PlayerId.of(3);
    private static final PlayerId BLUES_ROSSI = PlayerId.of(4);
    private static final PlayerId BLUES_VERDI = PlayerId.of(5);
    private static final List<PlayerId> REDS = List.of(REDS_ROSSI, REDS_BIANCHI, REDS_VERDI);
    private static final List<PlayerId> BLUES = List.of(BLUES_ROSSI, BLUES_VERDI);

    private static RatingLedger with(RatingLedger ledger, PlayerId id, int minutes, int tenths) {
        PlayerRating rating = new PlayerRating("team", "player", Role.MIDFIELDER, minutes, tenths);
        SeasonPerformance singleMatch = SeasonPerformance.ofMatch(rating);
        return ledger.withPerformance(id, singleMatch);
    }

    @Test
    void playersWithTheSameNameInDifferentTeamsAreKeptApart() {
        RatingLedger withReds = with(RatingLedger.EMPTY, REDS_ROSSI, 90, 60);
        RatingLedger ledger = with(withReds, BLUES_ROSSI, 90, 80);

        assertThat(ledger.entries()).hasSize(2);
        assertThat(ledger.performanceOf(REDS_ROSSI).orElseThrow().averageTenths()).isEqualTo(60);
        assertThat(ledger.performanceOf(BLUES_ROSSI).orElseThrow().averageTenths()).isEqualTo(80);
    }

    @Test
    void theAverageIsRoundedHalfUpToTheTenth() {
        RatingLedger first = with(RatingLedger.EMPTY, REDS_ROSSI, 1, 60);
        RatingLedger ledger = with(first, REDS_ROSSI, 1, 61);

        SeasonPerformance performance = ledger.performanceOf(REDS_ROSSI).orElseThrow();
        assertThat(performance.averageTenths()).isEqualTo(61);
    }

    @Test
    void theAverageWeighsEveryRatingOnItsMinutes() {
        RatingLedger first = with(RatingLedger.EMPTY, REDS_ROSSI, 90, 60);
        RatingLedger ledger = with(first, REDS_ROSSI, 30, 100);

        SeasonPerformance performance = ledger.performanceOf(REDS_ROSSI).orElseThrow();
        assertThat(performance).isEqualTo(new SeasonPerformance(2, 120, 8400));
        assertThat(performance.averageTenths()).isEqualTo(70);
    }

    @Test
    void theTeamMeanWeighsOnMinutesAndCountsOnlyThePlayersOfThatTeam() {
        RatingLedger first = with(RatingLedger.EMPTY, REDS_ROSSI, 90, 60);
        RatingLedger second = with(first, REDS_BIANCHI, 30, 100);
        RatingLedger ledger = with(second, BLUES_VERDI, 90, 30);

        assertThat(ledger.teamMeanTenths(REDS, MINIMUM_MINUTES)).isEqualTo(OptionalInt.of(70));
        assertThat(ledger.teamMeanTenths(BLUES, MINIMUM_MINUTES)).isEqualTo(OptionalInt.of(30));
    }

    @Test
    void theTeamMeanIsRoundedHalfUpToTheTenth() {
        RatingLedger first = with(RatingLedger.EMPTY, REDS_ROSSI, 1, 60);
        RatingLedger second = with(first, REDS_BIANCHI, 1, 61);
        RatingLedger ledger = with(second, REDS_VERDI, 1, 61);

        assertThat(ledger.teamMeanTenths(REDS, 1)).isEqualTo(OptionalInt.of(61));
    }

    @Test
    void aTeamWithNoPlayerAtOrAboveTheMinimumHasNoMean() {
        RatingLedger ledger = with(RatingLedger.EMPTY, REDS_ROSSI, 19, 60);

        assertThat(ledger.teamMeanTenths(REDS, MINIMUM_MINUTES)).isEmpty();
        assertThat(ledger.teamMeanTenths(List.of(), MINIMUM_MINUTES)).isEmpty();
        assertThat(RatingLedger.EMPTY.teamMeanTenths(REDS, MINIMUM_MINUTES)).isEmpty();
    }
}

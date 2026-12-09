package org.tasktelemetry.matchsimulator.league.rating;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.OptionalInt;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.summary.MatchRatings;
import org.tasktelemetry.matchsimulator.summary.PlayerRating;

class RatingLedgerTest {

    private static final int MINIMUM_MINUTES = 20;

    private static PlayerRating rating(String team, String player, int minutes, int tenths) {
        return new PlayerRating(team, player, Role.MIDFIELDER, minutes, tenths);
    }

    private static MatchRatings homeOnly(PlayerRating... ratings) {
        return new MatchRatings(List.of(ratings), List.of());
    }

    @Test
    void playersWithTheSameNameInDifferentTeamsAreKeptApart() {
        MatchRatings match = new MatchRatings(
                List.of(rating("Reds", "Rossi", 90, 60)),
                List.of(rating("Blues", "Rossi", 90, 80)));

        RatingLedger ledger = RatingLedger.EMPTY.withMatch(match);

        assertThat(ledger.entries()).hasSize(2);
        assertThat(ledger.performanceOf(new PlayerKey("Reds", "Rossi")).orElseThrow().averageTenths())
                .isEqualTo(60);
        assertThat(ledger.performanceOf(new PlayerKey("Blues", "Rossi")).orElseThrow().averageTenths())
                .isEqualTo(80);
    }

    @Test
    void theAverageIsRoundedHalfUpToTheTenth() {
        MatchRatings first = homeOnly(rating("Reds", "Rossi", 1, 60));
        MatchRatings second = homeOnly(rating("Reds", "Rossi", 1, 61));

        RatingLedger ledger = RatingLedger.EMPTY.withMatch(first).withMatch(second);

        SeasonPerformance performance = ledger.performanceOf(new PlayerKey("Reds", "Rossi")).orElseThrow();
        assertThat(performance.averageTenths()).isEqualTo(61);
    }

    @Test
    void theAverageWeighsEveryRatingOnItsMinutes() {
        MatchRatings first = homeOnly(rating("Reds", "Rossi", 90, 60));
        MatchRatings second = homeOnly(rating("Reds", "Rossi", 30, 100));

        RatingLedger ledger = RatingLedger.EMPTY.withMatch(first).withMatch(second);

        SeasonPerformance performance = ledger.performanceOf(new PlayerKey("Reds", "Rossi")).orElseThrow();
        assertThat(performance).isEqualTo(new SeasonPerformance(2, 120, 8400));
        assertThat(performance.averageTenths()).isEqualTo(70);
    }

    @Test
    void theTeamMeanWeighsOnMinutesAndCountsOnlyThePlayersOfThatTeam() {
        MatchRatings match = new MatchRatings(
                List.of(rating("Reds", "Rossi", 90, 60), rating("Reds", "Bianchi", 30, 100)),
                List.of(rating("Blues", "Verdi", 90, 30)));

        RatingLedger ledger = RatingLedger.EMPTY.withMatch(match);

        assertThat(ledger.teamMeanTenths("Reds", MINIMUM_MINUTES)).isEqualTo(OptionalInt.of(70));
        assertThat(ledger.teamMeanTenths("Blues", MINIMUM_MINUTES)).isEqualTo(OptionalInt.of(30));
    }

    @Test
    void theTeamMeanIsRoundedHalfUpToTheTenth() {
        MatchRatings match = homeOnly(
                rating("Reds", "Rossi", 1, 60),
                rating("Reds", "Bianchi", 1, 61),
                rating("Reds", "Verdi", 1, 61));

        RatingLedger ledger = RatingLedger.EMPTY.withMatch(match);

        assertThat(ledger.teamMeanTenths("Reds", 1)).isEqualTo(OptionalInt.of(61));
    }

    @Test
    void aTeamWithNoPlayerAtOrAboveTheMinimumHasNoMean() {
        RatingLedger ledger = RatingLedger.EMPTY.withMatch(homeOnly(rating("Reds", "Rossi", 19, 60)));

        assertThat(ledger.teamMeanTenths("Reds", MINIMUM_MINUTES)).isEmpty();
        assertThat(ledger.teamMeanTenths("Unknown", MINIMUM_MINUTES)).isEmpty();
        assertThat(RatingLedger.EMPTY.teamMeanTenths("Reds", MINIMUM_MINUTES)).isEmpty();
    }
}

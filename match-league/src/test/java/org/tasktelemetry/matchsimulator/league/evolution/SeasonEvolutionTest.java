package org.tasktelemetry.matchsimulator.league.evolution;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.academy.AcademyIntakes;
import org.tasktelemetry.matchsimulator.league.economy.ClubSize;
import org.tasktelemetry.matchsimulator.league.economy.ClubSizeTrack;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSeasonOutcome;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeChangeReason;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeReview;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeVerdict;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.market.TransferReason;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;

class SeasonEvolutionTest {

    private static final Squad SQUAD = TestSquads.squad("a1");

    private static Season season() {
        LeagueGroup group = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        return new Season(new League(7L, List.of(group), "a1"));
    }

    @Test
    void anEvolutionWithTheUserRosterExposesItAsOptional() {
        Season season = season();
        RosterEvolution roster = new RosterEvolution("a1", SQUAD, List.of(), List.of(), List.of());

        SeasonEvolution evolution = new SeasonEvolution(season, roster);

        assertThat(evolution.season()).isSameAs(season);
        assertThat(evolution.userRoster()).contains(roster);
    }

    @Test
    void anEvolutionWithoutTheUserRosterHasAnEmptyOptional() {
        Season season = season();

        SeasonEvolution evolution = new SeasonEvolution(season);

        assertThat(evolution.season()).isSameAs(season);
        assertThat(evolution.userRoster()).isEmpty();
    }

    @Test
    void theConstructorsOfBeforeHaveNoSales() {
        Season season = season();
        RosterEvolution roster = new RosterEvolution("a1", SQUAD, List.of(), List.of(), List.of());

        assertThat(new SeasonEvolution(season).userSales()).isEmpty();
        assertThat(new SeasonEvolution(season, roster).userSales()).isEmpty();
    }

    @Test
    void theSalesAreKeptInADefensiveCopy() {
        Transfer sale = new Transfer(PlayerId.of(3), "Rossi", Optional.of("a1"), "a2", 800,
                TransferReason.BARGAIN);
        List<Transfer> sales = new ArrayList<>(List.of(sale));

        SeasonEvolution evolution = new SeasonEvolution(season(), null, sales);
        sales.clear();

        assertThat(evolution.userSales()).containsExactly(sale);
        assertThatThrownBy(() -> evolution.userSales().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void theConstructorsWithoutTheAcademyHaveNoIntakes() {
        Season season = season();
        RosterEvolution roster = new RosterEvolution("a1", SQUAD, List.of(), List.of(), List.of());

        assertThat(new SeasonEvolution(season).academyIntakes()).isEqualTo(AcademyIntakes.none());
        assertThat(new SeasonEvolution(season, roster).academyIntakes()).isEqualTo(AcademyIntakes.none());
        assertThat(new SeasonEvolution(season, roster, List.of()).academyIntakes()).isEqualTo(AcademyIntakes.none());
    }

    @Test
    void aTeamWithoutIntakesHasNoPlayers() {
        assertThat(AcademyIntakes.none().playersOf("a1")).isEmpty();
        assertThat(AcademyIntakes.none().count()).isZero();
    }

    @Test
    void aMissingAcademyIntakesIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> new SeasonEvolution(season(), null, List.of(), null));
    }

    @Test
    void theConstructorsOfBeforeHaveAnEmptyClubSizeReview() {
        Season season = season();
        RosterEvolution roster = new RosterEvolution("a1", SQUAD, List.of(), List.of(), List.of());

        assertThat(new SeasonEvolution(season).clubSizeReview()).isEqualTo(ClubSizeReview.none());
        assertThat(new SeasonEvolution(season, roster).clubSizeReview()).isEqualTo(ClubSizeReview.none());
        assertThat(new SeasonEvolution(season, roster, List.of()).clubSizeReview()).isEqualTo(ClubSizeReview.none());
        assertThat(new SeasonEvolution(season, roster, List.of(), AcademyIntakes.none()).clubSizeReview())
                .isEqualTo(ClubSizeReview.none());
    }

    @Test
    void theClubSizeReviewIsKept() {
        ClubSeasonOutcome outcome = new ClubSeasonOutcome(5, 1, 2, false, false);
        ClubSizeVerdict verdict = new ClubSizeVerdict(ClubSize.SMALL, ClubSize.MEDIUM,
                ClubSizeChangeReason.FAR_ABOVE_EXPECTATIONS, ClubSizeTrack.none(), outcome);
        ClubSizeReview review = new ClubSizeReview(Map.of("a1", verdict));

        SeasonEvolution evolution = new SeasonEvolution(season(), null, List.of(), AcademyIntakes.none(), review);

        assertThat(evolution.clubSizeReview()).isSameAs(review);
    }

    @Test
    void aMissingClubSizeReviewIsRejected() {
        assertThatNullPointerException().isThrownBy(
                () -> new SeasonEvolution(season(), null, List.of(), AcademyIntakes.none(), null));
    }

    @Test
    void aMissingSeasonIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> new SeasonEvolution(null));
        assertThatNullPointerException().isThrownBy(() -> new SeasonEvolution(null, null));
        assertThatNullPointerException().isThrownBy(() -> new SeasonEvolution(season(), null, null));
    }
}

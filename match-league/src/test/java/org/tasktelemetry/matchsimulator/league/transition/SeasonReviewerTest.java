package org.tasktelemetry.matchsimulator.league.transition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;

class SeasonReviewerTest {

    private final SeasonReviewer reviewer = SeasonReviewer.standard();

    @Test
    void aRelegatedUserTeamGetsItsPositionTheMovementAndTheLowerSeries() {
        Season season = FinishedSeasons.withoutCup(FinishedSeasons.twoSeriesLeague("a4"));

        SeasonReview review = reviewer.review(season);

        assertThat(review.userTeamName()).isEqualTo("a4");
        assertThat(review.division()).isEqualTo("A");
        assertThat(review.finalPosition()).isEqualTo(4);
        assertThat(review.userMovement()).isEqualTo(MovementKind.RELEGATED);
        assertThat(review.destinationDivision()).isEqualTo("B");
    }

    @Test
    void aPromotedUserTeamGetsTheUpperSeries() {
        Season season = FinishedSeasons.withoutCup(FinishedSeasons.twoSeriesLeague("b2"));

        SeasonReview review = reviewer.review(season);

        assertThat(review.division()).isEqualTo("B");
        assertThat(review.finalPosition()).isEqualTo(2);
        assertThat(review.userMovement()).isEqualTo(MovementKind.PROMOTED);
        assertThat(review.destinationDivision()).isEqualTo("A");
    }

    @Test
    void aUserTeamThatStaysKeepsItsSeries() {
        Season season = FinishedSeasons.withoutCup(FinishedSeasons.twoSeriesLeague("a2"));

        SeasonReview review = reviewer.review(season);

        assertThat(review.finalPosition()).isEqualTo(2);
        assertThat(review.userMovement()).isEqualTo(MovementKind.STAYED);
        assertThat(review.destinationDivision()).isEqualTo("A");
    }

    @Test
    void theReviewCarriesTheMovementsOfTheWholeLeague() {
        Season season = FinishedSeasons.withoutCup(FinishedSeasons.twoSeriesLeague("a2"));

        SeasonReview review = reviewer.review(season);

        assertThat(review.movements()).isEqualTo(new MovementPlanner().plan(season));
    }

    @Test
    void aSimulatedSeasonWithoutCupIsNotInTheCup() {
        League league = FinishedSeasons.generatedTwoSeriesLeagueWithUser();
        Season season = new Season(league);
        LeagueSimulator.standard().simulateSeason(season);

        SeasonReview review = reviewer.review(season);

        assertThat(review.cup()).isEqualTo(new CupSummary(CupResultKind.NOT_IN_CUP, 0, 0));
        assertThat(review.userTeamName()).isEqualTo(league.userTeamName());
        assertThat(review.division()).isEqualTo("A");
        assertThat(review.finalPosition()).isBetween(1, 4);
        assertThat(review.movements()).isEqualTo(new MovementPlanner().plan(season));
    }

    @Test
    void theWinnerOfTheCupIsSummarizedAsWinner() {
        Season season = FinishedSeasons.withCup(FinishedSeasons.twoSeriesLeague("a2"), "a2", FinishedSeasons.NEVER);

        SeasonReview review = reviewer.review(season);

        assertThat(review.cup()).isEqualTo(new CupSummary(CupResultKind.WINNER, 0, 0));
    }

    @Test
    void aTeamBeatenInTheSecondTurnNamesTheTurnAndTheSurvivorsAtItsStart() {
        Season season = FinishedSeasons.withCup(FinishedSeasons.twoSeriesLeague("a2"), "a2", 2);

        SeasonReview review = reviewer.review(season);

        assertThat(review.cup()).isEqualTo(new CupSummary(CupResultKind.ELIMINATED, 2, 4));
    }

    @Test
    void aTeamBeatenInTheFirstTurnHadEveryTeamStillInTheCup() {
        Season season = FinishedSeasons.withCup(FinishedSeasons.twoSeriesLeague("b3"), "b3", 1);

        SeasonReview review = reviewer.review(season);

        assertThat(review.cup()).isEqualTo(new CupSummary(CupResultKind.ELIMINATED, 1, 8));
    }

    @Test
    void aSeasonNotFinishedIsRejected() {
        Season season = new Season(FinishedSeasons.twoSeriesLeague("a1"));

        assertThatThrownBy(() -> reviewer.review(season))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("finished season");
    }

    @Test
    void aLeagueWithoutUserTeamIsRejected() {
        Season season = FinishedSeasons.withoutCup(FinishedSeasons.twoSeriesLeague(null));

        assertThatThrownBy(() -> reviewer.review(season))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("user team");
    }

    @Test
    void aNullSeasonIsRejected() {
        assertThatThrownBy(() -> reviewer.review(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("season");
    }

    @Test
    void theReviewDoesNotChangeTheSeason() {
        Season season = FinishedSeasons.withCup(FinishedSeasons.twoSeriesLeague("a4"), "a4", 2);
        List<List<MatchResult>> resultsBefore = season.closedResults();

        reviewer.review(season);

        assertThat(season.closedResults()).isEqualTo(resultsBefore);
        assertThat(season.cup().closedTurns()).hasSize(3);
        assertThat(season.isOver()).isTrue();
    }
}

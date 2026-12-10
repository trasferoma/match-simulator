package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.tuple;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.CupSeasons;
import org.tasktelemetry.matchsimulator.league.model.Season;

class SeasonReviewMovementLinesTest {

    private final LeaguePresenter presenter = LeaguePresenter.italian();

    @Test
    void everyLineCarriesTheTeamThatMovesAndTheUsualText() {
        Season season = CupSeasons.finishedWithCup(CupSeasons.twoSeriesLeague("a4"), "a4", 1);

        SeasonReviewView view = presenter.seasonReview(season);

        assertThat(view.movementLines())
                .extracting(MovementLineView::teamName, MovementLineView::text)
                .containsExactlyInAnyOrder(
                        tuple("a3", "a3 scende in Serie B"),
                        tuple("a4", "a4 scende in Serie B"),
                        tuple("b1", "b1 sale in Serie A"),
                        tuple("b2", "b2 sale in Serie A"));
    }

    @Test
    void teamsThatStayInTheirSeriesDoNotAppear() {
        Season season = CupSeasons.finishedWithCup(CupSeasons.twoSeriesLeague("a2"), "a2", CupSeasons.NEVER);

        SeasonReviewView view = presenter.seasonReview(season);

        assertThat(view.movementLines())
                .extracting(MovementLineView::teamName)
                .doesNotContain("a1", "a2", "b3", "b4");
    }

    @Test
    void aLineRejectsNullParts() {
        assertThatNullPointerException().isThrownBy(() -> new MovementLineView(null, "t"));
        assertThatNullPointerException().isThrownBy(() -> new MovementLineView("a", null));
    }
}

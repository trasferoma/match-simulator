package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.CupSeasons;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;

class SeasonReviewViewTest {

    private final LeaguePresenter presenter = LeaguePresenter.italian();

    @Test
    void aRelegatedTeamBeatenInTheFirstTurnOfTheCupHasItsTextsAndTheListOfWhoMoves() {
        Season season = CupSeasons.finishedWithCup(CupSeasons.twoSeriesLeague("a4"), "a4", 1);

        SeasonReviewView view = presenter.seasonReview(season);

        assertThat(view.title()).isEqualTo("Fine stagione");
        assertThat(view.positionLine()).isEqualTo("Stagione finita: 4° posto in Serie A");
        assertThat(view.movementLine()).isEqualTo("a4 scende in Serie B");
        assertThat(view.cupLine()).isEqualTo("Coppa: eliminata ai quarti di finale");
        assertThat(textsOf(view)).containsExactlyInAnyOrder(
                "a3 scende in Serie B", "a4 scende in Serie B", "b1 sale in Serie A", "b2 sale in Serie A");
    }

    @Test
    void aPromotedTeamHasItsPositionInTheSeriesAndTheUpperSeries() {
        Season season = CupSeasons.finishedWithCup(CupSeasons.twoSeriesLeague("b2"), "b2", 2);

        SeasonReviewView view = presenter.seasonReview(season);

        assertThat(view.positionLine()).isEqualTo("Stagione finita: 2° posto in Serie B");
        assertThat(view.movementLine()).isEqualTo("b2 sale in Serie A");
        assertThat(view.cupLine()).isEqualTo("Coppa: eliminata in semifinale");
    }

    @Test
    void aTeamThatStaysSaysSoAndIsNotInTheListOfWhoMoves() {
        Season season = CupSeasons.finishedWithCup(CupSeasons.twoSeriesLeague("a2"), "a2", CupSeasons.NEVER);

        SeasonReviewView view = presenter.seasonReview(season);

        assertThat(view.movementLine()).isEqualTo("a2 resta in Serie A");
        assertThat(textsOf(view)).noneMatch(line -> line.startsWith("a2 "));
        assertThat(view.cupLine()).isEqualTo("Coppa: vincitrice");
    }

    @Test
    void aTeamBeatenInTheFinalNamesTheFinal() {
        Season season = CupSeasons.finishedWithCup(CupSeasons.twoSeriesLeague("a2"), "a2", 3);

        SeasonReviewView view = presenter.seasonReview(season);

        assertThat(view.cupLine()).isEqualTo("Coppa: eliminata in finale");
    }

    @Test
    void aSeasonWithoutCupHasAnEmptyCupLine() {
        Season season = CupSeasons.finishedWithoutCup(CupSeasons.twoSeriesLeague("a2"));

        SeasonReviewView view = presenter.seasonReview(season);

        assertThat(view.cupLine()).isEmpty();
        assertThat(view.movementLine()).isEqualTo("a2 resta in Serie A");
    }

    @Test
    void aSeasonNotFinishedOrWithoutTheUserIsRejected() {
        Season notFinished = new Season(CupSeasons.twoSeriesLeague("a1"));
        Season withoutUser = CupSeasons.finishedWithoutCup(CupSeasons.twoSeriesLeague(null));

        assertThatIllegalStateException().isThrownBy(() -> presenter.seasonReview(notFinished));
        assertThatIllegalArgumentException().isThrownBy(() -> presenter.seasonReview(withoutUser));
        assertThatNullPointerException().isThrownBy(() -> presenter.seasonReview(null));
    }

    @Test
    void composingTheReviewDoesNotChangeTheSeason() {
        League league = CupSeasons.twoSeriesLeague("a4");
        Season season = CupSeasons.finishedWithCup(league, "a4", 1);
        int closedRoundsBefore = season.closedRoundCount();

        presenter.seasonReview(season);

        assertThat(season.closedRoundCount()).isEqualTo(closedRoundsBefore);
        assertThat(season.cup().closedTurns()).hasSize(3);
    }

    @Test
    void theViewRejectsNullTextsAndCopiesItsLines() {
        MovementLineView line = new MovementLineView("a3", "a3 scende in Serie B");
        List<MovementLineView> lines = new ArrayList<>(List.of(line));

        SeasonReviewView view = new SeasonReviewView("Fine stagione", "posizione", "movimento", "", "Classifiche",
                List.of("riga"), lines);
        lines.clear();

        assertThat(view.movementLines()).containsExactly(line);
        assertThatNullPointerException()
                .isThrownBy(() -> new SeasonReviewView(null, "p", "m", "", "l", List.of(), List.of()))
                .withMessageContaining("title");
        assertThatNullPointerException()
                .isThrownBy(() -> new SeasonReviewView("t", null, "m", "", "l", List.of(), List.of()))
                .withMessageContaining("position line");
        assertThatNullPointerException()
                .isThrownBy(() -> new SeasonReviewView("t", "p", null, "", "l", List.of(), List.of()))
                .withMessageContaining("movement line");
        assertThatNullPointerException()
                .isThrownBy(() -> new SeasonReviewView("t", "p", "m", null, "l", List.of(), List.of()))
                .withMessageContaining("cup line");
        assertThatNullPointerException()
                .isThrownBy(() -> new SeasonReviewView("t", "p", "m", "", "l", List.of(), null))
                .withMessageContaining("movement lines");
    }

    private static List<String> textsOf(SeasonReviewView view) {
        return view.movementLines().stream()
                .map(MovementLineView::text)
                .toList();
    }
}

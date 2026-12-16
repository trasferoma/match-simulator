package org.tasktelemetry.matchsimulator.summary.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.message.UserMessages;
import org.tasktelemetry.matchsimulator.summary.MatchRatings;
import org.tasktelemetry.matchsimulator.summary.PlayerRating;

class MatchRatingsPresenterTest {

    private static final String HOME = "Casa";
    private static final String AWAY = "Ospite";

    private final MatchRatingsPresenter presenter = MatchRatingsPresenter.italian();
    private final UserMessages italian = UserMessages.italian();

    @Test
    void everyReportTextHasItsItalianMessage() {
        for (ReportText text : ReportText.values()) {
            assertThat(italian.has(text)).as(text.name()).isTrue();
        }
    }

    @Test
    void theRatingTextsAreTheOnesOfTheSpecification() {
        assertThat(italian.text(ReportText.NO_RATINGS)).isEqualTo("Nessuna pagella per questa partita");
        assertThat(italian.text(ReportText.MINUTES_PLAYED, 90)).isEqualTo("90'");
        assertThat(italian.text(ReportText.RATING_VALUE, 6, 4)).isEqualTo("6,4");
    }

    @Test
    void everyLineHasNameRoleMinutesAndTheRatingWithADecimalComma() {
        PlayerRating striker = rating(HOME, "Rossi", Role.FORWARD, 90, 85);
        PlayerRating keeper = rating(AWAY, "Gialli", Role.GOALKEEPER, 74, 60);
        MatchRatings ratings = new MatchRatings(List.of(striker), List.of(keeper));

        MatchRatingsView view = presenter.ratingsOf(ratings, HOME, AWAY);

        assertThat(view.home().teamName()).isEqualTo(HOME);
        assertThat(view.away().teamName()).isEqualTo(AWAY);
        MatchRatingsView.Line homeLine = view.home().lines().get(0);
        assertThat(homeLine.playerName()).isEqualTo("Rossi");
        assertThat(homeLine.roleText()).isEqualTo("attaccante");
        assertThat(homeLine.minutesText()).isEqualTo("90'");
        assertThat(homeLine.ratingText()).isEqualTo("8,5");
        MatchRatingsView.Line awayLine = view.away().lines().get(0);
        assertThat(awayLine.roleText()).isEqualTo("portiere");
        assertThat(awayLine.ratingText()).isEqualTo("6,0");
    }

    @Test
    void theLinesKeepTheOrderOfTheRatings() {
        PlayerRating first = rating(HOME, "Primo", Role.DEFENDER, 90, 60);
        PlayerRating second = rating(HOME, "Secondo", Role.MIDFIELDER, 90, 70);
        PlayerRating third = rating(HOME, "Terzo", Role.FORWARD, 45, 65);
        MatchRatings ratings = new MatchRatings(List.of(first, second, third), List.of());

        MatchRatingsView view = presenter.ratingsOf(ratings, HOME, AWAY);

        assertThat(view.home().lines()).extracting(MatchRatingsView.Line::playerName)
                .containsExactly("Primo", "Secondo", "Terzo");
    }

    @Test
    void onlyTheBestPlayerOfTheMatchIsHighlighted() {
        PlayerRating homeBest = rating(HOME, "Rossi", Role.FORWARD, 90, 90);
        PlayerRating homeOther = rating(HOME, "Bianchi", Role.MIDFIELDER, 90, 70);
        PlayerRating awayOther = rating(AWAY, "Verdi", Role.FORWARD, 90, 80);
        MatchRatings ratings = new MatchRatings(List.of(homeOther, homeBest), List.of(awayOther));

        MatchRatingsView view = presenter.ratingsOf(ratings, HOME, AWAY);

        assertThat(view.home().lines()).extracting(MatchRatingsView.Line::best).containsExactly(false, true);
        assertThat(view.away().lines()).extracting(MatchRatingsView.Line::best).containsExactly(false);
    }

    @Test
    void eachTeamHasItsOwnBestPlayerAndOnlyTheMatchBestIsTheBestOfTheMatch() {
        PlayerRating homeBest = rating(HOME, "Rossi", Role.FORWARD, 90, 90);
        PlayerRating homeOther = rating(HOME, "Bianchi", Role.MIDFIELDER, 90, 70);
        PlayerRating awayBest = rating(AWAY, "Verdi", Role.FORWARD, 90, 80);
        PlayerRating awayOther = rating(AWAY, "Neri", Role.DEFENDER, 90, 60);
        MatchRatings ratings = new MatchRatings(List.of(homeOther, homeBest), List.of(awayOther, awayBest));

        MatchRatingsView view = presenter.ratingsOf(ratings, HOME, AWAY);

        assertThat(view.home().lines()).extracting(MatchRatingsView.Line::bestOfTeam).containsExactly(false, true);
        assertThat(view.away().lines()).extracting(MatchRatingsView.Line::bestOfTeam).containsExactly(false, true);
        assertThat(view.away().lines()).extracting(MatchRatingsView.Line::best).containsExactly(false, false);
    }

    @Test
    void thePlayersOfTheOtherSideAreHighlightedToo() {
        PlayerRating homeOther = rating(HOME, "Bianchi", Role.MIDFIELDER, 90, 60);
        PlayerRating awayBest = rating(AWAY, "Verdi", Role.FORWARD, 90, 95);
        MatchRatings ratings = new MatchRatings(List.of(homeOther), List.of(awayBest));

        MatchRatingsView view = presenter.ratingsOf(ratings, HOME, AWAY);

        assertThat(view.home().lines()).extracting(MatchRatingsView.Line::best).containsExactly(false);
        assertThat(view.away().lines()).extracting(MatchRatingsView.Line::best).containsExactly(true);
    }

    @Test
    void aMatchWithoutRatingsHasNoLinesAndTheEmptyText() {
        MatchRatings none = new MatchRatings(List.of(), List.of());

        MatchRatingsView view = presenter.ratingsOf(none, HOME, AWAY);

        assertThat(view.hasRatings()).isFalse();
        assertThat(view.home().lines()).isEmpty();
        assertThat(view.away().lines()).isEmpty();
        assertThat(view.emptyText()).isEqualTo("Nessuna pagella per questa partita");
    }

    @Test
    void aMatchWithRatingsOnOneSideOnlyHasRatings() {
        PlayerRating only = rating(HOME, "Rossi", Role.FORWARD, 90, 70);
        MatchRatings oneSide = new MatchRatings(List.of(only), List.of());

        MatchRatingsView view = presenter.ratingsOf(oneSide, HOME, AWAY);

        assertThat(view.hasRatings()).isTrue();
        assertThat(view.away().lines()).isEmpty();
    }

    @Test
    void aMissingArgumentIsRejected() {
        MatchRatings none = new MatchRatings(List.of(), List.of());

        assertThatNullPointerException().isThrownBy(() -> presenter.ratingsOf(null, HOME, AWAY));
        assertThatNullPointerException().isThrownBy(() -> presenter.ratingsOf(none, null, AWAY));
        assertThatNullPointerException().isThrownBy(() -> presenter.ratingsOf(none, HOME, null));
    }

    private PlayerRating rating(String team, String player, Role role, int minutes, int tenths) {
        return new PlayerRating(team, player, role, minutes, tenths);
    }
}

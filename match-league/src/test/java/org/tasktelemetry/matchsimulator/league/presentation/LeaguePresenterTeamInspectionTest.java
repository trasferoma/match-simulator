package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;
import java.util.OptionalInt;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.CupSeasons;
import org.tasktelemetry.matchsimulator.league.TestLedgers;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absence;
import org.tasktelemetry.matchsimulator.league.availability.AbsenceCause;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.cup.CupDraw;
import org.tasktelemetry.matchsimulator.league.cup.CupDrawer;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.summary.MatchRatings;
import org.tasktelemetry.matchsimulator.summary.PlayerRating;

class LeaguePresenterTeamInspectionTest {

    private static final long LEAGUE_SEED = 2026L;
    private static final int DEFENDER_INDEX = 1;
    private static final int PLAYERS_PER_SQUAD = 4;
    private static final String USER = "Rossi";
    private static final String OPPONENT = "Verdi";
    private static final String OPPONENT_DEFENDER = "Verdi defender";
    private static final String USER_DEFENDER = "Rossi defender";
    private static final String YOUTH = "Primavera 9.1";

    private final LeaguePresenter presenter = LeaguePresenter.italian();

    @Test
    void theSquadOfTheUserTeamIsTheSameAsTheUserSquad() {
        Season season = new Season(league(USER));

        SquadView viewOfTeam = presenter.squadOf(season, USER);

        assertThat(viewOfTeam).isEqualTo(presenter.squad(season));
    }

    @Test
    void theSquadOfAnotherTeamIsTheBareRosterOfThatTeam() {
        Season season = new Season(league(USER));

        SquadView view = presenter.squadOf(season, OPPONENT);

        assertThat(view).isEqualTo(presenter.squadOf(season.league(), OPPONENT));
        assertThat(view.teamName()).isEqualTo(OPPONENT);
        assertThat(view.groups())
                .flatExtracting(SquadGroupView::players)
                .hasSize(PLAYERS_PER_SQUAD)
                .allSatisfy(player -> {
                    assertThat(player.letter()).isEmpty();
                    assertThat(player.youth()).isFalse();
                });
    }

    @Test
    void anUnknownTeamIsRejected() {
        Season season = new Season(league(USER));

        assertThatIllegalArgumentException()
                .isThrownBy(() -> presenter.squadOf(season, "Nessuno"))
                .withMessageContaining("unknown team");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> presenter.playerDetailOf(season, "Nessuno", 0))
                .withMessageContaining("unknown team");
    }

    @Test
    void theDetailOfAUserPlayerIsTheSameAsTheUserPlayerDetailWithAbsenceAndNoRating() {
        League league = league(USER);
        PlayerId absentId = league.idOf(USER, USER_DEFENDER);
        Absences absences = Absences.none().with(absentId, new Absence(AbsenceCause.INJURED, 5));
        Season season = new Season(league, List.of(), absences);

        PlayerDetailView viewOfTeam = presenter.playerDetailOf(season, USER, DEFENDER_INDEX);

        assertThat(viewOfTeam).isEqualTo(presenter.playerDetail(season, DEFENDER_INDEX));
        assertThat(viewOfTeam.statusLine()).isNotEmpty();
        assertThat(viewOfTeam.ratingLine()).isEqualTo("Nessuna pagella");
    }

    @Test
    void theDetailOfAnOpponentHasTheSameLinesOfAUserPlayerButNoAbsenceAndNoRating() {
        Season season = new Season(league(USER));

        PlayerDetailView opponent = presenter.playerDetailOf(season, OPPONENT, DEFENDER_INDEX);
        PlayerDetailView userPlayer = presenter.playerDetailOf(season, USER, DEFENDER_INDEX);

        assertThat(opponent.name()).isEqualTo(OPPONENT_DEFENDER);
        assertThat(opponent.roleLabel()).isEqualTo(userPlayer.roleLabel());
        assertThat(opponent.ageLine()).isEqualTo(userPlayer.ageLine());
        assertThat(opponent.stars()).isEqualTo(userPlayer.stars());
        assertThat(opponent.keySkills()).isEqualTo(userPlayer.keySkills());
        assertThat(opponent.otherSkills()).isEqualTo(userPlayer.otherSkills());
        assertThat(opponent.growthLine()).isEqualTo(userPlayer.growthLine());
        assertThat(opponent.resilienceLine()).isEqualTo(userPlayer.resilienceLine());
        assertThat(opponent.ratingLine()).isEmpty();
    }

    @Test
    void theDetailOfAnAbsentOpponentDoesNotShowTheAbsence() {
        League league = league(USER);
        PlayerId absentId = league.idOf(OPPONENT, OPPONENT_DEFENDER);
        Absences absences = Absences.none().with(absentId, new Absence(AbsenceCause.INJURED, 5));
        Season season = new Season(league, List.of(), absences);

        PlayerDetailView view = presenter.playerDetailOf(season, OPPONENT, DEFENDER_INDEX);

        assertThat(view.statusLine()).isEmpty();
    }

    @Test
    void theDetailOfAnOpponentShowsTheSeasonRatingWhenThereIsOne() {
        PlayerRating rating = new PlayerRating(OPPONENT, OPPONENT_DEFENDER, Role.DEFENDER, 90, 64);
        League league = league(USER);
        RatingLedger ledger = TestLedgers.ratingsOfMatch(league, new MatchRatings(List.of(rating), List.of()));
        Season season = new Season(league, List.of(), Absences.none(), Cup.none(), 1, ledger);

        PlayerDetailView view = presenter.playerDetailOf(season, OPPONENT, DEFENDER_INDEX);

        assertThat(view.ratingLine()).isEqualTo("Pagella media 6,4 in 1 partita");
    }

    @Test
    void aPlayerIndexOutsideTheRosterIsRejected() {
        Season season = new Season(league(USER));

        assertThatIllegalArgumentException()
                .isThrownBy(() -> presenter.playerDetailOf(season, OPPONENT, PLAYERS_PER_SQUAD))
                .withMessageContaining("player index must be between 0 and 3, was 4");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> presenter.playerDetailOf(season, OPPONENT, -1));
    }

    @Test
    void theRosterIndexIsThePositionOfThePlayerInTheSquad() {
        League league = league(USER);

        OptionalInt index = presenter.rosterIndexOf(league, OPPONENT, OPPONENT_DEFENDER);

        assertThat(index).hasValue(DEFENDER_INDEX);
    }

    @Test
    void theRosterIndexIsEmptyForAnAbsentPlayerAYouthPlayerAndAnUnknownTeam() {
        League league = league(USER);

        assertThat(presenter.rosterIndexOf(league, OPPONENT, "Nessuno")).isEmpty();
        assertThat(presenter.rosterIndexOf(league, OPPONENT, YOUTH)).isEmpty();
        assertThat(presenter.rosterIndexOf(league, "Nessuno", OPPONENT_DEFENDER)).isEmpty();
        assertThat(presenter.rosterIndexOf(league, USER, OPPONENT_DEFENDER)).isEmpty();
    }

    @Test
    void theInspectablePlayersAreTheRatedOnesOfBothSidesThatAreInARoster() {
        League league = league(USER);
        PlayerRating homePlayer = new PlayerRating(USER, USER_DEFENDER, Role.DEFENDER, 90, 60);
        PlayerRating homeYouth = new PlayerRating(USER, YOUTH, Role.MIDFIELDER, 30, 55);
        PlayerRating awayPlayer = new PlayerRating(OPPONENT, OPPONENT_DEFENDER, Role.DEFENDER, 90, 70);
        PlayerRating awayYouth = new PlayerRating(OPPONENT, YOUTH, Role.FORWARD, 20, 50);
        MatchRatings ratings = new MatchRatings(List.of(homePlayer, homeYouth), List.of(awayPlayer, awayYouth));

        Set<PlayerKey> inspectable = presenter.inspectablePlayers(league, ratings);

        assertThat(inspectable).containsExactlyInAnyOrder(new PlayerKey(USER, USER_DEFENDER),
                new PlayerKey(OPPONENT, OPPONENT_DEFENDER));
    }

    @Test
    void noRatingsMeansNoInspectablePlayers() {
        MatchRatings noRatings = new MatchRatings(List.of(), List.of());

        assertThat(presenter.inspectablePlayers(league(USER), noRatings)).isEmpty();
    }

    @Test
    void theInspectionRejectsNullArguments() {
        League league = league(USER);
        MatchRatings noRatings = new MatchRatings(List.of(), List.of());
        Season season = new Season(league);

        assertThatNullPointerException()
                .isThrownBy(() -> presenter.inspectablePlayers(null, noRatings))
                .withMessageContaining("league");
        assertThatNullPointerException()
                .isThrownBy(() -> presenter.inspectablePlayers(league, null))
                .withMessageContaining("ratings");
        assertThatNullPointerException()
                .isThrownBy(() -> presenter.squadOf(season, null));
    }

    @Test
    void theOpponentOfALeagueMatchIsTheTeamPlayedAgainstAtHome() {
        Season season = new Season(league(USER));

        assertThat(presenter.home(season).opponentName()).isEqualTo(OPPONENT);
    }

    @Test
    void theOpponentOfALeagueMatchIsTheTeamPlayedAgainstAway() {
        Season season = new Season(league(OPPONENT));

        assertThat(presenter.home(season).opponentName()).isEqualTo(USER);
    }

    @Test
    void theOpponentOfAWaitingCupTurnIsTheOneOfTheDraw() {
        Fixture drawnTie = firstTieOfTheFirstCupTurn();
        Season season = CupSeasons.firstTurnWaiting(league(drawnTie.home()), Absences.none());

        assertThat(presenter.home(season).opponentName()).isEqualTo(drawnTie.away());
    }

    @Test
    void theOpponentOfAWaitingCupTurnIsTheHomeTeamWhenTheUserPlaysAway() {
        Fixture drawnTie = firstTieOfTheFirstCupTurn();
        Season season = CupSeasons.firstTurnWaiting(league(drawnTie.away()), Absences.none());

        assertThat(presenter.home(season).opponentName()).isEqualTo(drawnTie.home());
    }

    @Test
    void thereIsNoOpponentWhenTheSeasonIsOver() {
        Season season = CupSeasons.finishedWithoutCup(league(USER));

        assertThat(presenter.home(season).opponentName()).isEmpty();
    }

    private static Fixture firstTieOfTheFirstCupTurn() {
        Season season = CupSeasons.firstTurnWaiting(league(USER), Absences.none());
        CupDraw draw = CupDrawer.standard().draw(LEAGUE_SEED, 1, season.cupSurvivors());
        return draw.ties().get(0);
    }

    private static League league(String userTeamName) {
        LeagueGroup group = TestSquads.groupOfFour("A", 1, USER, OPPONENT, "Blu", "Gialli");
        return new League(LEAGUE_SEED, List.of(group), userTeamName);
    }
}

package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.CupSeasons;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.leaders.GoalkeepersRanker;
import org.tasktelemetry.matchsimulator.league.leaders.LeadersProfile;
import org.tasktelemetry.matchsimulator.league.leaders.ScorersRanker;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.tally.SeasonTally;
import org.tasktelemetry.matchsimulator.league.tally.TallyLedger;
import org.tasktelemetry.matchsimulator.message.UserMessages;

class LeadersPresenterTest {

    private static final long LEAGUE_SEED = 2026L;
    private static final List<String> TWO_TITLES = List.of("Serie A", "Serie B");
    private static final String NO_GOALS_YET = "Nessun gol ancora segnato";
    private static final String NO_GOALKEEPER_YET = "Nessun portiere ancora in classifica";

    private final UserMessages messages = LeaguePresenter.italianMessages();
    private final LeadersPresenter presenter = LeadersPresenter.standard(messages);
    private final Map<PlayerKey, SeasonTally> entries = new TreeMap<>();

    private void score(String team, String player, int matches, int minutes, int goals) {
        entries.put(new PlayerKey(team, player), new SeasonTally(matches, minutes, goals, 0, 0));
    }

    private void keep(String team, String player, int matches, int goalkeeperMinutes, int goalsConceded) {
        SeasonTally tally = new SeasonTally(matches, goalkeeperMinutes, 0, goalkeeperMinutes, goalsConceded);
        entries.put(new PlayerKey(team, player), tally);
    }

    private TallyLedger ledgerOf(League league) {
        Map<PlayerId, SeasonTally> byId = new TreeMap<>();
        entries.forEach((key, tally) -> byId.put(league.idOf(key.teamName(), key.playerName()), tally));
        return TallyLedger.of(byId);
    }

    private Season seasonWithTheTallies(League league) {
        Season season = new Season(league);
        season.recordTallies(ledgerOf(league));
        return season;
    }

    private static League twoGroupLeague(String userTeamName) {
        LeagueGroup first = TestSquads.groupOfFour("A", 1, "Rossi", "Verdi", "Blu", "Gialli");
        LeagueGroup second = TestSquads.groupOfFour("B", 1, "Neri", "Bianchi", "Viola", "Rosa");
        return new League(LEAGUE_SEED, List.of(first, second), userTeamName);
    }

    private static void closeRounds(Season season, int roundCount) {
        for (int closed = 0; closed < roundCount; closed++) {
            int round = season.nextRound();
            List<MatchResult> results = season.league().groups().stream()
                    .flatMap(group -> group.calendar().fixturesOf(round).stream())
                    .map(fixture -> new MatchResult(round, fixture.home(), fixture.away(), 0, 0))
                    .toList();
            season.closeRound(results);
        }
    }

    @Test
    void thereIsOneGroupViewPerGroupInTheLeagueOrderOpenedOnTheGroupOfTheUser() {
        Season season = new Season(twoGroupLeague("Neri"));

        LeadersBoardView board = presenter.boardOf(season, TWO_TITLES);

        assertThat(board.groups()).extracting(LeadersGroupView::title).containsExactly("Serie A", "Serie B");
        assertThat(board.groups()).extracting(LeadersGroupView::scorersTitle).containsOnly("Cannonieri");
        assertThat(board.groups()).extracting(LeadersGroupView::goalkeepersTitle).containsOnly("Portieri");
        assertThat(board.userGroupIndex()).isEqualTo(1);
    }

    @Test
    void theScorersAreInTheOrderOfTheRankingWithTheirFigureAndOnlyTheUserTeamIsMarked() {
        score("Verdi", "Verdi forward", 10, 900, 5);
        score("Rossi", "Rossi forward", 9, 800, 3);
        score("Blu", "Blu forward", 9, 700, 3);
        Season season = seasonWithTheTallies(twoGroupLeague("Rossi"));

        LeadersBoardView board = presenter.boardOf(season, TWO_TITLES);

        List<LeaderLineView> lines = board.groups().get(0).scorerLines();
        assertThat(lines).containsExactly(
                new LeaderLineView("1°", "Verdi forward", "Verdi", "5 gol in 10 partite", false),
                new LeaderLineView("2°", "Blu forward", "Blu", "3 gol in 9 partite", false),
                new LeaderLineView("3°", "Rossi forward", "Rossi", "3 gol in 9 partite", true));
        assertThat(board.groups().get(0).scorersEmptyText()).isEmpty();
    }

    @Test
    void theGoalkeepersCarryTheValueWrittenWithTheCommaAndTheUserTeamIsMarked() {
        keep("Rossi", "Rossi goalkeeper", 22, 1980, 24);
        keep("Verdi", "Verdi goalkeeper", 22, 1980, 3);
        Season season = seasonWithTheTallies(twoGroupLeague("Rossi"));

        LeadersBoardView board = presenter.boardOf(season, TWO_TITLES);

        List<LeaderLineView> lines = board.groups().get(0).goalkeeperLines();
        assertThat(lines).containsExactly(
                new LeaderLineView("1°", "Verdi goalkeeper", "Verdi", "0,14 gol subiti ogni 90 minuti", false),
                new LeaderLineView("2°", "Rossi goalkeeper", "Rossi", "1,09 gol subiti ogni 90 minuti", true));
        assertThat(board.groups().get(0).goalkeepersEmptyText()).isEmpty();
    }

    @Test
    void atMostTheShownRowsOfTheProfileAreListed() {
        LeadersProfile profile = new LeadersProfile(1, 2, 50, 90);
        LeadersPresenter narrow = new LeadersPresenter(messages, new ScorersRanker(profile),
                new GoalkeepersRanker(profile), profile, new HundredthsFormatter());
        score("Rossi", "Rossi forward", 9, 800, 4);
        score("Verdi", "Verdi forward", 9, 800, 3);
        score("Blu", "Blu forward", 9, 800, 2);
        keep("Rossi", "Rossi goalkeeper", 9, 800, 5);
        keep("Verdi", "Verdi goalkeeper", 9, 800, 6);
        keep("Blu", "Blu goalkeeper", 9, 800, 7);
        Season season = seasonWithTheTallies(twoGroupLeague("Rossi"));

        LeadersGroupView group = narrow.boardOf(season, TWO_TITLES).groups().get(0);

        assertThat(group.scorerLines()).extracting(LeaderLineView::playerName)
                .containsExactly("Rossi forward", "Verdi forward");
        assertThat(group.goalkeeperLines()).extracting(LeaderLineView::playerName)
                .containsExactly("Rossi goalkeeper", "Verdi goalkeeper");
    }

    @Test
    void withoutAnyTallyEveryListIsEmptyWithItsPhrase() {
        Season season = new Season(twoGroupLeague("Rossi"));

        LeadersBoardView board = presenter.boardOf(season, TWO_TITLES);

        for (LeadersGroupView group : board.groups()) {
            assertThat(group.scorerLines()).isEmpty();
            assertThat(group.scorersEmptyText()).isEqualTo(NO_GOALS_YET);
            assertThat(group.goalkeeperLines()).isEmpty();
            assertThat(group.goalkeepersEmptyText()).isEqualTo(NO_GOALKEEPER_YET);
        }
    }

    @Test
    void eachGroupListsOnlyItsOwnPlayersAndKeepsItsOwnPhrase() {
        score("Neri", "Neri forward", 5, 450, 2);
        Season season = seasonWithTheTallies(twoGroupLeague("Rossi"));

        LeadersBoardView board = presenter.boardOf(season, TWO_TITLES);

        LeadersGroupView first = board.groups().get(0);
        LeadersGroupView second = board.groups().get(1);
        assertThat(first.scorerLines()).isEmpty();
        assertThat(first.scorersEmptyText()).isEqualTo(NO_GOALS_YET);
        assertThat(second.scorerLines()).extracting(LeaderLineView::playerName).containsExactly("Neri forward");
        assertThat(second.scorersEmptyText()).isEmpty();
    }

    @Test
    void theGoalkeeperThresholdFollowsTheClosedRoundsAndHoldsAtTheEndOfTheSeason() {
        keep("Rossi", "Rossi goalkeeper", 1, 60, 1);
        keep("Verdi", "Verdi goalkeeper", 2, 100, 1);
        League league = twoGroupLeague("Rossi");
        Season atTheStart = seasonWithTheTallies(league);
        Season midSeason = seasonWithTheTallies(league);
        closeRounds(midSeason, 2);
        Season finished = CupSeasons.finishedWithoutCup(CupSeasons.twoSeriesLeague("a1"));
        entries.clear();
        keep("a1", "a1 goalkeeper", 3, 100, 1);
        keep("a2", "a2 goalkeeper", 6, 300, 1);
        finished.recordTallies(ledgerOf(finished.league()));

        assertThat(goalkeeperNamesOfTheFirstGroup(atTheStart)).containsExactly("Verdi goalkeeper", "Rossi goalkeeper");
        assertThat(goalkeeperNamesOfTheFirstGroup(midSeason)).containsExactly("Verdi goalkeeper");
        List<LeaderLineView> endOfSeason = presenter.boardOf(finished, TWO_TITLES).groups().get(0).goalkeeperLines();
        assertThat(endOfSeason).extracting(LeaderLineView::playerName).containsExactly("a2 goalkeeper");
    }

    @Test
    void aLeagueWithoutTheUserTeamIsRejected() {
        Season season = new Season(twoGroupLeague(null));

        assertThatIllegalArgumentException().isThrownBy(() -> presenter.boardOf(season, TWO_TITLES));
    }

    @Test
    void theTitlesMustBeOnePerGroup() {
        Season season = new Season(twoGroupLeague("Rossi"));

        assertThatIllegalArgumentException().isThrownBy(() -> presenter.boardOf(season, List.of("Serie A")));
    }

    @Test
    void aNullArgumentIsRejected() {
        Season season = new Season(twoGroupLeague("Rossi"));

        assertThatNullPointerException().isThrownBy(() -> presenter.boardOf(null, TWO_TITLES));
        assertThatNullPointerException().isThrownBy(() -> presenter.boardOf(season, null));
    }

    @Test
    void composingTheBoardDoesNotChangeTheSeason() {
        score("Rossi", "Rossi forward", 9, 800, 3);
        Season season = seasonWithTheTallies(twoGroupLeague("Rossi"));
        closeRounds(season, 2);
        TallyLedger before = season.tallies();

        presenter.boardOf(season, TWO_TITLES);

        assertThat(season.tallies()).isEqualTo(before);
        assertThat(season.closedRoundCount()).isEqualTo(2);
    }

    private List<String> goalkeeperNamesOfTheFirstGroup(Season season) {
        LeadersGroupView group = presenter.boardOf(season, TWO_TITLES).groups().get(0);
        return group.goalkeeperLines().stream()
                .map(LeaderLineView::playerName)
                .toList();
    }
}

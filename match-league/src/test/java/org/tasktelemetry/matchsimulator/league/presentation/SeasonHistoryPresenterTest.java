package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.history.GroupTable;
import org.tasktelemetry.matchsimulator.league.history.SeasonHistory;
import org.tasktelemetry.matchsimulator.league.history.SeasonHonours;
import org.tasktelemetry.matchsimulator.league.history.SeasonRecord;
import org.tasktelemetry.matchsimulator.league.history.UserSeasonOutcome;
import org.tasktelemetry.matchsimulator.league.leaders.GoalkeeperRow;
import org.tasktelemetry.matchsimulator.league.leaders.GroupPodium;
import org.tasktelemetry.matchsimulator.league.leaders.ScorerRow;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.transition.CupResultKind;
import org.tasktelemetry.matchsimulator.league.transition.CupSummary;
import org.tasktelemetry.matchsimulator.message.UserMessages;

class SeasonHistoryPresenterTest {

    private static final String USER_TEAM = "Blu";

    private final UserMessages messages = LeaguePresenter.italianMessages();
    private final SeasonProgressPresenter progress = SeasonProgressPresenter.standard(messages);
    private final SeasonHistoryPresenter presenter = new SeasonHistoryPresenter(messages, progress);

    @Test
    void oneEntryPerRecordMostRecentFirstWithTheCupLine() {
        SeasonRecord withoutCup = recordWithOutcome(1, "B", 4, new CupSummary(CupResultKind.NOT_IN_CUP, 0, 0));
        SeasonRecord winner = recordWithOutcome(2, "A", 1, new CupSummary(CupResultKind.WINNER, 0, 0));
        SeasonRecord eliminated = recordWithOutcome(3, "A", 3, new CupSummary(CupResultKind.ELIMINATED, 1, 8));
        SeasonHistory history = SeasonHistory.of(List.of(withoutCup, winner, eliminated));

        SeasonHistoryView view = presenter.viewOf(history, USER_TEAM);

        assertThat(view.title()).isEqualTo("Storico");
        assertThat(view.lines()).containsExactly(
                new SeasonHistoryLineView("Stagione 3: Serie A, 3° posto", "Coppa: eliminata ai quarti di finale"),
                new SeasonHistoryLineView("Stagione 2: Serie A, 1° posto", "Coppa: vincitrice"),
                new SeasonHistoryLineView("Stagione 1: Serie B, 4° posto", ""));
    }

    @Test
    void aRecordWithoutTheUserOutcomeNorFinalTablesIsNotListed() {
        SeasonRecord withoutOutcome = new SeasonRecord(2, RatingLedger.EMPTY, Optional.empty());
        SeasonHistory history = SeasonHistory.of(List.of(withoutOutcome));

        SeasonHistoryView view = presenter.viewOf(history, USER_TEAM);

        assertThat(view.lines()).isEmpty();
    }

    @Test
    void theSeasonsBeforeTheTakeoverShowLeagueAndCupOfTheUserTeam() {
        CupSummary quarterFinal = new CupSummary(CupResultKind.ELIMINATED, 1, 8);
        SeasonRecord cupUnknown = pastRecord(1, Optional.of("Rossi"), Map.of(),
                new GroupTable("B", 2, List.of("Neri", USER_TEAM)));
        SeasonRecord eliminated = pastRecord(2, Optional.of("Rossi"), Map.of(USER_TEAM, quarterFinal),
                new GroupTable("A", 1, List.of("Rossi", "Verdi", USER_TEAM)));
        SeasonRecord played = recordWithOutcome(3, "A", 1, new CupSummary(CupResultKind.WINNER, 0, 0));

        SeasonHistoryView view = presenter.viewOf(SeasonHistory.of(List.of(cupUnknown, eliminated, played)),
                USER_TEAM);

        assertThat(view.lines()).containsExactly(
                new SeasonHistoryLineView("Stagione 3: Serie A, 1° posto", "Coppa: vincitrice"),
                new SeasonHistoryLineView("Stagione 2: Serie A, 3° posto", "Coppa: eliminata ai quarti di finale"),
                new SeasonHistoryLineView("Stagione 1: Serie B, 2° posto", ""));
    }

    @Test
    void thePlacementsOfATeamNameItsGroupAndAddTheCupResultWhenKnown() {
        CupSummary quarterFinal = new CupSummary(CupResultKind.ELIMINATED, 1, 8);
        SeasonRecord wonTheCup = pastRecord(1, Optional.of(USER_TEAM), Map.of(),
                new GroupTable("B", 1, List.of(USER_TEAM, "Neri")));
        SeasonRecord cupUnknown = pastRecord(2, Optional.of("Rossi"), Map.of(),
                new GroupTable("C", 1, List.of("Viola")), new GroupTable("C", 2, List.of("Rosa", USER_TEAM)));
        SeasonRecord eliminated = pastRecord(3, Optional.of("Rossi"), Map.of(USER_TEAM, quarterFinal),
                new GroupTable("A", 1, List.of("Rossi", "Verdi", USER_TEAM)));

        List<String> lines = presenter.placementLinesOf(
                SeasonHistory.of(List.of(wonTheCup, cupUnknown, eliminated)), USER_TEAM);

        assertThat(lines).containsExactly(
                "Stagione 3: Serie A, 3° posto · Coppa: eliminata ai quarti di finale",
                "Stagione 2: Serie C - girone 2, 2° posto",
                "Stagione 1: Serie B, 1° posto · Coppa: vincitrice");
    }

    @Test
    void anEmptyHistoryShowsTheEmptyTextAndNoLines() {
        SeasonHistoryView view = presenter.viewOf(SeasonHistory.empty(), USER_TEAM);

        assertThat(view.emptyText()).isEqualTo("Nessuna stagione ancora conclusa");
        assertThat(view.lines()).isEmpty();
    }

    @Test
    void theEmptyTextIsAlwaysThereEvenWithRecords() {
        SeasonRecord record = recordWithOutcome(1, "A", 2, new CupSummary(CupResultKind.NOT_IN_CUP, 0, 0));

        SeasonHistoryView view = presenter.viewOf(SeasonHistory.of(List.of(record)), USER_TEAM);

        assertThat(view.emptyText()).isEqualTo("Nessuna stagione ancora conclusa");
        assertThat(view.lines()).hasSize(1);
    }

    @Test
    void theUserSeriesBestScorerAndGoalkeeperAreShownInTheEntry() {
        ScorerRow topScorer = new ScorerRow(1, PlayerId.of(1), new PlayerKey("Roma", "Rossi"), 21, 2700, 30);
        ScorerRow secondScorer = new ScorerRow(2, PlayerId.of(2), new PlayerKey("Lazio", "Verdi"), 18, 2600, 30);
        GoalkeeperRow topKeeper = new GoalkeeperRow(1, PlayerId.of(1), new PlayerKey("Milano", "Bianchi"), 24, 3000, 72, 34);
        GroupPodium seriesAPodium = new GroupPodium("A", 1, List.of(topScorer, secondScorer), List.of(topKeeper));
        SeasonRecord record = recordWithPodiums(1, "A", new SeasonPodiums(List.of(seriesAPodium)));

        SeasonHistoryView view = presenter.viewOf(SeasonHistory.of(List.of(record)), USER_TEAM);

        SeasonHistoryLineView line = view.lines().getFirst();
        assertThat(line.scorersLine()).isEqualTo("Capocannoniere: Rossi (Roma), 21 gol");
        assertThat(line.goalkeepersLine())
                .isEqualTo("Miglior portiere: Bianchi (Milano), 0,72 gol subiti ogni 90 minuti");
    }

    @Test
    void theValueOfTheGoalkeeperKeepsTwoDecimalsWithTheComma() {
        GoalkeeperRow wholeValue = new GoalkeeperRow(1, PlayerId.of(1), new PlayerKey("Milano", "Bianchi"), 30, 2700, 100, 30);
        GoalkeeperRow smallValue = new GoalkeeperRow(1, PlayerId.of(1), new PlayerKey("Torino", "Neri"), 1, 9000, 5, 34);
        GoalkeeperRow largeValue = new GoalkeeperRow(1, PlayerId.of(1), new PlayerKey("Genoa", "Gialli"), 5, 400, 112, 5);

        assertThat(goalkeepersLineOf(wholeValue)).contains("Bianchi (Milano), 1,00 gol");
        assertThat(goalkeepersLineOf(smallValue)).contains("Neri (Torino), 0,05 gol");
        assertThat(goalkeepersLineOf(largeValue)).contains("Gialli (Genoa), 1,12 gol");
    }

    @Test
    void thePodiumOfTheFirstGroupOfTheUserSeriesIsTheOneShown() {
        ScorerRow firstGroupScorer = new ScorerRow(1, PlayerId.of(1), new PlayerKey("Roma", "Rossi"), 21, 2700, 30);
        ScorerRow secondGroupScorer = new ScorerRow(1, PlayerId.of(1), new PlayerKey("Bari", "Esposito"), 25, 2700, 30);
        ScorerRow otherSeriesScorer = new ScorerRow(1, PlayerId.of(1), new PlayerKey("Pisa", "Russo"), 30, 2700, 30);
        GroupPodium firstGroup = new GroupPodium("B", 1, List.of(firstGroupScorer), List.of());
        GroupPodium secondGroup = new GroupPodium("B", 2, List.of(secondGroupScorer), List.of());
        GroupPodium otherSeries = new GroupPodium("A", 1, List.of(otherSeriesScorer), List.of());
        SeasonPodiums podiums = new SeasonPodiums(List.of(otherSeries, firstGroup, secondGroup));
        SeasonRecord record = recordWithPodiums(1, "B", podiums);

        SeasonHistoryView view = presenter.viewOf(SeasonHistory.of(List.of(record)), USER_TEAM);

        assertThat(view.lines().getFirst().scorersLine()).isEqualTo("Capocannoniere: Rossi (Roma), 21 gol");
    }

    @Test
    void theLinesAreEmptyWithoutPodiumOrWithAnEmptyRanking() {
        SeasonRecord withoutPodium = recordWithOutcome(1, "A", 2, new CupSummary(CupResultKind.NOT_IN_CUP, 0, 0));
        GroupPodium emptyRankings = new GroupPodium("A", 1, List.of(), List.of());
        SeasonRecord withEmptyRankings = recordWithPodiums(2, "A", new SeasonPodiums(List.of(emptyRankings)));

        SeasonHistoryView view = presenter.viewOf(SeasonHistory.of(List.of(withoutPodium, withEmptyRankings)), USER_TEAM);

        assertThat(view.lines()).allSatisfy(line -> {
            assertThat(line.scorersLine()).isEmpty();
            assertThat(line.goalkeepersLine()).isEmpty();
        });
    }

    private String goalkeepersLineOf(GoalkeeperRow keeper) {
        GroupPodium podium = new GroupPodium("A", 1, List.of(), List.of(keeper));
        SeasonRecord record = recordWithPodiums(1, "A", new SeasonPodiums(List.of(podium)));
        SeasonHistoryView view = presenter.viewOf(SeasonHistory.of(List.of(record)), USER_TEAM);
        return view.lines().getFirst().goalkeepersLine();
    }

    private static SeasonRecord pastRecord(int seasonNumber, Optional<String> cupWinner,
            Map<String, CupSummary> cupResults, GroupTable... tables) {
        SeasonHonours honours = new SeasonHonours(List.of(tables), cupWinner, cupResults);
        return new SeasonRecord(seasonNumber, RatingLedger.EMPTY, Optional.empty(), SeasonPodiums.none(), honours);
    }

    private static SeasonRecord recordWithPodiums(int seasonNumber, String division, SeasonPodiums podiums) {
        CupSummary noCup = new CupSummary(CupResultKind.NOT_IN_CUP, 0, 0);
        UserSeasonOutcome outcome = new UserSeasonOutcome(division, 1, noCup);
        return new SeasonRecord(seasonNumber, RatingLedger.EMPTY, Optional.of(outcome), podiums);
    }

    private static SeasonRecord recordWithOutcome(int seasonNumber, String division, int position, CupSummary cup) {
        UserSeasonOutcome outcome = new UserSeasonOutcome(division, position, cup);
        return new SeasonRecord(seasonNumber, RatingLedger.EMPTY, Optional.of(outcome));
    }
}

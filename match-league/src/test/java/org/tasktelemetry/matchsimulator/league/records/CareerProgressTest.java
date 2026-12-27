package org.tasktelemetry.matchsimulator.league.records;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.MovementCause;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.market.TransferReason;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.save.SeasonReader;
import org.tasktelemetry.matchsimulator.league.save.SeasonWriter;
import org.tasktelemetry.matchsimulator.league.simulation.MatchCompetition;
import org.tasktelemetry.matchsimulator.league.transition.NextSeasonStarter;

import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

class CareerProgressTest {

    private static final long SEED = 20261227L;
    private static final int VERSION_WITHOUT_CAREER_PROGRESS = 15;

    private final CareerProgressUpdater updater = CareerProgressUpdater.standard();
    private final ProgressRecordExtractor extractor = ProgressRecordExtractor.standard();
    private final JsonMapper json = JsonMapper.builder().build();

    @ParameterizedTest
    @CsvSource({
            "WINS, 2, 0, 1, 1",
            "DEFEATS, 0, 2, 1, 1",
            "DRAWS, 1, 1, 2, 0",
            "UNBEATEN, 1, 1, 0, 1",
            "WINLESS, 1, 1, 1, 0",
            "SCORING, 1, 2, 0, 0",
            "SCORELESS, 0, 0, 1, 0",
            "CLEAN_SHEETS, 0, 0, 1, 1",
            "CONCEDING, 1, 1, 1, 0"
    })
    void aStreakGrowsWhileItIsExtendedAndRestartsAfterItIsBroken(StreakKind kind, int goalsFor, int goalsAgainst,
            int breakingGoalsFor, int breakingGoalsAgainst) {
        PlayedResult extending = leagueResult(goalsFor, goalsAgainst);
        PlayedResult breaking = leagueResult(breakingGoalsFor, breakingGoalsAgainst);

        CareerProgress grown = after(CareerProgress.none(), extending, extending);
        CareerProgress broken = after(grown, breaking);
        CareerProgress restarted = after(broken, extending);

        assertThat(grown.streaks().get(kind)).isEqualTo(new Streak(2, 1));
        assertThat(broken.streaks()).doesNotContainKey(kind);
        assertThat(restarted.streaks().get(kind)).isEqualTo(new Streak(1, 4));
    }

    @Test
    void aStreakCrossesTheSeasonsAndACupShootoutExtendsItAsADraw() {
        Season finished = finishedSeason();
        CareerProgress progress = after(CareerProgress.none(), leagueResult(2, 0));
        finished.recordCareerProgress(progress);
        PlayedResult shootout = new PlayedResult(1, 1, true, MatchCompetition.CUP, Optional.of(true));

        Season next = NextSeasonStarter.standard().startNextSeason(finished);
        CareerProgress continued = after(next.careerProgress(), shootout);

        assertThat(continued.streaks().get(StreakKind.UNBEATEN)).isEqualTo(new Streak(2, 1));
        assertThat(continued.streaks().get(StreakKind.DRAWS)).isEqualTo(new Streak(1, 2));
        assertThat(continued.streaks()).doesNotContainKey(StreakKind.WINS);
    }

    @ParameterizedTest
    @EnumSource(value = RecordKind.class, names = {"WINNING_STREAK", "TOTAL_WINS"})
    void theSameRunBeatingTheRecordIsAnnouncedOnlyOnce(RecordKind kind) {
        RecordKey key = RecordKey.of(kind);
        RecordMark written = RecordMark.ofSingleEvent(2, RecordHolder.of(RecordMatches.OPPONENT_TEAM, 1));
        Season season = seasonWithOneRound(1, 0);
        PlayedResult win = leagueResult(1, 0);
        season.recordCareerProgress(after(CareerProgress.none(), win, win, win));

        RecordBookUpdate third = RecordBook.of(Map.of(key, written)).with(extractor.candidatesOf(season));
        season.recordCareerProgress(after(season.careerProgress(), win));
        RecordBookUpdate fourth = third.book().with(extractor.candidatesOf(season));

        assertThat(third.broken()).extracting(BrokenRecord::key).containsExactly(key);
        assertThat(fourth.broken()).isEmpty();
        assertThat(fourth.book().markOf(key)).map(RecordMark::value).contains(4);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void theSeasonValuesAreProposedByDivisionAndTheCardsOnlyWhenTrackedFromTheStart(boolean tracked) {
        Season season = seasonWithOneRound(2, 1);
        CareerProgress start = tracked ? CareerProgress.none() : CareerProgress.awaitingBackfill(false);
        RecordMatches match = RecordMatches.userAtHome().goals("FFA");
        season.recordCareerProgress(updater.withMatch(start, match.userMatch(), match.summary()));
        String division = userGroupOf(season.league()).division();

        Map<RecordKey, Integer> proposed = proposedBy(season);

        assertThat(proposed)
                .containsEntry(new RecordKey(RecordKind.SEASON_MOST_POINTS, division), 3)
                .containsEntry(new RecordKey(RecordKind.SEASON_MOST_GOALS_SCORED, division), 2)
                .containsEntry(RecordKey.of(RecordKind.TOTAL_WINS), 1)
                .doesNotContainKey(RecordKey.of(RecordKind.TOTAL_DRAWS));
        RecordKey yellowCards = new RecordKey(RecordKind.SEASON_MOST_YELLOW_CARDS, division);
        assertThat(proposed.containsKey(yellowCards)).isEqualTo(tracked);
    }

    @Test
    void aSeasonMaximumStillAtZeroIsNotProposed() {
        Season season = seasonWithOneRound(0, 0);
        String division = userGroupOf(season.league()).division();

        Map<RecordKey, Integer> proposed = proposedBy(season);

        assertThat(proposed)
                .containsEntry(new RecordKey(RecordKind.SEASON_MOST_DRAWS, division), 1)
                .doesNotContainKey(new RecordKey(RecordKind.SEASON_MOST_WINS, division))
                .doesNotContainKey(new RecordKey(RecordKind.SEASON_MOST_GOALS_SCORED, division));
    }

    @Test
    void theCareerStateIsReadBackEqual() {
        Season season = new Season(league());
        CareerProgress progress = richProgress();
        season.recordCareerProgress(progress);

        Season resumed = read(savedDocumentOf(season));

        assertThat(resumed.careerProgress()).isEqualTo(progress);
    }

    @Test
    void aNewSeasonIsReadBackWithNothingToBackfill() {
        Season season = Season.started(league());

        Season resumed = read(savedDocumentOf(season));

        assertThat(resumed.careerProgress()).isEqualTo(CareerProgress.none());
    }

    @ParameterizedTest
    @CsvSource({"0, true", "1, false"})
    void aSaveOfThePreviousVersionAwaitsTheBackfill(int closedRounds, boolean contourTracked) {
        Season season = closedRounds == 0 ? new Season(league()) : seasonWithOneRound(1, 0);
        ObjectNode former = savedDocumentOf(season);
        former.put("formatVersion", VERSION_WITHOUT_CAREER_PROGRESS);

        Season resumed = read(former);

        assertThat(resumed.careerProgress()).isEqualTo(CareerProgress.awaitingBackfill(contourTracked));
    }

    @ParameterizedTest
    @MethodSource("matchesAndTheirTotals")
    void theTotalsFollowTheOfficialResultOfTheMatch(RecordMatches match, Map<RecordKind, Integer> expected) {
        CareerProgress progress = updater.withMatch(CareerProgress.none(), match.userMatch(), match.summary());

        expected.forEach((kind, value) -> assertThat(totalOf(progress, kind)).as(kind.name()).isEqualTo(value));
    }

    @Test
    void theStatisticsTotalsAreSplitBetweenTheUserAndTheOpponent() {
        RecordMatches match = RecordMatches.userAway()
                .penaltyGoalFor(MatchPeriod.FIRST_HALF, 100)
                .penaltyGoalAgainst(MatchPeriod.FIRST_HALF, 200)
                .penaltyGoalAgainst(MatchPeriod.SECOND_HALF, 300);

        CareerProgress progress = updater.withMatch(CareerProgress.none(), match.userMatch(), match.summary());

        assertThat(totalOf(progress, RecordKind.TOTAL_SHOTS)).isEqualTo(14);
        assertThat(totalOf(progress, RecordKind.TOTAL_SHOTS_CONCEDED)).isEqualTo(9);
        assertThat(totalOf(progress, RecordKind.TOTAL_EXPECTED_GOALS)).isEqualTo(175);
        assertThat(totalOf(progress, RecordKind.TOTAL_EXPECTED_GOALS_CONCEDED)).isEqualTo(85);
        assertThat(totalOf(progress, RecordKind.TOTAL_FOULS_COMMITTED)).isEqualTo(11);
        assertThat(totalOf(progress, RecordKind.TOTAL_FOULS_SUFFERED)).isEqualTo(13);
        assertThat(totalOf(progress, RecordKind.TOTAL_PENALTY_GOALS_SCORED)).isEqualTo(1);
        assertThat(totalOf(progress, RecordKind.TOTAL_PENALTY_GOALS_CONCEDED)).isEqualTo(2);
    }

    @Test
    void aTransferIsCountedOnceInTheSameRoundAndAgainInTheNextOne() {
        Optional<String> noSeller = Optional.empty();
        Optional<String> userSeller = Optional.of(RecordMatches.USER_TEAM);
        List<Transfer> transfers = List.of(
                new Transfer(PlayerId.of(1), "Bought", noSeller, RecordMatches.USER_TEAM, 500,
                        TransferReason.USER_PURCHASE),
                new Transfer(PlayerId.of(2), "Sold", userSeller, RecordMatches.OPPONENT_TEAM, 300,
                        TransferReason.BARGAIN));

        CareerProgress once = CareerProgress.none()
                .withMarketActivity(3, transfers)
                .withMarketActivity(3, transfers);
        CareerProgress nextRound = once.withMarketActivity(4, transfers);

        assertThat(totalOf(once, RecordKind.TOTAL_PURCHASES)).isEqualTo(1);
        assertThat(totalOf(once, RecordKind.TOTAL_MONEY_SPENT)).isEqualTo(500);
        assertThat(totalOf(once, RecordKind.TOTAL_SALES)).isEqualTo(1);
        assertThat(totalOf(once, RecordKind.TOTAL_MONEY_EARNED)).isEqualTo(300);
        assertThat(totalOf(nextRound, RecordKind.TOTAL_PURCHASES)).isEqualTo(2);
    }

    @Test
    void onlyTheNewMovementsAreCountedEvenAfterTheLogIsCut() {
        List<FinancialMovement> firstLog = revenues(1, 30);
        List<FinancialMovement> cutLog = revenues(6, 35);

        CareerProgress progress = CareerProgress.none()
                .withEconomyMovements(firstLog)
                .withEconomyMovements(cutLog)
                .withEconomyMovements(cutLog);

        assertThat(totalOf(progress, RecordKind.TOTAL_MATCH_REVENUE)).isEqualTo(350);
    }

    @Test
    void theMovementsAreSummedByWhatTheyPayFor() {
        List<FinancialMovement> log = List.of(
                movement(MovementCause.SERIES_SHARE, 100, 100),
                movement(MovementCause.SALARIES, -40, 60),
                movement(MovementCause.TRANSFER_SALARY, -5, 55),
                movement(MovementCause.TRANSFER_SALE, 20, 75));

        CareerProgress progress = CareerProgress.none().withEconomyMovements(log);

        assertThat(totalOf(progress, RecordKind.TOTAL_SERIES_SHARES)).isEqualTo(100);
        assertThat(totalOf(progress, RecordKind.TOTAL_SALARIES_PAID)).isEqualTo(45);
        assertThat(progress.totals().values()).hasSize(2);
    }

    @Test
    void theKeptMovementsHoldTheSaleOfAWholeRosterWithShareAndSalaries() {
        int keptMovements = EconomyProfile.defaults().clubs().keptMovements();
        int maximumPlayers = MarketProfile.defaults().roster().maximumPlayers();

        assertThat(keptMovements).isGreaterThanOrEqualTo(maximumPlayers + 2);
    }

    private static Stream<Arguments> matchesAndTheirTotals() {
        return Stream.of(
                Arguments.of(RecordMatches.userAtHome().goals("FFA"),
                        Map.of(RecordKind.TOTAL_WINS, 1, RecordKind.TOTAL_HOME_WINS, 1,
                                RecordKind.TOTAL_AWAY_WINS, 0, RecordKind.TOTAL_POINTS, 3)),
                Arguments.of(RecordMatches.userAway().goals("A"),
                        Map.of(RecordKind.TOTAL_DEFEATS, 1, RecordKind.TOTAL_AWAY_DEFEATS, 1,
                                RecordKind.TOTAL_SCORELESS_MATCHES, 1, RecordKind.TOTAL_POINTS, 0)),
                Arguments.of(RecordMatches.userAtHome().inCup().goals("FA").wonOnShootout(),
                        Map.of(RecordKind.TOTAL_DRAWS, 1, RecordKind.TOTAL_CUP_SHOOTOUTS_WON, 1,
                                RecordKind.TOTAL_CUP_MATCHES_WON, 0, RecordKind.TOTAL_HOME_DRAWS, 0,
                                RecordKind.TOTAL_POINTS, 0)),
                Arguments.of(RecordMatches.userAway().goals("F").suspended(0, 3),
                        Map.of(RecordKind.TOTAL_GOALS_CONCEDED, 3, RecordKind.TOTAL_GOALS_SCORED, 0,
                                RecordKind.TOTAL_AWAY_DEFEATS, 1, RecordKind.TOTAL_COMEBACKS_CONCEDED, 0)));
    }

    private PlayedResult leagueResult(int goalsFor, int goalsAgainst) {
        return new PlayedResult(goalsFor, goalsAgainst, true, MatchCompetition.LEAGUE, Optional.empty());
    }

    private CareerProgress after(CareerProgress start, PlayedResult... results) {
        CareerProgress progress = start;
        for (PlayedResult result : results) {
            progress = updater.withResult(progress, result);
        }
        return progress;
    }

    private int totalOf(CareerProgress progress, RecordKind kind) {
        RecordKey key = RecordKey.of(kind);
        return progress.totals().valueOf(key);
    }

    private Map<RecordKey, Integer> proposedBy(Season season) {
        return extractor.candidatesOf(season).stream()
                .collect(Collectors.toMap(RecordCandidate::key, candidate -> candidate.mark().value()));
    }

    private League league() {
        League league = LeagueFactory.standard().generated(SEED);
        String userTeam = league.groups().getFirst().calendar().fixturesOf(1).getFirst().home();
        return league.withUserTeam(userTeam);
    }

    private LeagueGroup userGroupOf(League league) {
        return league.groups().getFirst();
    }

    private Season seasonWithOneRound(int homeGoals, int awayGoals) {
        Season season = new Season(league());
        closeRound(season, 1, homeGoals, awayGoals);
        return season;
    }

    private Season finishedSeason() {
        Season season = new Season(league());
        int roundCount = season.league().groups().getFirst().calendar().roundCount();
        IntStream.rangeClosed(1, roundCount)
                .forEach(round -> closeRound(season, round, 1, 0));
        return season;
    }

    private void closeRound(Season season, int round, int homeGoals, int awayGoals) {
        List<MatchResult> results = season.league().groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .map(fixture -> new MatchResult(round, fixture.home(), fixture.away(), homeGoals, awayGoals))
                .toList();
        season.closeRound(results);
    }

    private CareerProgress richProgress() {
        Map<StreakKind, Streak> streaks = Map.of(StreakKind.WINS, new Streak(3, 5));
        SeasonCounters counters = new SeasonCounters(1, 2, 3, 4, 5);
        CareerProgress.ConsecutiveSeasons consecutive = new CareerProgress.ConsecutiveSeasons(1, 2, 3, 0);
        SortedMap<RecordKey, Integer> totals = new TreeMap<>();
        totals.put(RecordKey.of(RecordKind.TOTAL_WINS), 8);
        totals.put(new RecordKey(RecordKind.TOTAL_LEAGUE_TITLES_IN_DIVISION, "A"), 1);
        List<CountedTransfer> transfers = List.of(
                new CountedTransfer(2, PlayerId.of(1), Optional.empty(), RecordMatches.USER_TEAM, 500),
                new CountedTransfer(2, PlayerId.of(2), Optional.of(RecordMatches.USER_TEAM),
                        RecordMatches.OPPONENT_TEAM, 300));
        return new CareerProgress(7L, false, BackfillStatus.BOOK_ONLY, 9, streaks, counters, consecutive,
                new CareerTotals(totals), new LinkedHashSet<>(transfers), revenues(1, 2));
    }

    private List<FinancialMovement> revenues(int first, int last) {
        List<FinancialMovement> movements = new ArrayList<>();
        for (int number = first; number <= last; number++) {
            movements.add(movement(MovementCause.MATCH_REVENUE, 10, number * 10));
        }
        return movements;
    }

    private FinancialMovement movement(MovementCause cause, int amount, int balanceAfter) {
        return new FinancialMovement(cause, amount, balanceAfter, 1, List.of("Adria"));
    }

    private ObjectNode savedDocumentOf(Season season) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        new SeasonWriter().write(season, output);
        return (ObjectNode) json.readTree(output.toByteArray());
    }

    private Season read(ObjectNode save) {
        byte[] content = json.writeValueAsBytes(save);
        return new SeasonReader().read(new ByteArrayInputStream(content));
    }
}

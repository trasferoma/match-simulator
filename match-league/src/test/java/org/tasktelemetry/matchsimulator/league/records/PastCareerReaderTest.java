package org.tasktelemetry.matchsimulator.league.records;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.league.CupSeasons;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.MovementCause;
import org.tasktelemetry.matchsimulator.league.history.SeasonHistory;
import org.tasktelemetry.matchsimulator.league.history.SeasonRecord;
import org.tasktelemetry.matchsimulator.league.history.UserSeasonOutcome;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.transition.CupResultKind;
import org.tasktelemetry.matchsimulator.league.transition.CupSummary;

class PastCareerReaderTest {

    private static final String USER = "a1";
    private static final int CURRENT_SEASON = 4;
    private static final CupSummary NO_CUP = new CupSummary(CupResultKind.NOT_IN_CUP, 0, 0);
    private static final CupSummary CUP_WON = new CupSummary(CupResultKind.WINNER, 0, 0);
    private static final CupSummary OUT_AT_THE_SECOND_TURN = new CupSummary(CupResultKind.ELIMINATED, 2, 4);

    private final RecordKeeper keeper = RecordKeeper.standard();

    @Test
    void thePastSeasonsGiveTotalsRunsPositionsAndCupRunsByDivision() {
        Season season = seasonWithHistory(
                pastSeason(1, "B", 1, OUT_AT_THE_SECOND_TURN),
                pastSeason(2, "A", 1, CUP_WON),
                pastSeason(3, "A", 2, NO_CUP));

        RecordBook book = keeper.initialize(season, RecordBook.empty());

        CareerProgress state = season.careerProgress();
        assertThat(totalOf(state, RecordKind.TOTAL_LEAGUE_TITLES)).isEqualTo(2);
        assertThat(totalOf(state, RecordKind.TOTAL_PROMOTIONS)).isEqualTo(1);
        assertThat(totalOf(state, RecordKind.TOTAL_CUPS_WON)).isEqualTo(1);
        assertThat(state.totals().valueOf(new RecordKey(RecordKind.TOTAL_SEASONS_PLAYED_IN_DIVISION, "A")))
                .isEqualTo(2);
        assertThat(valueIn(book, RecordKey.of(RecordKind.CONSECUTIVE_LEAGUE_TITLES))).contains(2);
        assertThat(valueIn(book, RecordKey.of(RecordKind.CONSECUTIVE_PROMOTIONS))).contains(1);
        assertThat(valueIn(book, RecordKey.of(RecordKind.BEST_CUP_RUN))).contains(3);
        assertThat(valueIn(book, RecordKey.of(RecordKind.WORST_CUP_RUN))).contains(1);
        assertThat(valueIn(book, new RecordKey(RecordKind.SEASON_WORST_POSITION, "A"))).contains(2);
        assertThat(valueIn(book, new RecordKey(RecordKind.SEASON_BEST_POSITION, "B"))).contains(1);
        assertThat(state.consecutiveSeasons()).isEqualTo(CareerProgress.ConsecutiveSeasons.none());
    }

    @ParameterizedTest
    @CsvSource({"2, 3, 2, 2", "1, 3, 1, 1", "1, 2, 2, 0"})
    void aMissingSeasonInterruptsTheRuns(int first, int second, int recorded, int carried) {
        Season season = seasonWithHistory(pastSeason(first, "A", 1, NO_CUP), pastSeason(second, "A", 1, NO_CUP));

        RecordBook book = keeper.initialize(season, RecordBook.empty());

        assertThat(valueIn(book, RecordKey.of(RecordKind.CONSECUTIVE_LEAGUE_TITLES))).contains(recorded);
        assertThat(season.careerProgress().consecutiveSeasons().leagueTitles()).isEqualTo(carried);
    }

    @Test
    void theCurrentSeasonIsReplayedWithTheCupTiesBetweenTheRounds() {
        Season season = CupSeasons.finishedWithCup(CupSeasons.twoSeriesLeague(USER), USER, 3);
        season.recordCareerProgress(CareerProgress.awaitingBackfill(false));

        RecordBook book = keeper.initialize(season, RecordBook.empty());

        assertThat(valueIn(book, RecordKey.of(RecordKind.WINNING_STREAK))).contains(7);
        assertThat(season.careerProgress().streaks().get(StreakKind.WINS)).isEqualTo(new Streak(1, 9));
        assertThat(totalOf(season.careerProgress(), RecordKind.TOTAL_MATCHES_PLAYED)).isEqualTo(9);
        assertThat(totalOf(season.careerProgress(), RecordKind.TOTAL_CUP_MATCHES_LOST)).isEqualTo(1);
    }

    @Test
    void aPendingSaveIsCountedOnceAndOnlyProposedToTheBookAfterwards() {
        Season season = new Season(CupSeasons.twoSeriesLeague(USER), List.of(), Absences.none(), Cup.none(), 1,
                RatingLedger.EMPTY);
        season.recordCareerProgress(CareerProgress.awaitingBackfill(false));
        FinancialMovement revenue = new FinancialMovement(MovementCause.MATCH_REVENUE, 200, 1200, 0, List.of());
        RecordKeeperTest.openEconomy(season, 1200, List.of(revenue));
        RecordKeeperTest.recordTransfers(season);

        RecordBook first = keeper.initialize(season, RecordBook.empty());
        CareerProgress seeded = season.careerProgress();
        RecordBook again = keeper.initialize(season, RecordBook.empty());

        assertThat(seeded.backfill()).isEqualTo(BackfillStatus.BOOK_ONLY);
        assertThat(totalOf(seeded, RecordKind.TOTAL_MATCH_REVENUE)).isEqualTo(200);
        assertThat(totalOf(seeded, RecordKind.TOTAL_MONEY_SPENT)).isEqualTo(500);
        assertThat(season.careerProgress()).isEqualTo(seeded);
        assertThat(again).isEqualTo(first);
        assertThat(first.entries()).doesNotContainKey(RecordKey.of(RecordKind.TOTAL_YELLOW_CARDS));
    }

    @Test
    void aPastReadAgainAfterEarlierSeasonsNumbersTheStreaksAsTheCareerDoes() {
        Season season = CupSeasons.finishedWithCup(CupSeasons.twoSeriesLeague(USER), USER, 3);
        CareerProgress afterEarlierSeasons = CareerProgress.none()
                .withCareerIdIfUnassigned(7L)
                .withMatchesPlayed(49)
                .withStateSeeded();
        season.recordCareerProgress(afterEarlierSeasons);

        RecordBook book = keeper.initialize(season, RecordBook.empty());

        assertThat(book.markOf(RecordKey.of(RecordKind.WINNING_STREAK)))
                .map(RecordMark::runId)
                .contains("7:streak:WINS:41");
    }

    @Test
    void aNewCareerIsNotBackfilled() {
        Season season = seasonWithHistory(pastSeason(3, "A", 1, NO_CUP));
        season.recordCareerProgress(CareerProgress.none());

        RecordBook book = keeper.initialize(season, RecordBook.empty());

        assertThat(book).isEqualTo(RecordBook.empty());
        assertThat(season.careerProgress()).isEqualTo(CareerProgress.none());
    }

    private Season seasonWithHistory(SeasonRecord... records) {
        Season season = Season.started(CupSeasons.twoSeriesLeague(USER), CURRENT_SEASON);
        season.recordHistory(SeasonHistory.of(List.of(records)));
        season.recordCareerProgress(CareerProgress.awaitingBackfill(true));
        return season;
    }

    private SeasonRecord pastSeason(int number, String division, int position, CupSummary cup) {
        UserSeasonOutcome outcome = new UserSeasonOutcome(division, position, cup);
        return new SeasonRecord(number, RatingLedger.EMPTY, Optional.of(outcome));
    }

    private int totalOf(CareerProgress progress, RecordKind kind) {
        return progress.totals().valueOf(RecordKey.of(kind));
    }

    private Optional<Integer> valueIn(RecordBook book, RecordKey key) {
        return book.markOf(key).map(RecordMark::value);
    }
}

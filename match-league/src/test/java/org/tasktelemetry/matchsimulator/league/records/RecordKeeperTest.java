package org.tasktelemetry.matchsimulator.league.records;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.tasktelemetry.matchsimulator.league.CupSeasons;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.ClubSize;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.management.morale.LeagueMorale;
import org.tasktelemetry.matchsimulator.league.management.morale.TeamMorale;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.market.TransferReason;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;

class RecordKeeperTest {

    private static final String USER = "a1";
    private static final String RIVAL = "a2";
    private static final RecordHolder FORMER_HOLDER = RecordHolder.of("Adria", 1);

    private final RecordKeeper keeper = RecordKeeper.standard();

    @Test
    void theFirstSeasonOfANewCareerProducesSeasonRecords() {
        Season template = finished(USER, 1);
        Season season = new Season(template.league(), template.closedResults().subList(0, 1));

        RecordBook book = playedBy(season, USER).book();

        RecordKey mostPoints = new RecordKey(RecordKind.SEASON_MOST_POINTS, "A");
        assertThat(book.markOf(mostPoints)).map(RecordMark::value).contains(3);
    }

    @ParameterizedTest
    @CsvSource({
            "a1, CONSECUTIVE_LEAGUE_TITLES",
            "a1, CONSECUTIVE_CUPS",
            "b1, CONSECUTIVE_PROMOTIONS",
            "a4, CONSECUTIVE_RELEGATIONS"
    })
    void aStreakOfSeasonsIsAnnouncedOnceUntilItIsInterrupted(String userTeam, RecordKind kind) {
        RecordKey key = RecordKey.of(kind);
        RecordBook written = RecordBook.of(Map.of(key, RecordMark.ofSingleEvent(1, FORMER_HOLDER)));

        Season first = finished(userTeam, CupSeasons.NEVER);
        RecordBookUpdate firstClosing = playedBy(first, userTeam, written);
        Season second = followingFinished(first, userTeam, 2);
        RecordBookUpdate secondClosing = playedBy(second, userTeam, firstClosing.book());
        Season third = followingFinished(second, userTeam, 3);
        RecordBookUpdate thirdClosing = playedBy(third, userTeam, secondClosing.book());
        Season resumed = followingFinished(third, userTeam, 8);
        resumed.recordCareerProgress(resumed.careerProgress()
                .withConsecutiveSeasons(new CareerProgress.ConsecutiveSeasons(3, 3, 3, 3)));
        RecordBookUpdate resumedClosing = playedBy(resumed, userTeam, thirdClosing.book());

        assertThat(firstClosing.broken()).extracting(BrokenRecord::key).doesNotContain(key);
        assertThat(secondClosing.broken()).extracting(BrokenRecord::key).contains(key);
        assertThat(thirdClosing.broken()).extracting(BrokenRecord::key).doesNotContain(key);
        assertThat(resumedClosing.broken()).extracting(BrokenRecord::key).contains(key);
    }

    @Test
    void closingTheSeasonRecordsRunsCupRunAndValidZeroMinimaButNoEmptyRun() {
        Season season = finished(USER, CupSeasons.NEVER);

        RecordBook book = playedBy(season, USER).book();

        assertThat(book.markOf(RecordKey.of(RecordKind.CONSECUTIVE_LEAGUE_TITLES))).map(RecordMark::value)
                .contains(1);
        assertThat(book.markOf(RecordKey.of(RecordKind.BEST_CUP_RUN))).map(RecordMark::value).contains(3);
        assertThat(book.markOf(RecordKey.of(RecordKind.TOTAL_LEAGUE_TITLES))).map(RecordMark::value).contains(1);
        assertThat(book.markOf(new RecordKey(RecordKind.SEASON_FEWEST_DEFEATS, "A"))).map(RecordMark::value)
                .contains(0);
        assertThat(book.entries()).doesNotContainKeys(RecordKey.of(RecordKind.CONSECUTIVE_PROMOTIONS),
                RecordKey.of(RecordKind.CONSECUTIVE_RELEGATIONS));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void balanceMoraleAndApprovalAreRecordedAfterATurnAndAfterAClubChange(boolean afterATurn) {
        Season season = new Season(CupSeasons.twoSeriesLeague(USER));
        openEconomy(season, 1000, List.of());
        season.recordMorale(LeagueMorale.neutral().with(USER, new TeamMorale(700, 0, 0)));
        season.recordManagementApproval(new ManagementApproval(800, 0, 0, 0, List.of(), List.of()));

        RecordBook book = afterATurn
                ? playedBy(season, USER).book()
                : keeper.afterClubChange(season, RecordBook.empty()).book();

        assertThat(book.markOf(RecordKey.of(RecordKind.HIGHEST_BALANCE))).map(RecordMark::value).contains(1000);
        assertThat(book.markOf(RecordKey.of(RecordKind.LOWEST_MORALE))).map(RecordMark::value).contains(700);
        assertThat(book.markOf(RecordKey.of(RecordKind.HIGHEST_APPROVAL))).map(RecordMark::value).contains(800);
    }

    @Test
    void aPurchaseBreaksTheMarketTotalAtOnceAndIsCountedOnceAlsoAfterACupTurn() {
        RecordKey moneySpent = RecordKey.of(RecordKind.TOTAL_MONEY_SPENT);
        RecordBook written = RecordBook.of(Map.of(moneySpent, RecordMark.ofSingleEvent(100, FORMER_HOLDER)));
        Season season = new Season(CupSeasons.twoSeriesLeague(USER));
        openEconomy(season, 1000, List.of());
        recordTransfers(season);

        RecordBookUpdate bought = keeper.afterClubChange(season, written);
        RecordMatches cupMatch = matchOf(USER).inCup().goalFor();
        keeper.afterUserMatch(season, cupMatch.userMatch(), cupMatch.summary(), bought.book());

        assertThat(bought.broken()).extracting(BrokenRecord::key).contains(moneySpent);
        assertThat(bought.book().markOf(RecordKey.of(RecordKind.MOST_EXPENSIVE_PURCHASE)))
                .map(mark -> mark.holder().playerName())
                .contains("Bought");
        assertThat(bought.book().markOf(RecordKey.of(RecordKind.MOST_EXPENSIVE_SALE)))
                .map(mark -> mark.holder().playerName())
                .contains("Sold");
        assertThat(season.careerProgress().totals().valueOf(RecordKey.of(RecordKind.TOTAL_PURCHASES)))
                .isEqualTo(1);
    }

    @Test
    void aClubChangeInAFinishedSeasonSumsNeitherSeasonTotalsNorRuns() {
        Season season = finished(USER, CupSeasons.NEVER);

        keeper.afterClubChange(season, RecordBook.empty());

        assertThat(season.careerProgress().totals()).isEqualTo(CareerTotals.none());
        assertThat(season.careerProgress().consecutiveSeasons())
                .isEqualTo(CareerProgress.ConsecutiveSeasons.none());
    }

    static void openEconomy(Season season, int userBalance, List<FinancialMovement> userMovements) {
        Map<PlayerId, PlayerContract> contracts = new LinkedHashMap<>();
        Map<String, ClubAccount> accounts = new LinkedHashMap<>();
        for (LeagueGroup group : season.league().groups()) {
            for (LeagueTeam team : group.teams()) {
                team.playerIds().forEach(id -> contracts.put(id, new PlayerContract(10, 2)));
                accounts.put(team.name(), new ClubAccount(ClubSize.MEDIUM, 0, List.of()));
            }
        }
        String userTeam = season.league().userTeamName();
        accounts.put(userTeam, new ClubAccount(ClubSize.MEDIUM, userBalance, userMovements));
        season.recordEconomy(LeagueEconomy.of(ContractBook.of(contracts), accounts));
    }

    static void recordTransfers(Season season) {
        String userTeam = season.league().userTeamName();
        Optional<String> noSeller = Optional.empty();
        List<Transfer> transfers = List.of(
                new Transfer(PlayerId.of(901), "Bought", noSeller, userTeam, 500, TransferReason.USER_PURCHASE),
                new Transfer(PlayerId.of(902), "Sold", Optional.of(userTeam), RIVAL, 300, TransferReason.BARGAIN));
        season.recordMarket(TransferMarket.of(List.of(), List.of(), transfers));
    }

    private Season finished(String userTeam, int turnOfDefeat) {
        return CupSeasons.finishedWithCup(CupSeasons.twoSeriesLeague(userTeam), userTeam, turnOfDefeat);
    }

    private Season followingFinished(Season previous, String userTeam, int seasonNumber) {
        Season template = finished(userTeam, CupSeasons.NEVER);
        Season season = new Season(template.league(), template.closedResults(), Absences.none(), template.cup(),
                seasonNumber, RatingLedger.EMPTY);
        season.recordCareerProgress(previous.careerProgress().forNextSeason());
        return season;
    }

    private RecordMatches matchOf(String userTeam) {
        return RecordMatches.userAtHome().between(TestSquads.squad(userTeam), TestSquads.squad("Adria"));
    }

    private RecordBookUpdate playedBy(Season season, String userTeam) {
        return playedBy(season, userTeam, RecordBook.empty());
    }

    private RecordBookUpdate playedBy(Season season, String userTeam, RecordBook book) {
        RecordMatches match = matchOf(userTeam).goalFor();
        return keeper.afterUserMatch(season, match.userMatch(), match.summary(), book);
    }
}

package org.tasktelemetry.matchsimulator.league.simulation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.TreeMap;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.MovementCause;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.TierBand;
import org.tasktelemetry.matchsimulator.league.management.ApprovalChange;
import org.tasktelemetry.matchsimulator.league.management.ApprovalReason;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.ExternalMatchResult;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter;

class EconomySimulationTest {

    private static final long LEAGUE_SEED = 77L;
    private static final int ROUNDS_OF_THE_SEASON = 10;
    private static final int FIFTH_ROUND = 5;
    private static final int RED_BALANCE = -10_000_000;
    private static final int PLENTIFUL_BALANCE = 10_000_000;
    private static final int NEGATIVE_FINANCES_TENTHS = -80;

    private final LeagueSimulator simulator = LeagueSimulator.standard();
    private final FirstSeasonStarter starter = FirstSeasonStarter.standardWithoutMarket();

    @Test
    void everyClosedRoundCreditsTheRevenueToTheHomeClubsOfThatRound() {
        Season season = starter.start(leagueWithUser());

        while (!season.isOver()) {
            LeagueEconomy before = season.economy();
            int round = season.nextRound();
            simulator.simulateRound(season);
            assertHomeClubsEarned(before, season.economy(), fixturesOfRound(season.league(), round));
        }
    }

    @Test
    void thePlayedRoundOfTheUserCreditsTheRevenueToo() {
        League league = leagueWithUser();
        Season season = starter.start(league);
        LeagueEconomy before = season.economy();
        ExternalMatchResult userResult = userDrawOfTheNextRound(season);

        simulator.playRound(season, userResult);

        assertHomeClubsEarned(before, season.economy(), fixturesOfRound(league, 1));
    }

    @Test
    void theCupTurnsDoNotTouchTheEconomy() {
        League league = leagueWithUser();
        Map<Integer, CupTie> userTies = userTiesByTurn(league);
        Season season = starter.start(league);

        while (!isUserCupTurnWaiting(season, userTies)) {
            simulator.playRound(season, userDrawOfTheNextRound(season));
        }
        int waitingTurn = season.pendingCupTurn().getAsInt();
        LeagueEconomy beforeTheTurn = season.economy();
        simulator.playCupTurn(season, userTies.get(waitingTurn));

        assertThat(season.pendingCupTurn()).isEmpty();
        assertThat(season.economy()).isEqualTo(beforeTheTurn);
    }

    @Test
    void theApprovalFallsByEightPointsEveryFifthRoundWhenTheBalanceIsRed() {
        League league = leagueWithUser();
        Season reference = Season.started(league);
        Season red = seasonWithUserBalance(league, RED_BALANCE);

        for (int round = 1; round < ROUNDS_OF_THE_SEASON; round++) {
            simulator.simulateRound(reference);
            simulator.simulateRound(red);
            int differenceTenths = differenceOfApprovals(red, reference);
            assertThat(differenceTenths).as("round " + round).isEqualTo(expectedDifferenceAfter(round));
        }
    }

    @Test
    void theApprovalAtTheEndOfTheSeasonIsLowerWhenTheBalanceIsRed() {
        League league = leagueWithUser();
        Season reference = Season.started(league);
        Season red = seasonWithUserBalance(league, RED_BALANCE);

        simulator.simulateSeason(reference);
        simulator.simulateSeason(red);

        assertThat(red.isOver()).isTrue();
        assertThat(differenceOfApprovals(red, reference)).isNegative();
    }

    @Test
    void theApprovalReadsTheBalanceAlreadyUpdatedByTheRound() {
        League league = leagueWithUserHostingInRound(FIFTH_ROUND);
        Season season = seasonWithUserBalance(league, RED_BALANCE);
        String userTeam = league.userTeamName();

        while (season.closedRoundCount() < FIFTH_ROUND) {
            simulator.simulateRound(season);
        }

        ClubAccount account = season.economy().account(userTeam);
        FinancialMovement lastMovement = account.movements().getLast();
        ApprovalChange financesChange = latestNegativeFinancesChange(season.managementApproval());
        assertThat(lastMovement.closedRounds()).isEqualTo(FIFTH_ROUND);
        assertThat(lastMovement.cause()).isEqualTo(MovementCause.MATCH_REVENUE);
        assertThat(account.balanceThousands()).isGreaterThan(RED_BALANCE);
        assertThat(financesChange.arguments().get(0)).isEqualTo(String.valueOf(account.balanceThousands()));
    }

    @Test
    void aSeasonWithoutTheEconomyStaysWithoutItAndGivesTheSameResultsAndApprovalAsOneWithPlentyOfMoney() {
        League league = leagueWithUser();
        Season withoutEconomy = Season.started(league);
        Season plentiful = seasonWithUserBalance(league, PLENTIFUL_BALANCE);

        for (int round = 1; round <= ROUNDS_OF_THE_SEASON; round++) {
            simulator.simulateRound(withoutEconomy);
            simulator.simulateRound(plentiful);
            assertThat(withoutEconomy.economy().isOpen()).isFalse();
            assertThat(plentiful.managementApproval()).as("round " + round)
                    .isEqualTo(withoutEconomy.managementApproval());
        }
        assertThat(plentiful.closedResults()).isEqualTo(withoutEconomy.closedResults());
    }

    @Test
    void theSameSeedGivesTheSameEconomyAndTheSameApproval() {
        Season first = seasonWithUserBalance(leagueWithUser(), RED_BALANCE);
        Season second = seasonWithUserBalance(leagueWithUser(), RED_BALANCE);

        simulator.simulateSeason(first);
        simulator.simulateSeason(second);

        assertThat(second.economy()).isEqualTo(first.economy());
        assertThat(second.managementApproval()).isEqualTo(first.managementApproval());
    }

    private static int expectedDifferenceAfter(int round) {
        int reviewedRounds = round / FIFTH_ROUND;
        return reviewedRounds * NEGATIVE_FINANCES_TENTHS;
    }

    private Season seasonWithUserBalance(League league, int balanceThousands) {
        Season season = starter.start(league);
        LeagueEconomy economy = season.economy();
        String userTeam = league.userTeamName();
        ClubAccount opened = economy.account(userTeam);
        List<FinancialMovement> noMovements = List.of();
        ClubAccount forced = new ClubAccount(opened.size(), balanceThousands, noMovements);
        LeagueEconomy withForcedBalance = economy.withAccount(userTeam, forced);
        season.recordEconomy(withForcedBalance);
        return season;
    }

    private void assertHomeClubsEarned(LeagueEconomy before, LeagueEconomy after, List<Fixture> fixtures) {
        for (Fixture fixture : fixtures) {
            String home = fixture.home();
            int balanceBefore = before.account(home).balanceThousands();
            int balanceAfter = after.account(home).balanceThousands();
            assertThat(balanceAfter).as(home).isGreaterThan(balanceBefore);
        }
    }

    private ApprovalChange latestNegativeFinancesChange(ManagementApproval approval) {
        List<ApprovalChange> older = approval.recentChanges();
        List<ApprovalChange> newest = approval.lastClosingChanges();
        List<ApprovalChange> all = Stream.concat(older.stream(), newest.stream())
                .filter(change -> change.reason() == ApprovalReason.FINANCES_NEGATIVE)
                .toList();
        return all.getLast();
    }

    private static List<Fixture> fixturesOfRound(League league, int round) {
        return league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .toList();
    }

    private Map<Integer, CupTie> userTiesByTurn(League league) {
        Season reference = Season.started(league);
        simulator.simulateSeason(reference);
        String userTeam = league.userTeamName();
        Map<Integer, CupTie> userTies = new TreeMap<>();
        for (CupTurnResult turn : reference.cup().closedTurns()) {
            turn.ties().stream()
                    .filter(tie -> tie.home().equals(userTeam) || tie.away().equals(userTeam))
                    .findFirst()
                    .ifPresent(tie -> userTies.put(turn.turn(), tie));
        }
        return userTies;
    }

    private boolean isUserCupTurnWaiting(Season season, Map<Integer, CupTie> userTies) {
        OptionalInt waitingTurn = season.pendingCupTurn();
        return waitingTurn.isPresent() && userTies.containsKey(waitingTurn.getAsInt());
    }

    private static int differenceOfApprovals(Season season, Season reference) {
        int seasonTenths = season.managementApproval().valueTenths();
        int referenceTenths = reference.managementApproval().valueTenths();
        return seasonTenths - referenceTenths;
    }

    private ExternalMatchResult userDrawOfTheNextRound(Season season) {
        Fixture userFixture = season.userFixtureOfNextRound().orElseThrow();
        return new ExternalMatchResult(userFixture.home(), userFixture.away(), 1, 1);
    }

    private static League leagueWithUser() {
        League league = leagueWithoutUser();
        String firstTeam = league.groups().get(0).teams().get(0).name();
        return league.withUserTeam(firstTeam);
    }

    private static League leagueWithUserHostingInRound(int round) {
        League league = leagueWithoutUser();
        List<Fixture> fixtures = fixturesOfRound(league, round);
        String host = fixtures.get(0).home();
        return league.withUserTeam(host);
    }

    private static League leagueWithoutUser() {
        TierBand medium = new TierBand(TeamTier.MEDIUM, 3, 62, 70);
        TierBand weak = new TierBand(TeamTier.WEAK, 3, 55, 61);
        DivisionProfile upper = new DivisionProfile("A", 1, List.of(medium, weak), 0);
        DivisionProfile lower = DivisionProfile.lowerThan(upper, "B", -10);
        AgeProfile ageProfile = AgeProfile.defaults();
        LeagueProfile profile = new LeagueProfile(List.of(upper, lower), 3, 40, 70, ageProfile);
        return LeagueFactory.standard().create(profile, LEAGUE_SEED);
    }
}

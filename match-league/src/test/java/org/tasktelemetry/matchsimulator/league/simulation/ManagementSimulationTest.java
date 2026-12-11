package org.tasktelemetry.matchsimulator.league.simulation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.TierBand;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.management.ManagementApprovalUpdater;
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.ExternalMatchResult;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.transition.NextSeasonStarter;

class ManagementSimulationTest {

    private static final long LEAGUE_SEED = 77L;
    private static final int SEASONS = 3;

    private final LeagueSimulator simulator = LeagueSimulator.standard();
    private final ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();
    private final NextSeasonStarter starter = NextSeasonStarter.standard();
    private final ManagementProfile profile = ManagementProfile.defaults();

    @Test
    void simulatingEveryRoundOfASeasonWithTheUserUpdatesTheApprovalAtEveryRound() {
        Season season = Season.started(leagueWithUser());

        while (!season.isOver()) {
            ManagementApproval before = season.managementApproval();
            simulator.simulateRound(season);
            assertThat(season.managementApproval()).isNotSameAs(before);
        }

        assertThat(season.managementApproval()).isNotEqualTo(ManagementApproval.opening());
    }

    @Test
    void aRoundAndTheCupTurnClosedWithItUpdateTheApprovalInTheirOrder() {
        League league = leagueWithUser();
        Season season = Season.started(league);
        Cup scheduledCup = season.cup();

        simulator.simulateRound(season);

        CupTurnResult turn = season.cup().closedTurns().get(0);
        List<List<MatchResult>> firstRound = season.closedResults();
        Season afterTheRound = replicaOf(league, firstRound, scheduledCup, ManagementApproval.opening());
        ManagementApproval afterRound = updater.afterRound(afterTheRound);
        Cup cupWithTheTurn = scheduledCup.withClosedTurn(turn);
        Season afterTheTurn = replicaOf(league, firstRound, cupWithTheTurn, afterRound);
        ManagementApproval expected = updater.afterCupTurn(afterTheTurn);
        assertThat(season.managementApproval()).isEqualTo(expected);
    }

    @Test
    void playingTheRoundOfTheUserUpdatesTheApprovalOnce() {
        League league = leagueWithUser();
        Season season = Season.started(league);
        ManagementApproval before = season.managementApproval();
        ExternalMatchResult userResult = userDrawOfTheNextRound(season);

        simulator.playRound(season, userResult);

        Season replica = replicaOf(league, season.closedResults(), season.cup(), before);
        ManagementApproval expected = updater.afterRound(replica);
        assertThat(season.managementApproval()).isEqualTo(expected);
        assertThat(season.managementApproval()).isNotSameAs(before);
    }

    @Test
    void playingTheCupTurnOfTheUserUpdatesTheApprovalOnceWhenTheTurnIsClosedWithTheOtherTies() {
        League league = leagueWithUser();
        CupTie userTie = userTieOfTheFirstTurn(league);
        Season season = Season.started(league);
        ExternalMatchResult userResult = userDrawOfTheNextRound(season);
        simulator.playRound(season, userResult);
        ManagementApproval before = season.managementApproval();

        simulator.playCupTurn(season, userTie);

        Season replica = replicaOf(league, season.closedResults(), season.cup(), before);
        ManagementApproval expected = updater.afterCupTurn(replica);
        assertThat(season.cup().closedTurns()).hasSize(1);
        assertThat(season.managementApproval()).isEqualTo(expected);
        assertThat(season.managementApproval()).isNotSameAs(before);
    }

    @Test
    void aWaitingTurnRecoveredByTheRoundSimulationUpdatesTheApprovalOnceBeforeTheRound() {
        League league = leagueWithUser();
        Cup scheduledCup = Season.started(league).cup();
        List<List<MatchResult>> firstRound = List.of(drawsOfRound(league, 1));
        Season season = new Season(league, firstRound, Absences.none(), scheduledCup);

        simulator.simulateRound(season);

        CupTurnResult turn = season.cup().closedTurns().get(0);
        Cup cupWithTheTurn = scheduledCup.withClosedTurn(turn);
        Season afterTheTurn = replicaOf(league, firstRound, cupWithTheTurn, ManagementApproval.opening());
        ManagementApproval afterCupTurn = updater.afterCupTurn(afterTheTurn);
        Season afterTheRound = replicaOf(league, season.closedResults(), cupWithTheTurn, afterCupTurn);
        ManagementApproval expected = updater.afterRound(afterTheRound);
        assertThat(season.cup().closedTurns()).hasSize(1);
        assertThat(season.managementApproval()).isEqualTo(expected);
    }

    @Test
    void aSeasonWithoutTheUserKeepsTheOpeningApprovalWhateverIsSimulated() {
        Season season = Season.started(leagueWithoutUser());

        simulator.simulateSeason(season);

        assertThat(season.isOver()).isTrue();
        assertThat(season.cup().isComplete()).isTrue();
        assertThat(season.managementApproval()).isEqualTo(ManagementApproval.opening());
    }

    @Test
    void theSameSeedAndTheSameChoicesGiveTheSameApprovalHistoryOverThreeSeasons() {
        List<ManagementApproval> first = approvalsAtTheEndOfConsecutiveSeasons();
        List<ManagementApproval> second = approvalsAtTheEndOfConsecutiveSeasons();

        assertThat(first).hasSize(SEASONS);
        assertThat(second).isEqualTo(first);
    }

    @Test
    void everyNextSeasonOpensWithTheApprovalOfTheEndOfThePreviousOneAndNoRunningStreak() {
        Season season = Season.started(leagueWithUser());

        for (int number = 1; number <= SEASONS; number++) {
            simulator.simulateSeason(season);
            ManagementApproval atTheEnd = season.managementApproval();
            Season next = starter.startNextSeason(season);
            assertThat(next.managementApproval()).isEqualTo(atTheEnd.carriedToNextSeason(profile));
            season = next;
        }
    }

    private List<ManagementApproval> approvalsAtTheEndOfConsecutiveSeasons() {
        Season season = Season.started(leagueWithUser());
        List<ManagementApproval> approvals = new ArrayList<>();
        for (int number = 1; number <= SEASONS; number++) {
            simulator.simulateSeason(season);
            approvals.add(season.managementApproval());
            season = starter.startNextSeason(season);
        }
        return approvals;
    }

    private Season replicaOf(League league, List<List<MatchResult>> rounds, Cup cup, ManagementApproval approval) {
        Season replica = new Season(league, rounds, Absences.none(), cup);
        replica.recordManagementApproval(approval);
        return replica;
    }

    private CupTie userTieOfTheFirstTurn(League league) {
        Season reference = Season.started(league);
        simulator.simulateRound(reference);
        CupTurnResult firstTurn = reference.cup().closedTurns().get(0);
        String userTeam = league.userTeamName();
        return firstTurn.ties().stream()
                .filter(tie -> tie.home().equals(userTeam) || tie.away().equals(userTeam))
                .findFirst()
                .orElseThrow();
    }

    private ExternalMatchResult userDrawOfTheNextRound(Season season) {
        Fixture userFixture = season.userFixtureOfNextRound().orElseThrow();
        return new ExternalMatchResult(userFixture.home(), userFixture.away(), 1, 1);
    }

    private static List<MatchResult> drawsOfRound(League league, int round) {
        return league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .map(fixture -> new MatchResult(round, fixture.home(), fixture.away(), 0, 0))
                .toList();
    }

    private static League leagueWithUser() {
        League league = leagueWithoutUser();
        String firstTeam = league.groups().get(0).teams().get(0).name();
        return league.withUserTeam(firstTeam);
    }

    private static League leagueWithoutUser() {
        TierBand medium = new TierBand(TeamTier.MEDIUM, 2, 62, 70);
        TierBand weak = new TierBand(TeamTier.WEAK, 2, 55, 61);
        DivisionProfile upper = new DivisionProfile("A", 1, List.of(medium, weak), 0);
        DivisionProfile lower = DivisionProfile.lowerThan(upper, "B", -10);
        AgeProfile ageProfile = AgeProfile.defaults();
        LeagueProfile profile = new LeagueProfile(List.of(upper, lower), 3, 40, 70, ageProfile);
        return LeagueFactory.standard().create(profile, LEAGUE_SEED);
    }
}

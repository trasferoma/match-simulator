package org.tasktelemetry.matchsimulator.league.transition;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absence;
import org.tasktelemetry.matchsimulator.league.availability.AbsenceCause;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.cup.CupDraw;
import org.tasktelemetry.matchsimulator.league.cup.CupDrawer;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.TierBand;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.CupDecision;
import org.tasktelemetry.matchsimulator.league.model.CupSchedule;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

final class FinishedSeasons {

    static final int NEVER = Integer.MAX_VALUE;

    private static final long SEED = 7L;
    private static final long GENERATED_SEED = 31L;
    private static final int ROUNDS = 6;

    private FinishedSeasons() {
    }

    static League twoSeriesLeague(String userTeam) {
        LeagueGroup upper = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        LeagueGroup lower = TestSquads.groupOfFour("B", 1, "b1", "b2", "b3", "b4");
        return new League(SEED, List.of(upper, lower), userTeam);
    }

    static League twoSeriesLeagueWithVeterans(String userTeam, String veteranTeam) {
        League league = twoSeriesLeague(userTeam);
        List<LeagueGroup> groups = league.groups().stream()
                .map(group -> withVeteransNamed(group, veteranTeam))
                .toList();
        return new League(SEED, groups, userTeam);
    }

    static League generatedTwoSeriesLeague() {
        TierBand medium = new TierBand(TeamTier.MEDIUM, 2, 62, 70);
        TierBand weak = new TierBand(TeamTier.WEAK, 2, 55, 61);
        List<TierBand> bands = List.of(medium, weak);
        DivisionProfile upper = new DivisionProfile("A", 1, bands, 0);
        DivisionProfile lower = DivisionProfile.lowerThan(upper, "B", -10);
        AgeProfile ageProfile = AgeProfile.defaults();
        LeagueProfile profile = new LeagueProfile(List.of(upper, lower), 3, 40, 70, ageProfile);
        return LeagueFactory.standard().create(profile, GENERATED_SEED);
    }

    static League generatedTwoSeriesLeagueWithUser() {
        League league = generatedTwoSeriesLeague();
        String firstTeam = league.groups().get(0).teamNames().get(0);
        return league.withUserTeam(firstTeam);
    }

    static Season withoutCup(League league) {
        return new Season(league, closedRoundsWhereTheSmallerNameWins(league));
    }

    static Season withCup(League league, String user, int turnOfDefeat) {
        List<List<MatchResult>> rounds = closedRoundsWhereTheSmallerNameWins(league);
        Cup cup = cupWhereTheUserLosesInTurn(league, user, turnOfDefeat);
        return new Season(league, rounds, Absences.none(), cup);
    }

    static Season withAnInjuredPlayerStillAbsent(League league, String team) {
        List<List<MatchResult>> rounds = closedRoundsWhereTheSmallerNameWins(league);
        String player = league.teamNamed(team).squad().players().get(0).name();
        Absence absence = new Absence(AbsenceCause.INJURED, ROUNDS + 2);
        PlayerId id = league.idOf(team, player);
        Absences absences = Absences.none().with(id, absence);
        Cup cup = Cup.none();
        return new Season(league, rounds, absences, cup);
    }

    private static LeagueGroup withVeteransNamed(LeagueGroup group, String veteranTeam) {
        List<LeagueTeam> teams = group.teams().stream()
                .map(team -> team.name().equals(veteranTeam) ? TestSquads.veteranTeam(team.name(), team.tier())
                        : new LeagueTeam(team.squad(), team.tier()))
                .toList();
        return new LeagueGroup(group.division(), group.index(), teams, group.calendar());
    }

    private static List<List<MatchResult>> closedRoundsWhereTheSmallerNameWins(League league) {
        return IntStream.rangeClosed(1, ROUNDS)
                .mapToObj(round -> resultsOfRound(league, round))
                .toList();
    }

    private static List<MatchResult> resultsOfRound(League league, int round) {
        return league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .map(fixture -> resultOf(round, fixture))
                .toList();
    }

    private static MatchResult resultOf(int round, Fixture fixture) {
        boolean homeWins = fixture.home().compareTo(fixture.away()) < 0;
        int homeGoals = homeWins ? 1 : 0;
        int awayGoals = homeWins ? 0 : 1;
        return new MatchResult(round, fixture.home(), fixture.away(), homeGoals, awayGoals);
    }

    private static Cup cupWhereTheUserLosesInTurn(League league, String user, int turnOfDefeat) {
        List<String> teamsInLeagueOrder = league.groups().stream()
                .flatMap(group -> group.teamNames().stream())
                .toList();
        CupSchedule schedule = CupSchedule.spreadOver(teamsInLeagueOrder.size(), ROUNDS);
        Cup cup = Cup.scheduled(schedule);
        for (int turn = 1; turn <= schedule.turnCount(); turn++) {
            List<String> survivors = cup.survivors(teamsInLeagueOrder);
            CupDraw draw = CupDrawer.standard().draw(league.seed(), turn, survivors);
            CupTurnResult result = resultOfTurn(draw, user, turnOfDefeat);
            cup = cup.withClosedTurn(result);
        }
        return cup;
    }

    private static CupTurnResult resultOfTurn(CupDraw draw, String user, int turnOfDefeat) {
        List<CupTie> ties = new ArrayList<>();
        for (Fixture fixture : draw.ties()) {
            CupTie tie = tieOf(fixture, user, draw.turn() >= turnOfDefeat);
            ties.add(tie);
        }
        return new CupTurnResult(draw.turn(), ties, draw.byes());
    }

    private static CupTie tieOf(Fixture fixture, String user, boolean userLoses) {
        boolean userPlays = fixture.home().equals(user) || fixture.away().equals(user);
        boolean homeWins = !userPlays || userLoses != fixture.home().equals(user);
        String winner = homeWins ? fixture.home() : fixture.away();
        int homeGoals = homeWins ? 1 : 0;
        int awayGoals = homeWins ? 0 : 1;
        return new CupTie(fixture.home(), fixture.away(), homeGoals, awayGoals, 0, 0, winner,
                CupDecision.FULL_TIME);
    }
}

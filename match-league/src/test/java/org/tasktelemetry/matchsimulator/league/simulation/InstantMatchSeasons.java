package org.tasktelemetry.matchsimulator.league.simulation;

import java.util.ArrayList;
import java.util.List;

import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absence;
import org.tasktelemetry.matchsimulator.league.availability.AbsenceCause;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.cup.CupDraw;
import org.tasktelemetry.matchsimulator.league.cup.CupDrawer;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.CupDecision;
import org.tasktelemetry.matchsimulator.league.model.CupSchedule;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.seed.MatchSeedDeriver;

final class InstantMatchSeasons {

    static final long LEAGUE_SEED = 77L;
    static final String USER_TEAM = "Rossi";

    private static final int ROUNDS_OF_A_GROUP_OF_FOUR = 6;
    private static final int TEAMS_OF_THE_CUP = 4;
    private static final int ROUNDS_BEFORE_THE_FIRST_CUP_TURN = 2;
    private static final int ROUNDS_BEFORE_THE_FINAL = 5;
    private static final int INJURY_DURATION_BEYOND_THE_SEASON = 99;
    private static final MatchSeedDeriver SEED_DERIVER = new MatchSeedDeriver();

    private InstantMatchSeasons() {
    }

    static League leagueWithUser() {
        return league(USER_TEAM);
    }

    static League leagueWithoutUser() {
        return league(null);
    }

    static Season seasonWithAReadyLineup(League league) {
        Season season = new Season(league);
        rememberAPlayableLineup(season);
        return season;
    }

    static Season startedSeasonWithAReadyLineup(League league) {
        Season season = Season.started(league);
        rememberAPlayableLineup(season);
        return season;
    }

    static Season seasonWithTheFirstCupTurnWaiting(League league, Absences absences) {
        Cup cup = Cup.scheduled(CupSchedule.spreadOver(TEAMS_OF_THE_CUP, ROUNDS_OF_A_GROUP_OF_FOUR));
        List<List<MatchResult>> rounds = drawnRounds(league, ROUNDS_BEFORE_THE_FIRST_CUP_TURN);
        return new Season(league, rounds, absences, cup);
    }

    static Season seasonWithTheUserEliminatedAndTheFinalWaiting(League league) {
        Season notStarted = Season.started(league);
        CupDraw draw = CupDrawer.standard().draw(LEAGUE_SEED, 1, notStarted.cupSurvivors());
        List<CupTie> ties = draw.ties().stream()
                .map(InstantMatchSeasons::tieWonAgainstTheUser)
                .toList();
        CupTurnResult firstTurn = new CupTurnResult(1, ties, draw.byes());
        CupSchedule schedule = CupSchedule.spreadOver(TEAMS_OF_THE_CUP, ROUNDS_OF_A_GROUP_OF_FOUR);
        Cup cup = Cup.scheduled(schedule).withClosedTurn(firstTurn);
        List<List<MatchResult>> rounds = drawnRounds(league, ROUNDS_BEFORE_THE_FINAL);
        return new Season(league, rounds, Absences.none(), cup);
    }

    static Season seasonWithAnUnavailableStarter(League league) {
        Absences absences = absencesWithAnInjuredStarter(league);
        Season season = new Season(league, List.of(), absences);
        confirmTheCompleteLineup(season);
        return season;
    }

    static Absences absencesWithAnInjuredStarter(League league) {
        Squad roster = league.teamNamed(USER_TEAM).squad();
        Player starter = RosterSquads.player(roster, Role.DEFENDER, 1);
        Absence injury = new Absence(AbsenceCause.INJURED, INJURY_DURATION_BEYOND_THE_SEASON);
        return Absences.none().with(USER_TEAM, starter.name(), injury);
    }

    static void confirmTheCompleteLineup(Season season) {
        Squad roster = season.league().teamNamed(USER_TEAM).squad();
        LineupDraft draft = RememberedLineups.completeFourFourTwo(roster);
        season.confirmUserLineup(draft, List.of());
    }

    static void rememberAPlayableLineup(Season season) {
        Fixture fixture = season.userFixtureOfNextRound().orElseThrow();
        int round = season.nextRound();
        long seed = SEED_DERIVER.seedOf(season.league().seed(), round, fixture);
        FixtureSides sides = FixtureSidesAssembler.standard().assemble(season, round, seed, fixture);
        boolean userAtHome = fixture.home().equals(season.league().userTeamName());
        FixtureSide userSide = userAtHome ? sides.home() : sides.away();
        List<Player> unavailable = userSide.matchSquad().unavailable();
        LineupDraft draft = RememberedLineups.ofThePlayersAvailableIn(userSide.squad(), unavailable);
        season.confirmUserLineup(draft, userSide.youth());
    }

    static MatchResult userResultOf(List<MatchResult> round) {
        return round.stream()
                .filter(result -> result.home().equals(USER_TEAM) || result.away().equals(USER_TEAM))
                .findFirst()
                .orElseThrow();
    }

    private static CupTie tieWonAgainstTheUser(Fixture fixture) {
        if (fixture.home().equals(USER_TEAM)) {
            return new CupTie(fixture.home(), fixture.away(), 0, 1, 0, 0, fixture.away(), CupDecision.FULL_TIME);
        }
        return new CupTie(fixture.home(), fixture.away(), 1, 0, 0, 0, fixture.home(), CupDecision.FULL_TIME);
    }

    private static List<List<MatchResult>> drawnRounds(League league, int roundCount) {
        List<List<MatchResult>> rounds = new ArrayList<>();
        for (int round = 1; round <= roundCount; round++) {
            rounds.add(drawsOfRound(league, round));
        }
        return rounds;
    }

    private static List<MatchResult> drawsOfRound(League league, int round) {
        return league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .map(fixture -> new MatchResult(round, fixture.home(), fixture.away(), 0, 0))
                .toList();
    }

    private static League league(String userTeamName) {
        LeagueGroup group = RosterSquads.groupOfFour("A", 1, USER_TEAM, "Verdi", "Blu", "Gialli");
        return new League(LEAGUE_SEED, List.of(group), userTeamName);
    }
}

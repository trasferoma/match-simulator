package org.tasktelemetry.matchsimulator.league;

import java.util.List;

import org.tasktelemetry.matchsimulator.coach.squad.CoachAttributes;
import org.tasktelemetry.matchsimulator.coach.squad.CoachProfile;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

public final class TestSquads {

    private static final PlayerAttributes ATTRIBUTES = new PlayerAttributes(50, 50, 50, 50, 50, 50, 50, 50, 50);
    private static final int TACTICAL_READING = 50;
    private static final int VETERAN_AGE = 36;

    private TestSquads() {
    }

    public static Squad squad(String name) {
        CoachProfile coach = new CoachProfile(name + " coach", new CoachAttributes(TACTICAL_READING));
        List<Player> players = List.of(
                new Player(name + " goalkeeper", Role.GOALKEEPER, Player.DEFAULT_AGE, ATTRIBUTES),
                new Player(name + " defender", Role.DEFENDER, Player.DEFAULT_AGE, ATTRIBUTES),
                new Player(name + " midfielder", Role.MIDFIELDER, Player.DEFAULT_AGE, ATTRIBUTES),
                new Player(name + " forward", Role.FORWARD, Player.DEFAULT_AGE, ATTRIBUTES));
        return new Squad(name, coach, players);
    }

    public static Squad veteranSquad(String name) {
        CoachProfile coach = new CoachProfile(name + " coach", new CoachAttributes(TACTICAL_READING));
        List<Player> players = List.of(
                new Player(name + " goalkeeper", Role.GOALKEEPER, VETERAN_AGE, ATTRIBUTES),
                new Player(name + " defender", Role.DEFENDER, VETERAN_AGE, ATTRIBUTES),
                new Player(name + " midfielder", Role.MIDFIELDER, VETERAN_AGE, ATTRIBUTES),
                new Player(name + " forward", Role.FORWARD, VETERAN_AGE, ATTRIBUTES));
        return new Squad(name, coach, players);
    }

    public static LeagueTeam veteranTeam(String name, TeamTier tier) {
        Squad squad = veteranSquad(name);
        return new LeagueTeam(squad, tier);
    }

    public static LeagueTeam team(String name, TeamTier tier) {
        Squad squad = squad(name);
        return new LeagueTeam(squad, tier);
    }

    public static List<LeagueTeam> teams(String... names) {
        return List.of(names).stream()
                .map(name -> team(name, TeamTier.MEDIUM))
                .toList();
    }

    public static SeasonCalendar doubleRoundRobinOfFour(String a, String b, String c, String d) {
        List<List<Fixture>> rounds = List.of(
                List.of(new Fixture(a, b), new Fixture(c, d)),
                List.of(new Fixture(a, c), new Fixture(d, b)),
                List.of(new Fixture(a, d), new Fixture(b, c)),
                List.of(new Fixture(b, a), new Fixture(d, c)),
                List.of(new Fixture(c, a), new Fixture(b, d)),
                List.of(new Fixture(d, a), new Fixture(c, b)));
        return new SeasonCalendar(rounds);
    }

    public static LeagueGroup groupOfFour(String division, int index, String a, String b, String c, String d) {
        List<LeagueTeam> teams = teams(a, b, c, d);
        SeasonCalendar calendar = doubleRoundRobinOfFour(a, b, c, d);
        return new LeagueGroup(division, index, teams, calendar);
    }
}

package org.tasktelemetry.matchsimulator.league;

import java.util.ArrayList;
import java.util.List;

import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.coach.squad.CoachAttributes;
import org.tasktelemetry.matchsimulator.coach.squad.CoachProfile;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

public final class RosterSquads {

    private static final PlayerAttributes ATTRIBUTES = new PlayerAttributes(50, 50, 50, 50, 50, 50, 50, 50, 50);
    private static final int TACTICAL_READING = 50;

    private RosterSquads() {
    }

    public static Squad fullRoster(String name) {
        return squad(name, 2, 6, 6, 4);
    }

    public static Squad squad(String name, int goalkeepers, int defenders, int midfielders, int forwards) {
        List<Player> players = new ArrayList<>();
        players.addAll(playersOf(name, Role.GOALKEEPER, goalkeepers));
        players.addAll(playersOf(name, Role.DEFENDER, defenders));
        players.addAll(playersOf(name, Role.MIDFIELDER, midfielders));
        players.addAll(playersOf(name, Role.FORWARD, forwards));
        CoachProfile coach = new CoachProfile(name + " coach", new CoachAttributes(TACTICAL_READING));
        return new Squad(name, coach, players);
    }

    public static LeagueGroup groupOfFour(String division, int index, String a, String b, String c, String d) {
        List<LeagueTeam> teams = List.of(a, b, c, d).stream()
                .map(name -> new LeagueTeam(fullRoster(name), TeamTier.MEDIUM))
                .toList();
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour(a, b, c, d);
        return new LeagueGroup(division, index, teams, calendar);
    }

    public static Squad withPlayers(Squad squad, Player... additional) {
        List<Player> players = new ArrayList<>(squad.players());
        players.addAll(List.of(additional));
        return new Squad(squad.name(), squad.coach(), players);
    }

    public static Player player(Squad squad, Role role, int number) {
        return squad.players().stream()
                .filter(player -> player.role() == role)
                .skip(number - 1L)
                .findFirst()
                .orElseThrow();
    }

    public static LineupDraft withReserves(LineupDraft draft, Squad squad, int count) {
        List<Player> reserves = squad.players().stream()
                .filter(player -> draft.letterOf(player).isEmpty())
                .limit(count)
                .toList();
        LineupDraft updated = draft;
        for (Player reserve : reserves) {
            updated = updated.withLetter(reserve, LineupLetter.RESERVE);
        }
        return updated;
    }

    public static Player outsider(String name, Role role) {
        return new Player(name, role, Player.DEFAULT_AGE, ATTRIBUTES);
    }

    private static List<Player> playersOf(String squadName, Role role, int count) {
        List<Player> players = new ArrayList<>();
        for (int number = 1; number <= count; number++) {
            String playerName = squadName + " " + role + " " + number;
            players.add(outsider(playerName, role));
        }
        return players;
    }
}

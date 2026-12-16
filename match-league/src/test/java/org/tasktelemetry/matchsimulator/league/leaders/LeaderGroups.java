package org.tasktelemetry.matchsimulator.league.leaders;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.coach.squad.CoachAttributes;
import org.tasktelemetry.matchsimulator.coach.squad.CoachProfile;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

final class LeaderGroups {

    private static final PlayerAttributes ATTRIBUTES = new PlayerAttributes(50, 50, 50, 50, 50, 50, 50, 50, 50);
    private static final int TEAM_ID_SPACE = 1000;
    private static final List<String> TEAMS = List.of("Reds", "Blues", "Greens", "Yellows", "Cyans", "Magentas",
            "Oranges", "Purples", "Golds", "Silvers", "Bronzes", "Irons");
    private static final List<String> EXTRA_PLAYERS = extraPlayers();

    private LeaderGroups() {
    }

    static LeagueGroup groupOfFour(String division, int index, String a, String b, String c, String d) {
        List<LeagueTeam> teams = List.of(a, b, c, d).stream()
                .map(LeaderGroups::teamNamed)
                .toList();
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour(a, b, c, d);
        return new LeagueGroup(division, index, teams, calendar);
    }

    static PlayerId idOf(String teamName, String playerName) {
        int position = rosterNamesOf(teamName).indexOf(playerName);
        if (position < 0) {
            throw new IllegalArgumentException("no test player " + playerName + " in " + teamName);
        }
        return PlayerId.of(firstIdOf(teamName) + position);
    }

    private static LeagueTeam teamNamed(String teamName) {
        List<String> names = rosterNamesOf(teamName);
        List<Player> players = new ArrayList<>();
        for (String name : names) {
            players.add(new Player(name, roleOf(name, teamName), Player.DEFAULT_AGE, ATTRIBUTES));
        }
        CoachProfile coach = new CoachProfile(teamName + " coach", new CoachAttributes(50));
        Squad squad = new Squad(teamName, coach, players);
        List<PlayerId> ids = IntStream.range(0, names.size())
                .mapToObj(position -> PlayerId.of(firstIdOf(teamName) + position))
                .toList();
        return new LeagueTeam(squad, TeamTier.MEDIUM, ids);
    }

    private static Role roleOf(String playerName, String teamName) {
        return playerName.equals(teamName + " goalkeeper") ? Role.GOALKEEPER : Role.MIDFIELDER;
    }

    private static int firstIdOf(String teamName) {
        int teamPosition = TEAMS.indexOf(teamName);
        return (teamPosition + 1) * TEAM_ID_SPACE;
    }

    private static List<String> rosterNamesOf(String teamName) {
        List<String> names = new ArrayList<>();
        names.add(teamName + " goalkeeper");
        names.add(teamName + " defender");
        names.add(teamName + " midfielder");
        names.add(teamName + " forward");
        names.addAll(EXTRA_PLAYERS);
        return names;
    }

    private static List<String> extraPlayers() {
        List<String> names = new ArrayList<>(List.of("Rossi", "Bianchi", "Verdi", "Neri", "Zeta", "Alfa", "Omega",
                "Portiere", "Portiere1", "Portiere2", "Portiere3", "Portiere4"));
        IntStream.rangeClosed(1, 12).forEach(number -> names.add("Player" + number));
        return names;
    }
}

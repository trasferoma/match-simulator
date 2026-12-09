package org.tasktelemetry.matchsimulator.summary;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

final class RatedTeams {

    static final int GOALKEEPER = 0;
    static final int FIRST_DEFENDER = 1;
    static final int FIRST_MIDFIELDER = 5;
    static final int LAST_MIDFIELDER = 8;
    static final int FIRST_FORWARD = 9;
    static final int SECOND_FORWARD = 10;
    static final int BENCH_GOALKEEPER = 0;
    static final int BENCH_DEFENDER = 1;
    static final int BENCH_MIDFIELDER = 2;
    static final int BENCH_FORWARD = 3;

    private RatedTeams() {
    }

    static Team team(String name, String prefix) {
        return team(name, prefix, Map.of());
    }

    static Team teamWithLastMidfielderInDefence(String name, String prefix) {
        List<Player> starters = starters(prefix);
        Player midfielder = starters.get(LAST_MIDFIELDER);
        Map<Player, Role> sectors = Map.of(midfielder, Role.DEFENDER);
        return team(name, prefix, sectors);
    }

    private static Team team(String name, String prefix, Map<Player, Role> sectors) {
        List<Player> starters = starters(prefix);
        List<Player> bench = bench(prefix);
        return new Team(name, PlayStyle.BALANCED, starters, bench, sectors);
    }

    private static List<Player> starters(String prefix) {
        List<Player> starters = new ArrayList<>();
        starters.add(player(prefix + "-GK", Role.GOALKEEPER));
        for (int index = 1; index <= 4; index++) {
            starters.add(player(prefix + "-D" + index, Role.DEFENDER));
        }
        for (int index = 1; index <= 4; index++) {
            starters.add(player(prefix + "-M" + index, Role.MIDFIELDER));
        }
        starters.add(player(prefix + "-F1", Role.FORWARD));
        starters.add(player(prefix + "-F2", Role.FORWARD));
        return starters;
    }

    private static List<Player> bench(String prefix) {
        Player goalkeeper = player(prefix + "-SubGK", Role.GOALKEEPER);
        Player defender = player(prefix + "-SubD", Role.DEFENDER);
        Player midfielder = player(prefix + "-SubM", Role.MIDFIELDER);
        Player forward = player(prefix + "-SubF", Role.FORWARD);
        return List.of(goalkeeper, defender, midfielder, forward);
    }

    private static Player player(String name, Role role) {
        PlayerAttributes attributes = new PlayerAttributes(50, 50, 50, 50, 50, 50, 50, 50, 50);
        return new Player(name, role, Player.DEFAULT_AGE, attributes);
    }
}

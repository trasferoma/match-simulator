package org.tasktelemetry.matchsimulator.narration.field;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.narration.NarrationEvents;

class FieldLineupsStartingSectorsTest {

    @Test
    void aStarterOutOfPositionStartsInTheSlotOfHisStartingSector() {
        List<Player> starters = startersOf("H");
        Player defender = starters.get(1);
        Map<Player, Role> sectors = new LinkedHashMap<>();
        sectors.put(defender, Role.MIDFIELDER);
        Team home = new Team("H team", PlayStyle.BALANCED, starters, List.of(), sectors);
        Team away = new Team("A team", PlayStyle.BALANCED, startersOf("A"), List.of());

        FieldLineups lineups = FieldLineups.startingWith(home, away);

        assertThat(lineups.playersIn(MatchSide.HOME, Role.DEFENDER)).doesNotContain(defender).hasSize(3);
        assertThat(lineups.playersIn(MatchSide.HOME, Role.MIDFIELDER)).contains(defender).hasSize(5);
        assertThat(lineups.sectorOf(new FieldPlayer(defender, MatchSide.HOME))).contains(Role.MIDFIELDER);
    }

    private static List<Player> startersOf(String prefix) {
        List<Player> starters = new ArrayList<>();
        starters.add(NarrationEvents.player(prefix + " GK", Role.GOALKEEPER));
        for (int number = 1; number <= 4; number++) {
            starters.add(NarrationEvents.player(prefix + " D" + number, Role.DEFENDER));
        }
        for (int number = 1; number <= 4; number++) {
            starters.add(NarrationEvents.player(prefix + " M" + number, Role.MIDFIELDER));
        }
        for (int number = 1; number <= 2; number++) {
            starters.add(NarrationEvents.player(prefix + " F" + number, Role.FORWARD));
        }
        return starters;
    }
}

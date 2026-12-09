package org.tasktelemetry.matchsimulator.coach.reading;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.ScenarioTeams;
import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class LineupReaderStartingSectorsTest {

    private final LineupReader reader = new LineupReader(CoachConfig.defaults().styleScale());

    @Test
    void theInitialReadingHasTheStartingSectorsOfTheTeam() {
        Team natural = ScenarioTeams.fourFourTwo("Home", PlayStyle.BALANCED);
        Player defender = ScenarioTeams.starter(natural, Role.DEFENDER, 1);
        Player naturalDefender = ScenarioTeams.starter(natural, Role.DEFENDER, 2);
        Map<Player, Role> sectors = new LinkedHashMap<>();
        sectors.put(defender, Role.MIDFIELDER);
        Team team = new Team(natural.name(), natural.style(), natural.starters(), natural.bench(), sectors);

        LineupReading reading = reader.start(team);

        assertThat(reading.sectorOf(defender)).isEqualTo(Role.MIDFIELDER);
        assertThat(reading.sectorOf(naturalDefender)).isEqualTo(Role.DEFENDER);
        assertThat(reading.countIn(Role.DEFENDER)).isEqualTo(3);
        assertThat(reading.countIn(Role.MIDFIELDER)).isEqualTo(5);
    }

    @Test
    void withoutStartingSectorsTheInitialReadingHasTheNaturalRoles() {
        Team team = ScenarioTeams.fourFourTwo("Home", PlayStyle.BALANCED);

        LineupReading reading = reader.start(team);

        assertThat(team.starters())
                .allSatisfy(starter -> assertThat(reading.sectorOf(starter)).isEqualTo(starter.role()));
    }
}

package org.tasktelemetry.matchsimulator.engine.agents.energy;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.TestTeams;
import org.tasktelemetry.matchsimulator.engine.agents.ability.AbilityAssessor;
import org.tasktelemetry.matchsimulator.engine.agents.ability.AbilitySheet;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.GamePlanCatalog;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.SidePlans;
import org.tasktelemetry.matchsimulator.engine.config.FatigueConfig;
import org.tasktelemetry.matchsimulator.engine.config.agents.AgentEngineConfig;
import org.tasktelemetry.matchsimulator.engine.resolution.OutOfPositionPenalty;
import org.tasktelemetry.matchsimulator.engine.resolution.fatigue.FatiguePenalty;
import org.tasktelemetry.matchsimulator.engine.state.TeamOnPitch;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class RunningEnergyTest {

    private static final int STEPS = 30_000;

    private final AgentEngineConfig config = AgentEngineConfig.defaults();
    private final FatigueConfig fatigue = FatigueConfig.defaults();
    private final PitchAgents agents = new PitchAgents();
    private final Player tireless = player("tireless", 90);
    private final Player frail = player("frail", 10);
    private final Player idler = player("idler", 10);
    private final SidePlans teams = teamsOf(tireless, frail, idler);
    private final AbilitySheet sheet = new AbilitySheet();
    private final RunningEnergy energy = energyOf(teams);

    @Test
    void whoRunsMoreWithLessStaminaLosesMoreAndSlowsDown() {
        PitchAgents.Agent strong = field(tireless);
        PitchAgents.Agent weak = field(frail);
        PitchAgents.Agent still = field(idler);

        run(4, strong, weak);
        run(0, still);
        energy.settle(agents, MatchSide.HOME);

        assertThat(energyOf(idler)).isEqualTo(100);
        assertThat(energyOf(frail)).isLessThan(energyOf(tireless));
        assertThat(energyOf(tireless)).isLessThan(100);
        assertThat(weak.pace()).isLessThan(frail.attributes().pace());
    }

    @Test
    void theHalfTimeBreakGivesBackPartOfTheEnergy() {
        PitchAgents.Agent weak = field(frail);
        run(4, weak);
        energy.settle(agents, MatchSide.HOME);
        double tired = energyOf(frail);

        energy.recover(agents, MatchSide.HOME);

        assertThat(energyOf(frail)).isBetween(tired + 1, 99.0);
    }

    private void run(double speed, PitchAgents.Agent... runners) {
        for (PitchAgents.Agent runner : runners) {
            runner.moveTo(0, 0, speed, 0);
            for (int step = 0; step < STEPS; step++) {
                energy.run(runner);
            }
        }
    }

    private PitchAgents.Agent field(Player player) {
        return agents.add(player, MatchSide.HOME, player.role(), 0, 0);
    }

    private double energyOf(Player player) {
        return teams.teamOf(MatchSide.HOME).energy().energyOf(player);
    }

    private RunningEnergy energyOf(SidePlans plans) {
        AbilityAssessor assessor = new AbilityAssessor(sheet, 1, new OutOfPositionPenalty(0.9),
                new FatiguePenalty(fatigue));
        return new RunningEnergy(config.energy(), fatigue, plans, assessor, config.stepSeconds());
    }

    private SidePlans teamsOf(Player... runners) {
        List<Player> starters = new ArrayList<>(List.of(runners));
        PlayerAttributes attributes = TestTeams.uniform(65);
        starters.addAll(TestTeams.squad("home", "S", attributes, 1, 1, 4, 2));
        Team home = TestTeams.teamOf("home", starters);
        TeamOnPitch onPitch = TeamOnPitch.startingWith(home);
        TeamOnPitch away = TeamOnPitch.startingWith(TestTeams.uniformTeam("away", 65));
        GamePlanCatalog catalog = new GamePlanCatalog(config.plans());
        return new SidePlans(catalog, onPitch, away);
    }

    private static Player player(String name, int stamina) {
        PlayerAttributes attributes = new PlayerAttributes(65, 65, 65, 65, 65, 65, 65, 65, stamina);
        return TestTeams.player(name, Role.DEFENDER, attributes);
    }
}

package org.tasktelemetry.matchsimulator.engine.agents.energy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.ability.AbilityAssessor;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.SidePlans;
import org.tasktelemetry.matchsimulator.engine.config.FatigueConfig;
import org.tasktelemetry.matchsimulator.engine.config.agents.EnergyConfig;
import org.tasktelemetry.matchsimulator.engine.resolution.fatigue.FatigueUpdate;
import org.tasktelemetry.matchsimulator.engine.resolution.fatigue.HalfTimeRecovery;
import org.tasktelemetry.matchsimulator.engine.state.TeamEnergy;
import org.tasktelemetry.matchsimulator.engine.state.TeamOnPitch;
import org.tasktelemetry.matchsimulator.engine.team.Player;

public final class RunningEnergy {

    private final EnergyConfig config;
    private final FatigueConfig fatigue;
    private final HalfTimeRecovery halfTime;
    private final SidePlans teams;
    private final AbilityAssessor assessor;
    private final double stepSeconds;

    public RunningEnergy(EnergyConfig config, FatigueConfig fatigue, SidePlans teams, AbilityAssessor assessor,
            double stepSeconds) {
        this.config = Objects.requireNonNull(config, "energy configuration must not be null");
        this.fatigue = Objects.requireNonNull(fatigue, "fatigue configuration must not be null");
        this.halfTime = new HalfTimeRecovery(fatigue);
        this.teams = Objects.requireNonNull(teams, "teams on the pitch must not be null");
        this.assessor = Objects.requireNonNull(assessor, "ability assessor must not be null");
        this.stepSeconds = stepSeconds;
    }

    public void run(PitchAgents.Agent agent) {
        double velocityX = agent.velocityX();
        double velocityY = agent.velocityY();
        double speed = Math.sqrt(velocityX * velocityX + velocityY * velocityY);
        double costPerMetre = config.costPerMetre() + config.costPerMetrePerSpeed() * speed;
        agent.spend(speed * stepSeconds * costPerMetre);
    }

    public boolean isSettlementDue(int step) {
        return step % config.settleSteps() == 0;
    }

    public List<FatigueUpdate.BandShift> settle(PitchAgents agents, MatchSide side) {
        TeamOnPitch before = teams.teamOf(side);
        Map<Player, Double> energy = new LinkedHashMap<>(before.energy().energyByPlayer());
        for (PitchAgents.Agent agent : agents.all()) {
            if (agent.side() == side) {
                drain(energy, agent);
            }
        }
        TeamEnergy drained = new TeamEnergy(energy);
        TeamOnPitch tired = before.withEnergy(drained);
        FatigueUpdate update = FatigueUpdate.between(before, tired, fatigue);
        return field(agents, side, update);
    }

    public List<FatigueUpdate.BandShift> recover(PitchAgents agents, MatchSide side) {
        TeamOnPitch team = teams.teamOf(side);
        FatigueUpdate update = halfTime.recover(team);
        return field(agents, side, update);
    }

    private void drain(Map<Player, Double> energy, PitchAgents.Agent agent) {
        Player player = agent.player();
        double staminaFactor = fatigue.drainFactorOf(player.attributes().stamina());
        double spent = agent.takeSpentEnergy() * staminaFactor;
        double remaining = energy.get(player) - spent;
        double notBelowEmpty = Math.max(TeamEnergy.EMPTY, remaining);
        energy.put(player, notBelowEmpty);
    }

    private List<FatigueUpdate.BandShift> field(PitchAgents agents, MatchSide side, FatigueUpdate update) {
        TeamOnPitch team = update.team();
        teams.field(side, team);
        for (PitchAgents.Agent agent : agents.all()) {
            if (agent.side() == side) {
                assessor.assess(agent, team);
            }
        }
        return update.shifts();
    }
}

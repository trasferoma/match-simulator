package org.tasktelemetry.matchsimulator.engine.agents.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.TestTeams;
import org.tasktelemetry.matchsimulator.engine.agents.ability.AbilitySheet;
import org.tasktelemetry.matchsimulator.engine.agents.decision.DecisionContext;
import org.tasktelemetry.matchsimulator.engine.agents.decision.PitchReader;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.GamePlanCatalog;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.SidePlans;
import org.tasktelemetry.matchsimulator.engine.config.InjuryConfig;
import org.tasktelemetry.matchsimulator.engine.config.agents.AgentEngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.FoulSeverity;
import org.tasktelemetry.matchsimulator.engine.state.TeamEnergy;
import org.tasktelemetry.matchsimulator.engine.state.TeamOnPitch;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;

class InjuryJudgeTest {

    enum Source {
        RUNNING,
        CHALLENGE,
        FOUL
    }

    private static final double RUN_SECONDS = 60;
    private static final double RUNNING_SPEED = 6;
    private static final double TIRED_ENERGY = 40;

    private final AgentEngineConfig config = AgentEngineConfig.defaults();

    @Test
    void theSameTimeSpentRunningCarriesTheSameRiskWhateverTheStep() {
        TeamOnPitch team = onThePitch(PlayStyle.BALANCED);

        double fineSteps = riskAfterRunning(team, 0.1, 600);
        double coarseSteps = riskAfterRunning(team, 0.2, 300);

        assertThat(fineSteps).isPositive().isCloseTo(coarseSteps, within(1e-12));
    }

    @ParameterizedTest
    @EnumSource(Source.class)
    void aTiredPlayerRisksMore(Source source) {
        TeamOnPitch fresh = onThePitch(PlayStyle.BALANCED);
        Player player = fresh.players().getLast();
        TeamEnergy drained = fresh.energy().withEnergy(player, TIRED_ENERGY);
        TeamOnPitch tired = fresh.withEnergy(drained);

        assertThat(riskOf(source, tired)).isGreaterThan(riskOf(source, fresh));
    }

    @ParameterizedTest
    @EnumSource(Source.class)
    void aCautiousTeamRisksAtLeastAThirdFewerInjuries(Source source) {
        double balanced = riskOf(source, onThePitch(PlayStyle.BALANCED));
        double cautious = riskOf(source, onThePitch(PlayStyle.PRECAUTION));

        assertThat(cautious).isPositive().isLessThanOrEqualTo(balanced * 2 / 3);
    }

    private static TeamOnPitch onThePitch(PlayStyle style) {
        return TeamOnPitch.startingWith(TestTeams.team("home", style, 65));
    }

    private double riskOf(Source source, TeamOnPitch team) {
        InjuryJudge judge = judge(team, config.stepSeconds());
        PitchAgents.Agent agent = lastPlayerOf(team);
        return switch (source) {
            case RUNNING -> judge.runningRisk(agent, RUN_SECONDS);
            case CHALLENGE -> judge.challengeRisk(agent);
            case FOUL -> judge.foulRisk(agent, FoulSeverity.HARD);
        };
    }

    private double riskAfterRunning(TeamOnPitch team, double stepSeconds, int steps) {
        InjuryJudge judge = judge(team, stepSeconds);
        PitchAgents.Agent agent = lastPlayerOf(team);
        agent.moveTo(0, 0, RUNNING_SPEED, 0);
        for (int step = 0; step < steps; step++) {
            judge.run(agent);
        }
        double ran = agent.takeRunningSeconds();
        return judge.runningRisk(agent, ran);
    }

    private static PitchAgents.Agent lastPlayerOf(TeamOnPitch team) {
        Player player = team.players().getLast();
        PitchAgents agents = new PitchAgents();
        return agents.add(player, MatchSide.HOME, player.role(), 0, 0);
    }

    private InjuryJudge judge(TeamOnPitch home, double stepSeconds) {
        TeamOnPitch away = TeamOnPitch.startingWith(TestTeams.uniformTeam("away", 65));
        SidePlans plans = new SidePlans(new GamePlanCatalog(config.plans()), home, away);
        PitchGeometry geometry = new PitchGeometry(config.pitchLength(), config.pitchWidth());
        PitchReader reader = new PitchReader(geometry, config.decision());
        MatchRandom random = new MatchRandom(1);
        DecisionContext context = new DecisionContext(geometry, reader, new AbilitySheet(), random, plans);
        InjuryConfig fouls = InjuryConfig.defaults();
        return new InjuryJudge(config.injuries(), fouls, context, stepSeconds);
    }
}

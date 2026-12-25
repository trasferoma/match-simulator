package org.tasktelemetry.matchsimulator.engine.agents.rules;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.TestTeams;
import org.tasktelemetry.matchsimulator.engine.agents.ability.AbilitySheet;
import org.tasktelemetry.matchsimulator.engine.agents.ability.EffectiveAbilities;
import org.tasktelemetry.matchsimulator.engine.agents.ball.OutOfPlayRule;
import org.tasktelemetry.matchsimulator.engine.agents.decision.DecisionContext;
import org.tasktelemetry.matchsimulator.engine.agents.decision.PitchReader;
import org.tasktelemetry.matchsimulator.engine.agents.duel.TakeOnResolver;
import org.tasktelemetry.matchsimulator.engine.agents.event.ZoneLocator;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.GamePlanCatalog;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.SidePlans;
import org.tasktelemetry.matchsimulator.engine.config.agents.AgentEngineConfig;
import org.tasktelemetry.matchsimulator.engine.config.agents.FoulConfig;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.FoulSeverity;
import org.tasktelemetry.matchsimulator.engine.state.TeamOnPitch;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class FoulJudgeTest {

    private final AgentEngineConfig config = AgentEngineConfig.defaults();
    private final PitchGeometry geometry = new PitchGeometry(105, 68);
    private final PitchAgents agents = new PitchAgents();
    private final AbilitySheet abilities = new AbilitySheet();

    @ParameterizedTest(name = "fouled at {0},{1}")
    @CsvSource({
            "95, 34, PENALTY, 94, 34",
            "95, 60, FREE_KICK, 95, 60",
            "80, 34, FREE_KICK, 80, 34"
    })
    void aFoulInTheOffendersAreaIsAPenaltyAndOutsideItAFreeKick(double x, double y, OutOfPlayRule.RestartKind kind,
            double spotX, double spotY) {
        PitchAgents.Agent offender = add(MatchSide.AWAY, x + 1, y);
        PitchAgents.Agent victim = add(MatchSide.HOME, x, y);

        OutOfPlayRule.Restart restart = judge(config.fouls(), PlayStyle.BALANCED).restartFor(offender, victim);

        assertThat(restart).isEqualTo(new OutOfPlayRule.Restart(kind, MatchSide.HOME, spotX, spotY));
    }

    @Test
    void theSecondCautionOfAPlayerIsASecondYellow() {
        FoulConfig.Card alwaysYellow = new FoulConfig.Card(1, 0);
        FoulConfig defaults = config.fouls();
        FoulConfig strict = new FoulConfig(defaults.challenge(), defaults.tackling(), defaults.penaltyAreaFactor(),
                defaults.severity(), new FoulConfig.Cards(alwaysYellow, alwaysYellow, alwaysYellow));
        FoulJudge judge = judge(strict, PlayStyle.BALANCED);

        assertThat(judge.drawCard(FoulSeverity.LIGHT, false)).contains(EventType.YELLOW_CARD);
        assertThat(judge.drawCard(FoulSeverity.LIGHT, true)).contains(EventType.SECOND_YELLOW_CARD);
    }

    @Test
    void aCautiousTeamRisksAtLeastAThirdFewerFouls() {
        PitchAgents.Agent offender = add(MatchSide.HOME, 50, 34);
        PitchAgents.Agent victim = add(MatchSide.AWAY, 51, 34);

        double balanced = judge(config.fouls(), PlayStyle.BALANCED)
                .foulProbability(offender, victim, TakeOnResolver.Result.BALL_WON);
        double cautious = judge(config.fouls(), PlayStyle.PRECAUTION)
                .foulProbability(offender, victim, TakeOnResolver.Result.BALL_WON);

        assertThat(cautious).isLessThanOrEqualTo(balanced * 2 / 3);
    }

    private FoulJudge judge(FoulConfig fouls, PlayStyle homeStyle) {
        TeamOnPitch home = TeamOnPitch.startingWith(TestTeams.team("home", homeStyle, 65));
        TeamOnPitch away = TeamOnPitch.startingWith(TestTeams.uniformTeam("away", 65));
        SidePlans plans = new SidePlans(new GamePlanCatalog(config.plans()), home, away);
        PitchReader reader = new PitchReader(geometry, config.decision());
        MatchRandom random = new MatchRandom(1);
        DecisionContext context = new DecisionContext(geometry, reader, abilities, random, plans);
        ZoneLocator locator = new ZoneLocator(geometry, config.ball().recording());
        return new FoulJudge(fouls, config.restart().spots(), context, locator);
    }

    private PitchAgents.Agent add(MatchSide side, double x, double y) {
        PlayerAttributes attributes = TestTeams.uniform(65);
        Player player = TestTeams.player("p" + agents.all().size(), Role.MIDFIELDER, attributes);
        PitchAgents.Agent agent = agents.add(player, side, Role.MIDFIELDER, x, y);
        abilities.enter(agent, new EffectiveAbilities(attributes, 1));
        return agent;
    }
}

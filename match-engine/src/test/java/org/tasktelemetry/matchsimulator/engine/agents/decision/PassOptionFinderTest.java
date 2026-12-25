package org.tasktelemetry.matchsimulator.engine.agents.decision;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.TestTeams;
import org.tasktelemetry.matchsimulator.engine.agents.ability.AbilitySheet;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.TestPlans;
import org.tasktelemetry.matchsimulator.engine.config.agents.DecisionConfig;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class PassOptionFinderTest {

    private final PitchAgents agents = new PitchAgents();

    @Test
    void theThrowInGoesToTheFreestOfThoseWhoCameShort() {
        PitchAgents.Agent taker = add(MatchSide.HOME, 60, 0);
        PitchAgents.Agent marked = add(MatchSide.HOME, 66, 5);
        PitchAgents.Agent free = add(MatchSide.HOME, 54, 4);
        add(MatchSide.HOME, 60, 25);
        add(MatchSide.AWAY, 67, 5);
        PitchGeometry geometry = new PitchGeometry(105, 68);
        DecisionConfig config = DecisionConfig.defaults();
        PitchReader reader = new PitchReader(geometry, config);
        DecisionContext context = new DecisionContext(geometry, reader, new AbilitySheet(), new MatchRandom(1),
                TestPlans.balanced());
        PassOptionFinder passes = new PassOptionFinder(config, context);

        PassOption pass = passes.throwInDelivery(agents, taker, List.of(marked, free));

        assertThat(pass.receiver()).isSameAs(free);
    }

    private PitchAgents.Agent add(MatchSide side, double x, double y) {
        Player player = TestTeams.player("p" + agents.all().size(), Role.MIDFIELDER, TestTeams.uniform(65));
        return agents.add(player, side, Role.MIDFIELDER, x, y);
    }
}

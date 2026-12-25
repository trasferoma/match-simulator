package org.tasktelemetry.matchsimulator.engine.agents.movement;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class ProximityRankingTest {

    private static final int DRAWS = 1000;

    private final PitchAgents agents = new PitchAgents();
    private final ProximityRanking ranking = ranking();

    @Test
    void atEqualDistanceTheDrawDecidesAndNotTheListOrder() {
        PitchAgents.Agent listedFirst = TestAgents.add(agents, MatchSide.HOME, Role.MIDFIELDER, 42.5, 34);
        TestAgents.add(agents, MatchSide.AWAY, Role.MIDFIELDER, 62.5, 34);

        int firstWins = 0;
        for (int draw = 0; draw < DRAWS; draw++) {
            PitchAgents.Agent chosen = closestToTheCentre();
            if (chosen == listedFirst) {
                firstWins++;
            }
        }

        assertThat(firstWins).isBetween(DRAWS * 2 / 5, DRAWS * 3 / 5);
    }

    @Test
    void theNearerPlayerWinsWhereverHeIsListed() {
        TestAgents.add(agents, MatchSide.HOME, Role.MIDFIELDER, 40, 34);
        PitchAgents.Agent nearer = TestAgents.add(agents, MatchSide.AWAY, Role.MIDFIELDER, 55, 34);

        assertThat(closestToTheCentre()).isSameAs(nearer);
    }

    private ProximityRanking ranking() {
        MatchRandom random = new MatchRandom(1);
        return new ProximityRanking(random, TestAgents.CONFIG.movement().tieToleranceMetres());
    }

    private PitchAgents.Agent closestToTheCentre() {
        double centreX = TestAgents.GEOMETRY.centreX();
        return ranking.closest(agents, agent -> Math.abs(agent.x() - centreX)).orElseThrow();
    }
}

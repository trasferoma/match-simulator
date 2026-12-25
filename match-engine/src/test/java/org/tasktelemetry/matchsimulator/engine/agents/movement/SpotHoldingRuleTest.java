package org.tasktelemetry.matchsimulator.engine.agents.movement;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class SpotHoldingRuleTest {

    private static final double ASKED_SPEED = 4;

    private enum Exemption {
        ACTING_ON_THE_BALL, SPRINTING, SUPPORTING_NEAR_THE_BALL
    }

    private final PitchAgents agents = new PitchAgents();
    private final SpotHoldingRule rule = new SpotHoldingRule(TestAgents.CONFIG.block());

    @ParameterizedTest
    @CsvSource({
        "MIDFIELDER, 2.5, false",
        "MIDFIELDER, 3.5, true",
        "DEFENDER, 1.5, false",
        "DEFENDER, 2.5, true"
    })
    void aPlayerLeavesOnlyWhenHisSpotIsFarEnough(Role role, double metres, boolean leaves) {
        PitchAgents.Agent agent = playerFarFromHisSpot(role, metres);

        applyWithBallFarAway();

        assertThat(agent.targetSpeed() > 0).isEqualTo(leaves);
    }

    @Test
    void aPlayerOnceMovingStopsOnlyAtHisSpot() {
        PitchAgents.Agent agent = playerFarFromHisSpot(Role.MIDFIELDER, 5);
        applyWithBallFarAway();

        agent.placeAt(48, 34);
        agent.headTo(50, 34, ASKED_SPEED);
        applyWithBallFarAway();
        double speedShortOfTheSpot = agent.targetSpeed();
        agent.placeAt(49.5, 34);
        agent.headTo(50, 34, ASKED_SPEED);
        applyWithBallFarAway();

        assertThat(speedShortOfTheSpot).isPositive();
        assertThat(agent.targetSpeed()).isZero();
    }

    @ParameterizedTest
    @EnumSource(Exemption.class)
    void anInvolvedPlayerIsNotHeld(Exemption exemption) {
        PitchAgents.Agent agent = playerFarFromHisSpot(Role.MIDFIELDER, 1);
        double ballX = 0;
        if (exemption == Exemption.ACTING_ON_THE_BALL) {
            agent.actOnBall();
        } else if (exemption == Exemption.SPRINTING) {
            agent.sprint();
        } else {
            ballX = agent.x() + 10;
        }

        rule.apply(agents, ballX, agent.y(), MatchSide.HOME);

        assertThat(agent.targetSpeed()).isEqualTo(ASKED_SPEED);
    }

    private PitchAgents.Agent playerFarFromHisSpot(Role role, double metres) {
        PitchAgents.Agent agent = TestAgents.add(agents, MatchSide.HOME, role, 50 - metres, 34);
        agent.headTo(50, 34, ASKED_SPEED);
        return agent;
    }

    private void applyWithBallFarAway() {
        rule.apply(agents, 0, 0, MatchSide.AWAY);
    }
}

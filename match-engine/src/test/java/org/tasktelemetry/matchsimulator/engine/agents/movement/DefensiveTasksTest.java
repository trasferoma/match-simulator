package org.tasktelemetry.matchsimulator.engine.agents.movement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.TestPlans;
import org.tasktelemetry.matchsimulator.engine.config.agents.DefenceConfig;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class DefensiveTasksTest {

    private static final double OUTSIDE_THE_PRESSING_ZONE = 20;
    private static final double INSIDE_THE_PRESSING_ZONE = 70;
    private static final int STEPS_PAST_THE_REACTION = 20;

    private final DefenceConfig config = TestAgents.CONFIG.defence();
    private final PitchAgents agents = new PitchAgents();
    private final DefensiveTasks tasks = defensiveTasks();

    @Test
    void theContainingDefenderDoesNotMirrorSmallSidewaysMoves() {
        PitchAgents.Agent carrier = carrierAt(OUTSIDE_THE_PRESSING_ZONE);
        PitchAgents.Agent defender = defenderNear(carrier);
        tasks.organise(agents, carrier);
        double chosenY = defender.targetY();

        carrier.placeAt(carrier.x(), carrier.y() + 1);
        tasks.organise(agents, carrier);
        double afterSmallMove = defender.targetY();
        carrier.placeAt(carrier.x(), carrier.y() + 2);
        tasks.organise(agents, carrier);

        assertThat(afterSmallMove).isEqualTo(chosenY);
        assertThat(defender.targetY()).isGreaterThan(chosenY + config.pressing().containTolerance());
    }

    @Test
    void outsideThePressingZoneTheNearestDefenderOnlyContains() {
        PitchAgents.Agent carrier = carrierAt(OUTSIDE_THE_PRESSING_ZONE);
        PitchAgents.Agent defender = defenderNear(carrier);

        organiseFor(carrier, STEPS_PAST_THE_REACTION);

        assertThat(gapBetween(defender, carrier)).isCloseTo(config.pressing().containGap(), within(0.01));
    }

    @Test
    void aBeatenDefenderLeavesTheCarrierToATeammate() {
        PitchAgents.Agent carrier = carrierAt(OUTSIDE_THE_PRESSING_ZONE);
        PitchAgents.Agent beaten = defenderNear(carrier);
        PitchAgents.Agent teammate = defenderAt(35, 34);
        beaten.fallBehind(10);

        tasks.organise(agents, carrier);

        assertThat(gapBetween(teammate, carrier)).isCloseTo(config.pressing().containGap(), within(0.01));
        assertThat(beaten.hasTask()).isFalse();
    }

    @Test
    void theDefenderGoesToContactOnlyAfterHisReactionTime() {
        PitchAgents.Agent carrier = carrierAt(INSIDE_THE_PRESSING_ZONE);
        PitchAgents.Agent defender = defenderNear(carrier);

        tasks.organise(agents, carrier);
        double gapOnReception = gapBetween(defender, carrier);
        organiseFor(carrier, STEPS_PAST_THE_REACTION);

        assertThat(gapOnReception).isCloseTo(config.pressing().containGap(), within(0.01));
        assertThat(gapBetween(defender, carrier)).isCloseTo(config.pressing().contactGap(), within(0.01));
    }

    @Test
    void theCoverIsSentOnlyOnceTheFirstDefenderGoesToContact() {
        PitchAgents.Agent carrier = carrierAt(INSIDE_THE_PRESSING_ZONE);
        defenderAt(73, 34);
        PitchAgents.Agent second = defenderAt(78, 40);

        tasks.organise(agents, carrier);
        boolean coveringWhileContaining = second.hasTask();
        organiseFor(carrier, STEPS_PAST_THE_REACTION);

        assertThat(coveringWhileContaining).isFalse();
        assertThat(second.hasTask()).isTrue();
    }

    @Test
    void theCoveringDefenderKeepsHisTaskWhenATeammateGetsSlightlyCloser() {
        PitchAgents.Agent carrier = carrierAt(INSIDE_THE_PRESSING_ZONE);
        defenderAt(73, 34);
        PitchAgents.Agent cover = defenderAt(78, 40);
        PitchAgents.Agent teammate = defenderAt(78, 26);
        organiseFor(carrier, STEPS_PAST_THE_REACTION);

        teammate.placeAt(78, 29);
        tasks.organise(agents, carrier);

        assertThat(cover.hasTask()).isTrue();
        assertThat(teammate.hasTask()).isFalse();
    }

    @Test
    void aFormerMarkerHasNoClaimOnTheManHandedToATeammate() {
        PitchAgents.Agent carrier = carrierAt(OUTSIDE_THE_PRESSING_ZONE);
        defenderNear(carrier);
        PitchAgents.Agent threat = TestAgents.add(agents, MatchSide.HOME, Role.FORWARD, 70, 34);
        PitchAgents.Agent former = defenderAt(76, 34);
        PitchAgents.Agent current = defenderAt(76, 42);
        tasks.organise(agents, carrier);
        former.placeAt(76, 46);
        current.placeAt(76, 38);
        tasks.organise(agents, carrier);

        former.placeAt(76, 39);
        current.placeAt(76, 40);
        tasks.organise(agents, carrier);

        assertThat(current.isMarking(threat)).isTrue();
        assertThat(former.isMarking(threat)).isFalse();
    }

    private DefensiveTasks defensiveTasks() {
        double stepSeconds = TestAgents.CONFIG.stepSeconds();
        MatchRandom random = new MatchRandom(1);
        ProximityRanking ranking = new ProximityRanking(random, TestAgents.CONFIG.movement().tieToleranceMetres());
        TransitionTimer transitions = new TransitionTimer(config.transition(), stepSeconds, TestPlans.balanced());
        return new DefensiveTasks(config, TestAgents.GEOMETRY, ranking, transitions, TestPlans.balanced(),
                stepSeconds);
    }

    private PitchAgents.Agent carrierAt(double x) {
        return TestAgents.add(agents, MatchSide.HOME, Role.MIDFIELDER, x, TestAgents.GEOMETRY.centreY());
    }

    private PitchAgents.Agent defenderNear(PitchAgents.Agent carrier) {
        return TestAgents.add(agents, MatchSide.AWAY, Role.MIDFIELDER, carrier.x() + 10, carrier.y());
    }

    private PitchAgents.Agent defenderAt(double x, double y) {
        return TestAgents.add(agents, MatchSide.AWAY, Role.MIDFIELDER, x, y);
    }

    private void organiseFor(PitchAgents.Agent carrier, int steps) {
        for (int step = 0; step < steps; step++) {
            tasks.organise(agents, carrier);
        }
    }

    private double gapBetween(PitchAgents.Agent defender, PitchAgents.Agent carrier) {
        return PitchGeometry.distance(defender.targetX(), defender.targetY(), carrier.x(), carrier.y());
    }
}

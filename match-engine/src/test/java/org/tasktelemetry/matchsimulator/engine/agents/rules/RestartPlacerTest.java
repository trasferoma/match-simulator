package org.tasktelemetry.matchsimulator.engine.agents.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.TestTeams;
import org.tasktelemetry.matchsimulator.engine.agents.ability.AbilitySheet;
import org.tasktelemetry.matchsimulator.engine.agents.ability.EffectiveAbilities;
import org.tasktelemetry.matchsimulator.engine.agents.ball.OffsideLine;
import org.tasktelemetry.matchsimulator.engine.agents.ball.OutOfPlayRule;
import org.tasktelemetry.matchsimulator.engine.agents.movement.BackLineRule;
import org.tasktelemetry.matchsimulator.engine.agents.movement.FormationSpots;
import org.tasktelemetry.matchsimulator.engine.agents.movement.PlayerMotion;
import org.tasktelemetry.matchsimulator.engine.agents.movement.ProximityRanking;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.TestPlans;
import org.tasktelemetry.matchsimulator.engine.config.agents.AgentEngineConfig;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class RestartPlacerTest {

    private static final double ROUNDING = 0.05;

    private final AgentEngineConfig config = AgentEngineConfig.defaults();
    private final PitchGeometry geometry = new PitchGeometry(105, 68);
    private final PitchAgents agents = new PitchAgents();
    private final AbilitySheet abilities = new AbilitySheet();
    private final ProximityRanking ranking = new ProximityRanking(new MatchRandom(1),
            config.movement().tieToleranceMetres());

    @ParameterizedTest(name = "{0} is taken by the goalkeeper: {1}")
    @CsvSource({
            "KICK_OFF, false",
            "THROW_IN, false",
            "GOAL_KICK, true",
            "CORNER, false",
            "FREE_KICK, false",
            "PENALTY, false"
    })
    void onlyTheGoalKickIsForTheKeeperAndTheTakerGoesToTheBall(OutOfPlayRule.RestartKind kind, boolean keeper) {
        lineUpBothTeams(0, 0);
        OutOfPlayRule.Restart restart = new OutOfPlayRule.Restart(kind, MatchSide.HOME, 60, 20);

        PitchAgents.Agent taker = place(restart);

        assertThat(taker.side()).isEqualTo(MatchSide.HOME);
        assertThat(taker.isGoalkeeper()).isEqualTo(keeper);
        assertThat(taker.targetX()).isEqualTo(restart.x());
        assertThat(taker.targetY()).isEqualTo(restart.y());
    }

    @Test
    void theBestShooterTakesThePenalty() {
        lineUpBothTeams(0, 0);
        PitchAgents.Agent sharpshooter = agents.all().get(3);
        PlayerAttributes sharp = TestTeams.uniform(90);
        abilities.enter(sharpshooter, new EffectiveAbilities(sharp, 1));
        OutOfPlayRule.Restart penalty = new OutOfPlayRule.Restart(OutOfPlayRule.RestartKind.PENALTY, MatchSide.HOME,
                94, 34);

        PitchAgents.Agent taker = place(penalty);

        assertThat(taker).isSameAs(sharpshooter);
    }

    @ParameterizedTest(name = "attack short of {0}, defence short of {1}")
    @CsvSource({
            "0, 0, 7, 2, 9",
            "1, 0, 6, 2, 9",
            "0, 1, 7, 2, 9"
    })
    void aCornerFillsTheBoxAndKeepsTwoBackEvenWithTenMen(int attackersMissing, int defendersMissing,
            int attackersInBox, int attackersBack, int defendersInBox) {
        lineUpBothTeams(attackersMissing, defendersMissing);
        OutOfPlayRule.Restart corner = new OutOfPlayRule.Restart(OutOfPlayRule.RestartKind.CORNER, MatchSide.HOME,
                104.5, 0.5);

        PitchAgents.Agent taker = place(corner);

        List<PitchAgents.Agent> attackers = outfield(MatchSide.HOME, taker);
        List<PitchAgents.Agent> defenders = outfield(MatchSide.AWAY, taker);
        assertThat(attackers).filteredOn(this::isAtTheAwayBox).hasSize(attackersInBox);
        assertThat(attackers).filteredOn(agent -> agent.targetX() < geometry.centreX()).hasSize(attackersBack);
        assertThat(defenders).filteredOn(this::isAtTheAwayBox).hasSize(defendersInBox);
    }

    @ParameterizedTest(name = "{0} at {1},{2}")
    @CsvSource({
            "KICK_OFF, 52.5, 34",
            "FREE_KICK, 50, 34",
            "FREE_KICK, 80, 30",
            "OFFSIDE_FREE_KICK, 30, 40"
    })
    void opponentsStandOffTheBall(OutOfPlayRule.RestartKind kind, double x, double y) {
        lineUpBothTeams(0, 0);
        OutOfPlayRule.Restart restart = new OutOfPlayRule.Restart(kind, MatchSide.HOME, x, y);

        PitchAgents.Agent taker = place(restart);

        double distance = config.restart().spots().opponentDistance() - ROUNDING;
        assertThat(outfield(MatchSide.AWAY, taker)).allSatisfy(opponent -> assertThat(
                PitchGeometry.distance(opponent.targetX(), opponent.targetY(), x, y))
                .isGreaterThanOrEqualTo(distance));
    }

    @ParameterizedTest(name = "goal kick from {0}")
    @CsvSource("5.5, 43.16")
    void opponentsLeaveTheBoxForAGoalKick(double x, double y) {
        lineUpBothTeams(0, 0);
        OutOfPlayRule.Restart goalKick = new OutOfPlayRule.Restart(OutOfPlayRule.RestartKind.GOAL_KICK,
                MatchSide.HOME, x, y);

        PitchAgents.Agent taker = place(goalKick);

        double areaDepth = config.ball().recording().areaDepth();
        assertThat(outfield(MatchSide.AWAY, taker))
                .allSatisfy(opponent -> assertThat(opponent.targetX()).isGreaterThan(areaDepth));
    }

    @ParameterizedTest(name = "kick-off from {0},{1}")
    @CsvSource("52.5, 34")
    void atKickOffEveryoneIsInHisHalfAndOneMateStandsByTheTaker(double x, double y) {
        lineUpBothTeams(0, 0);
        OutOfPlayRule.Restart kickOff = new OutOfPlayRule.Restart(OutOfPlayRule.RestartKind.KICK_OFF,
                MatchSide.HOME, x, y);

        PitchAgents.Agent taker = place(kickOff);

        List<PitchAgents.Agent> mates = outfield(MatchSide.HOME, taker);
        assertThat(mates).allSatisfy(mate -> assertThat(mate.targetX()).isLessThanOrEqualTo(x));
        assertThat(outfield(MatchSide.AWAY, taker))
                .allSatisfy(opponent -> assertThat(opponent.targetX()).isGreaterThanOrEqualTo(x));
        assertThat(mates)
                .filteredOn(mate -> PitchGeometry.distance(mate.targetX(), mate.targetY(), x, y) < 4)
                .hasSize(1);
    }

    @ParameterizedTest(name = "throw-in from {0},{1}")
    @CsvSource("60, 0.5")
    void twoMatesComeTowardsAThrowInOneAheadAndOneBehind(double x, double y) {
        lineUpBothTeams(0, 0);
        OutOfPlayRule.Restart throwIn = new OutOfPlayRule.Restart(OutOfPlayRule.RestartKind.THROW_IN,
                MatchSide.HOME, x, y);

        PitchAgents.Agent taker = takerFor(throwIn);
        List<PitchAgents.Agent> comingShort = place(throwIn, taker);

        assertThat(comingShort).hasSize(2).doesNotContain(taker);
        List<PitchAgents.Agent> close = outfield(MatchSide.HOME, taker).stream()
                .filter(mate -> PitchGeometry.distance(mate.targetX(), mate.targetY(), x, y) < 9)
                .toList();
        assertThat(close).anyMatch(mate -> mate.targetX() > x);
        assertThat(close).anyMatch(mate -> mate.targetX() < x);
    }

    @ParameterizedTest(name = "{0} for {1} from {2},{3}: the last man of {4} stands {5} m out")
    @CsvSource({
            "THROW_IN, HOME, 75, 0, AWAY, 16.875",
            "FREE_KICK, HOME, 70, 30, AWAY, 20.125",
            "OFFSIDE_FREE_KICK, AWAY, 35, 40, HOME, 20.125",
            "THROW_IN, HOME, 20, 0, HOME, 8",
            "THROW_IN, AWAY, 85, 68, AWAY, 8"
    })
    void inAShapeRestartTheBackLineKeepsItsDistanceFromItsOwnGoal(OutOfPlayRule.RestartKind kind,
            MatchSide restarting, double x, double y, MatchSide observed, double expectedRear) {
        lineUpBothTeams(0, 0);
        OutOfPlayRule.Restart restart = new OutOfPlayRule.Restart(kind, restarting, x, y);

        PitchAgents.Agent taker = place(restart);

        Map<Role, Double> depths = outfield(observed, taker).stream()
                .collect(Collectors.toMap(PitchAgents.Agent::sector,
                        agent -> geometry.depthOf(observed, agent.targetX()), Math::min));
        assertThat(depths.get(Role.DEFENDER)).isCloseTo(expectedRear, within(ROUNDING));
        assertThat(depths.get(Role.MIDFIELDER)).isGreaterThan(depths.get(Role.DEFENDER));
        assertThat(depths.get(Role.FORWARD)).isGreaterThan(depths.get(Role.MIDFIELDER));
    }

    @ParameterizedTest(name = "{0} for {1} from {2},{3}")
    @CsvSource({
            "FREE_KICK, HOME, 70, 30",
            "OFFSIDE_FREE_KICK, AWAY, 35, 40"
    })
    void atADistantFreeKickTheMatesHoldTheLineTheDefendersAreMovingTo(OutOfPlayRule.RestartKind kind,
            MatchSide restarting, double x, double y) {
        lineUpBothTeams(0, 0);
        OutOfPlayRule.Restart restart = new OutOfPlayRule.Restart(kind, restarting, x, y);

        PitchAgents.Agent taker = place(restart);

        double lastDefender = geometry.length() - 20.125;
        double expected = lastDefender - config.restart().freeKick().onsideMargin();
        double furthestMate = outfield(restarting, taker).stream()
                .mapToDouble(mate -> geometry.depthOf(restarting, mate.targetX()))
                .max()
                .orElseThrow();
        assertThat(furthestMate).isCloseTo(expected, within(ROUNDING));
    }

    private PitchAgents.Agent place(OutOfPlayRule.Restart restart) {
        PitchAgents.Agent taker = takerFor(restart);
        place(restart, taker);
        return taker;
    }

    private PitchAgents.Agent takerFor(OutOfPlayRule.Restart restart) {
        RestartTakerPicker takers = new RestartTakerPicker(geometry, ranking, abilities);
        return takers.takerFor(agents, restart);
    }

    private List<PitchAgents.Agent> place(OutOfPlayRule.Restart restart, PitchAgents.Agent taker) {
        PlayerMotion motion = new PlayerMotion(config.movement(), geometry, config.stepSeconds());
        RestartPlacer placer = new RestartPlacer(geometry, config.restart(), ranking, motion,
                new BackLineRule(geometry, config.block(), TestPlans.balanced()), new OffsideLine(geometry));
        return placer.place(agents, restart, taker);
    }

    private boolean isAtTheAwayBox(PitchAgents.Agent agent) {
        double depthToGoalLine = geometry.length() - agent.targetX();
        double offCentre = Math.abs(agent.targetY() - geometry.centreY());
        return depthToGoalLine <= 18 && offCentre <= config.ball().recording().areaHalfWidth();
    }

    private List<PitchAgents.Agent> outfield(MatchSide side, PitchAgents.Agent taker) {
        return agents.all().stream()
                .filter(agent -> agent.side() == side && !agent.isGoalkeeper() && agent != taker)
                .toList();
    }

    private void lineUpBothTeams(int homeForwardsMissing, int awayForwardsMissing) {
        lineUp(MatchSide.HOME, 2 - homeForwardsMissing);
        lineUp(MatchSide.AWAY, 2 - awayForwardsMissing);
    }

    private void lineUp(MatchSide side, int forwards) {
        add(side, Role.GOALKEEPER, 1);
        add(side, Role.DEFENDER, 4);
        add(side, Role.MIDFIELDER, 4);
        add(side, Role.FORWARD, forwards);
        new FormationSpots(config.block()).assign(agents, side);
    }

    private void add(MatchSide side, Role role, int men) {
        for (int man = 0; man < men; man++) {
            PlayerAttributes attributes = TestTeams.uniform(65);
            Player player = TestTeams.player("p" + agents.all().size(), role, attributes);
            PitchAgents.Agent agent = agents.add(player, side, role, geometry.centreX(), geometry.centreY());
            abilities.enter(agent, new EffectiveAbilities(attributes, 1));
        }
    }
}

package org.tasktelemetry.matchsimulator.engine.agents.ball;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.LongStream;

import org.junit.jupiter.api.Test;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.TestTeams;
import org.tasktelemetry.matchsimulator.engine.agents.ability.AbilitySheet;
import org.tasktelemetry.matchsimulator.engine.agents.ability.EffectiveAbilities;
import org.tasktelemetry.matchsimulator.engine.agents.decision.DecisionContext;
import org.tasktelemetry.matchsimulator.engine.agents.decision.PitchReader;
import org.tasktelemetry.matchsimulator.engine.agents.event.AgentEventRecorder;
import org.tasktelemetry.matchsimulator.engine.agents.event.DurationLedger;
import org.tasktelemetry.matchsimulator.engine.agents.event.MotionBroadcaster;
import org.tasktelemetry.matchsimulator.engine.agents.event.PhaseTracker;
import org.tasktelemetry.matchsimulator.engine.agents.event.ZoneLocator;
import org.tasktelemetry.matchsimulator.engine.agents.movement.BackLineRule;
import org.tasktelemetry.matchsimulator.engine.agents.movement.PlayerMotion;
import org.tasktelemetry.matchsimulator.engine.agents.movement.ProximityRanking;
import org.tasktelemetry.matchsimulator.engine.agents.movement.TransitionTimer;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.agents.rules.CelebrationDirector;
import org.tasktelemetry.matchsimulator.engine.agents.rules.celebration.ChoreographyPicker;
import org.tasktelemetry.matchsimulator.engine.agents.rules.celebration.SeededChoreographyPicker;
import org.tasktelemetry.matchsimulator.engine.agents.rules.RestartPlacer;
import org.tasktelemetry.matchsimulator.engine.agents.rules.RestartTakerPicker;
import org.tasktelemetry.matchsimulator.engine.agents.shot.ShotOutcomeDrawer;
import org.tasktelemetry.matchsimulator.engine.agents.shot.ShotTaker;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.SidePlans;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.TestPlans;
import org.tasktelemetry.matchsimulator.engine.config.ShotConfig;
import org.tasktelemetry.matchsimulator.engine.config.agents.AgentEngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.ShotKind;
import org.tasktelemetry.matchsimulator.engine.event.ShotProfile;
import org.tasktelemetry.matchsimulator.engine.event.ShotQuality;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class FlightResolverTest {

    private static final double UNCONTROLLABLE_SPEED = 30;
    private static final double TOO_FAST_EVEN_FOR_A_TEAMMATE = 70;
    private static final double BESIDE_THE_PATH = 1.2;
    private static final int SEEDS = 40;

    @Test
    void aDefenderWhoCannotControlACrossInTheAreaClearsIt() {
        Scene scene = new Scene(1);
        scene.cross(90, 20, 0, UNCONTROLLABLE_SPEED, 1);

        scene.reachedBy(MatchSide.AWAY);

        assertThat(scene.outcomes()).containsExactly(EventType.CROSS_COMPLETED, EventType.CLEARANCE);
    }

    @Test
    void aClearedCrossLeavesNoPasserBehindToBeCreditedWithAnAssist() {
        Scene scene = new Scene(1);
        scene.cross(90, 20, 0, UNCONTROLLABLE_SPEED, 1);
        scene.passedEarlierByATeammate();

        scene.reachedBy(MatchSide.AWAY);

        assertThat(scene.ball.lastPasser()).isNull();
    }

    @Test
    void aCrossIsTurnedBehindOnlyBeforeItReachesTheArea() {
        List<EventType> beforeTheArea = outcomesOverManySeeds(60, 10, UNCONTROLLABLE_SPEED, 0, 7);
        List<EventType> inTheArea = outcomesOverManySeeds(90, 20, 0, UNCONTROLLABLE_SPEED, 1);

        assertThat(beforeTheArea).contains(EventType.CROSS_DEFLECTED_TO_CORNER);
        assertThat(inTheArea).doesNotContain(EventType.CROSS_DEFLECTED_TO_CORNER);
    }

    @Test
    void theFirstTouchOfATeammateCompletesTheCrossEvenIfHeCannotControlIt() {
        Scene scene = new Scene(1);
        scene.cross(90, 20, 0, TOO_FAST_EVEN_FOR_A_TEAMMATE, 1);

        scene.reachedBy(MatchSide.HOME);

        assertThat(scene.outcomes()).containsExactly(EventType.CROSS_COMPLETED);
    }

    @Test
    void aTeammateOffsideAtTheFirstTouchIsPenalisedWhenHeReceivesTheSecondBall() {
        Scene scene = new Scene(1);
        scene.cross(90, 20, 0, TOO_FAST_EVEN_FOR_A_TEAMMATE, 1);
        PitchAgents.Agent offside = scene.add(MatchSide.HOME, 100, 50);
        scene.add(MatchSide.AWAY, 0, 0);
        scene.reachedBy(MatchSide.HOME);

        scene.looseBallReaches(offside);

        assertThat(scene.outcomes()).containsExactly(EventType.CROSS_COMPLETED, EventType.OFFSIDE);
    }

    @Test
    void aCrossATeammateReachesFirstBecomesTheLastPassOfItsTeam() {
        Scene scene = new Scene(1);
        scene.cross(90, 20, 0, TOO_FAST_EVEN_FOR_A_TEAMMATE, 1);
        PitchAgents.Agent crosser = scene.ball.lastTouch();
        scene.passedEarlierByATeammate();

        scene.reachedBy(MatchSide.HOME);

        assertThat(scene.ball.lastPasser()).isSameAs(crosser);
    }

    @Test
    void aTeammateOfTheCrosserNeverTurnsItBehindAfterADefenderTouchedIt() {
        for (long seed = 1; seed <= SEEDS; seed++) {
            Scene scene = new Scene(seed);
            scene.cross(60, 10, UNCONTROLLABLE_SPEED, 0, 7);
            scene.touchedByADefender();

            scene.reachedBy(MatchSide.HOME);

            assertThat(scene.outcomes()).doesNotContain(EventType.CROSS_DEFLECTED_TO_CORNER);
        }
    }

    @Test
    void aTeammateWhoCollectsADeflectedPassEarnsNobodyAnAssist() {
        List<Scene> collected = LongStream.rangeClosed(1, SEEDS)
                .mapToObj(FlightResolverTest::deflectedPassReachingATeammate)
                .filter(scene -> scene.outcomes().contains(EventType.PASS_COMPLETED))
                .toList();

        assertThat(collected).isNotEmpty();
        assertThat(collected).allSatisfy(scene -> assertThat(scene.ball.lastPasser()).isNull());
    }

    @Test
    void aPasserWhoLeftWhileTheBallWasTravellingEarnsNoAssist() {
        Scene scene = new Scene(1);
        scene.pass(50, 34, 8, 0, 1);
        PitchAgents.Agent passer = scene.ball.lastTouch();
        scene.agents.remove(passer);

        scene.reachedBy(MatchSide.HOME);

        assertThat(scene.outcomes()).containsExactly(EventType.PASS_COMPLETED);
        assertThat(scene.ball.lastPasser()).isNull();
    }

    private static Scene deflectedPassReachingATeammate(long seed) {
        Scene scene = new Scene(seed);
        scene.pass(50, 34, UNCONTROLLABLE_SPEED, 0, 1);
        scene.passedEarlierByATeammate();
        scene.reachedBy(MatchSide.AWAY);
        if (scene.ball.lastTouch().side() == MatchSide.AWAY && scene.ball.flight() != null) {
            scene.ball.roll();
            scene.reachedBy(MatchSide.HOME);
        }
        return scene;
    }

    @Test
    void anAttackerWhoRecoversABlockedShotEarnsNobodyAnAssist() {
        List<Scene> recovered = LongStream.rangeClosed(1, SEEDS)
                .mapToObj(FlightResolverTest::blockedShot)
                .filter(Scene::isCarriedByTheAttack)
                .toList();

        assertThat(recovered).isNotEmpty();
        assertThat(recovered).allSatisfy(scene -> assertThat(scene.ball.lastPasser()).isNull());
    }

    @Test
    void aGoalSetsTheScorerCelebrating() {
        Scene scene = new Scene(1);

        PitchAgents.Agent scorer = scene.shot(90, 34, ShotOutcomeDrawer.Result.GOAL);

        assertThat(scene.restarts.isCelebrating(scorer)).isTrue();
    }

    private static Scene blockedShot(long seed) {
        Scene scene = new Scene(seed);
        scene.passedEarlierByATeammate();
        scene.shot(90, 34, ShotOutcomeDrawer.Result.BLOCKED);
        return scene;
    }

    private static List<EventType> outcomesOverManySeeds(double x, double y, double velocityX, double velocityY,
            int steps) {
        return LongStream.rangeClosed(1, SEEDS)
                .boxed()
                .flatMap(seed -> {
                    Scene scene = new Scene(seed);
                    scene.cross(x, y, velocityX, velocityY, steps);
                    scene.reachedBy(MatchSide.AWAY);
                    return scene.outcomes().stream();
                })
                .toList();
    }

    private static final class Scene {

        private final AgentEngineConfig config = AgentEngineConfig.defaults();
        private final PitchGeometry geometry = new PitchGeometry(105, 68);
        private final PitchAgents agents = new PitchAgents();
        private final AbilitySheet abilities = new AbilitySheet();
        private final SidePlans plans = TestPlans.balanced();
        private final TransitionTimer transitions = new TransitionTimer(config.defence().transition(), 0.1, plans);
        private final BallInPlay ball = new BallInPlay(transitions, config.ball().flight(), 0.1);
        private final PhaseTracker phases = new PhaseTracker(transitions);
        private final ZoneLocator locator = new ZoneLocator(geometry, config.ball().recording());
        private final AgentEventRecorder recorder = new AgentEventRecorder(locator, ball, phases,
                new DurationLedger(0.1, 1), MotionBroadcaster.silent(agents, ball, 2, 0.1));
        private final FlightResolver flights;
        private final RestartRunner restarts;

        private Scene(long seed) {
            MatchRandom random = new MatchRandom(seed);
            ProximityRanking ranking = new ProximityRanking(random, config.movement().tieToleranceMetres());
            OffsideLine offsideLine = new OffsideLine(geometry);
            PitchReader reader = new PitchReader(geometry, config.decision());
            DecisionContext context = new DecisionContext(geometry, reader, abilities, random, plans);
            Kicker kicker = new Kicker(config.ball().flight(), config.chance().shooting(), offsideLine, abilities,
                    random, geometry);
            RestartTakerPicker takers = new RestartTakerPicker(geometry, ranking, abilities);
            PlayerMotion motion = new PlayerMotion(config.movement(), geometry, 0.1);
            RestartPlacer placer = new RestartPlacer(geometry, config.restart(), ranking, motion,
                    new BackLineRule(geometry, config.block(), plans), offsideLine);
            ChoreographyPicker choreographies = new SeededChoreographyPicker(geometry,
                    config.restart().celebration(), 0.1, random);
            CelebrationDirector celebrations = new CelebrationDirector(choreographies, config.restart(), motion,
                    0.1);
            RestartRunner.Staff staff = new RestartRunner.Staff(takers, placer, celebrations);
            restarts = new RestartRunner(geometry, config.restart(), staff, ball, phases);
            OutOfPlayRule outOfPlay = new OutOfPlayRule(geometry, config.restart().spots());
            FlightResolver.Referee referee = new FlightResolver.Referee(recorder, phases, restarts, outOfPlay,
                    locator);
            ShotTaker shots = new ShotTaker(config.chance(), ShotConfig.defaults(), context);
            BallContest contest = new BallContest(config.ball(), abilities, ranking, random);
            FlightResolver.Actors actors = new FlightResolver.Actors(contest, kicker, shots, ranking, random);
            flights = new FlightResolver(geometry, config.ball(), ShotConfig.defaults(), referee, actors);
            recorder.startPeriod(MatchPeriod.FIRST_HALF, EventType.KICK_OFF);
        }

        private void cross(double x, double y, double velocityX, double velocityY, int steps) {
            release(BallFlight.Kind.CROSS, x, y, velocityX, velocityY, steps);
        }

        private void pass(double x, double y, double velocityX, double velocityY, int steps) {
            release(BallFlight.Kind.PASS, x, y, velocityX, velocityY, steps);
        }

        private void release(BallFlight.Kind kind, double x, double y, double velocityX, double velocityY,
                int steps) {
            PitchAgents.Agent author = add(MatchSide.HOME, x, y);
            ball.stop(x, y, MatchSide.HOME);
            AgentEventRecorder.Origin origin = recorder.originOf(MatchSide.HOME);
            BallFlight.Delivery delivery = new BallFlight.Delivery(kind, origin, author, null, List.of(), null, null);
            BallFlight flight = new BallFlight(velocityX, velocityY, 40, 0, delivery);
            ball.release(flight, author);
            for (int step = 0; step < steps; step++) {
                ball.roll();
            }
        }

        private PitchAgents.Agent shot(double x, double y, ShotOutcomeDrawer.Result result) {
            PitchAgents.Agent shooter = add(MatchSide.HOME, x, y);
            PitchAgents.Agent defender = add(MatchSide.AWAY, x + 2, y);
            ShotProfile profile = ShotProfile.ofShot(0.1, ShotKind.FOOT, ShotQuality.ATTEMPT);
            ShotTaker.Shot shot = new ShotTaker.Shot(profile, result, null, defender, x, y);
            AgentEventRecorder.Origin origin = recorder.originOf(MatchSide.HOME);
            BallFlight.Delivery delivery = new BallFlight.Delivery(BallFlight.Kind.SHOT, origin, shooter, null,
                    List.of(), shot, null);
            BallFlight flight = new BallFlight(0, 0, 0, 0, delivery);
            ball.release(flight, shooter);
            flights.resolve(agents, ball);
            return shooter;
        }

        private void looseBallReaches(PitchAgents.Agent agent) {
            ball.flight().redirect(2, 0, 0, 0);
            ball.roll();
            agent.placeAt(ball.x(), ball.y());
            flights.resolve(agents, ball);
        }

        private boolean isCarriedByTheAttack() {
            return ball.carrier() != null && ball.carrier().side() == MatchSide.HOME;
        }

        private void passedEarlierByATeammate() {
            PitchAgents.Agent earlierPasser = add(MatchSide.HOME, 0, 0);
            ball.rememberPasser(earlierPasser);
        }

        private void touchedByADefender() {
            ball.touchedBy(add(MatchSide.AWAY, 0, 0));
        }

        private void reachedBy(MatchSide side) {
            double alongX = ball.x() - ball.previousX();
            double alongY = ball.y() - ball.previousY();
            double travel = Math.sqrt(alongX * alongX + alongY * alongY);
            double x = ball.previousX() + alongX / 2 - alongY / travel * BESIDE_THE_PATH;
            double y = ball.previousY() + alongY / 2 + alongX / travel * BESIDE_THE_PATH;
            add(side, x, y);
            flights.resolve(agents, ball);
        }

        private PitchAgents.Agent add(MatchSide side, double x, double y) {
            Player player = TestTeams.player("p" + agents.all().size(), Role.MIDFIELDER, TestTeams.uniform(60));
            PitchAgents.Agent agent = agents.add(player, side, Role.MIDFIELDER, x, y);
            abilities.enter(agent, new EffectiveAbilities(player.attributes(), 1));
            return agent;
        }

        private List<EventType> outcomes() {
            return recorder.events().stream()
                    .map(MatchEvent::type)
                    .filter(type -> type != EventType.KICK_OFF)
                    .toList();
        }
    }
}

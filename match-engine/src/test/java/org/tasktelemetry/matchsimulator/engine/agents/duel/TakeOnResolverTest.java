package org.tasktelemetry.matchsimulator.engine.agents.duel;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.TestTeams;
import org.tasktelemetry.matchsimulator.engine.agents.ability.AbilitySheet;
import org.tasktelemetry.matchsimulator.engine.agents.ability.EffectiveAbilities;
import org.tasktelemetry.matchsimulator.engine.agents.ball.BallInPlay;
import org.tasktelemetry.matchsimulator.engine.agents.ball.OffsideLine;
import org.tasktelemetry.matchsimulator.engine.agents.ball.RestartRunner;
import org.tasktelemetry.matchsimulator.engine.agents.decision.CarrierDecider;
import org.tasktelemetry.matchsimulator.engine.agents.decision.DecisionContext;
import org.tasktelemetry.matchsimulator.engine.agents.decision.PitchReader;
import org.tasktelemetry.matchsimulator.engine.agents.movement.BackLineRule;
import org.tasktelemetry.matchsimulator.engine.agents.movement.PlayerMotion;
import org.tasktelemetry.matchsimulator.engine.agents.movement.ProximityRanking;
import org.tasktelemetry.matchsimulator.engine.agents.movement.TransitionTimer;
import org.tasktelemetry.matchsimulator.engine.agents.event.PhaseTracker;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.agents.rules.PlayerExchange;
import org.tasktelemetry.matchsimulator.engine.agents.rules.CelebrationDirector;
import org.tasktelemetry.matchsimulator.engine.agents.rules.celebration.ChoreographyPicker;
import org.tasktelemetry.matchsimulator.engine.agents.rules.celebration.SeededChoreographyPicker;
import org.tasktelemetry.matchsimulator.engine.agents.rules.RestartPlacer;
import org.tasktelemetry.matchsimulator.engine.agents.rules.RestartTakerPicker;
import org.tasktelemetry.matchsimulator.engine.agents.shot.ShotTaker;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.TestPlans;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.config.agents.AgentEngineConfig;
import org.tasktelemetry.matchsimulator.engine.config.agents.TakeOnConfig;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class TakeOnResolverTest {

    private static final int SEEDS = 40;

    @Test
    void anAttemptIsNeverDroppedAndEndsWithinItsTimeLimit() {
        List<Boolean> ballWon = new ArrayList<>();
        for (long seed = 1; seed <= SEEDS; seed++) {
            Scene scene = new Scene(seed, 2.5);

            TakeOnResolver.Outcome outcome = scene.playUntilSettled();

            ballWon.add(outcome.result() == TakeOnResolver.Result.BALL_WON);
        }

        assertThat(ballWon).contains(true, false);
    }

    @Test
    void aBeatenManStandsStillForAMoment() {
        Scene scene = dribbledScene();
        scene.defender.headTo(0, 0, 5);

        scene.takeOns.holdBeaten(scene.agents);

        assertThat(scene.defender.targetX()).isEqualTo(scene.defender.x());
        assertThat(scene.defender.targetSpeed()).isZero();
    }

    @Test
    void aBeatenManGetsBackIntoPlay() {
        Scene scene = dribbledScene();
        TakeOnConfig.Timing timing = scene.config.takeOn().timing();
        boolean beatenAtFirst = scene.defender.isBeaten();

        for (int step = 0; step < timing.beatenSteps() + timing.beatenSpreadSteps(); step++) {
            scene.agents.recoverTheBeaten();
        }

        assertThat(beatenAtFirst).isTrue();
        assertThat(scene.defender.isBeaten()).isFalse();
    }

    @Test
    void aCarrierWhoIsOnlyContainedIsNotDraggedIntoADuel() {
        Scene scene = new Scene(1, 6);

        for (int step = 0; step < 100; step++) {
            scene.takeOns.engage(scene.agents, scene.carrier, step);

            assertThat(scene.takeOns.resolve(scene.carrier, step)).isEmpty();
            assertThat(scene.takeOns.urgeOf(scene.carrier, step)).isEqualTo(CarrierIntent.Urge.FREE);
        }
    }

    @Test
    void onlyTheExitOfOneOfTheTwoMenInvolvedCallsOffTheDribble() {
        Scene scene = new Scene(1, 2.5);
        PitchAgents.Agent bystander = scene.add(MatchSide.AWAY, 20, 10);
        int step = scene.startAnAttempt();
        PlayerExchange exchange = scene.exchange();

        exchange.withdraw(scene.agents, bystander);
        CarrierIntent.Urge afterTheBystanderLeft = scene.takeOns.urgeOf(scene.carrier, step);
        exchange.withdraw(scene.agents, scene.defender);
        CarrierIntent.Urge afterTheDefenderLeft = scene.takeOns.urgeOf(scene.carrier, step);

        assertThat(afterTheBystanderLeft).isEqualTo(CarrierIntent.Urge.LOCKED);
        assertThat(afterTheDefenderLeft).isEqualTo(CarrierIntent.Urge.FREE);
    }

    private static Scene dribbledScene() {
        for (long seed = 1; seed <= SEEDS; seed++) {
            Scene scene = new Scene(seed, 2.5);
            if (scene.playUntilSettled().result() != TakeOnResolver.Result.BALL_WON) {
                return scene;
            }
        }
        throw new AssertionError("no seed let the carrier beat his man");
    }

    private static final class Scene {

        private final AgentEngineConfig config = AgentEngineConfig.defaults();
        private final PitchAgents agents = new PitchAgents();
        private final AbilitySheet abilities = new AbilitySheet();
        private final PitchAgents.Agent carrier;
        private final PitchAgents.Agent defender;
        private final TakeOnResolver takeOns;
        private final PitchGeometry geometry = new PitchGeometry(105, 68);
        private final DecisionContext context;
        private final ProximityRanking ranking;
        private final PlayerMotion motion;
        private int step;

        private Scene(long seed, double gap) {
            MatchRandom random = new MatchRandom(seed);
            PitchReader reader = new PitchReader(geometry, config.decision());
            context = new DecisionContext(geometry, reader, abilities, random,
                    TestPlans.balanced());
            ranking = new ProximityRanking(random, config.movement().tieToleranceMetres());
            motion = new PlayerMotion(config.movement(), geometry, 0.1);
            TakeOnConfig takingOn = alwaysTakingOn();
            takeOns = new TakeOnResolver(takingOn, context, ranking, motion);
            carrier = add(MatchSide.HOME, 60, 34);
            defender = add(MatchSide.AWAY, 60 + gap, 34);
        }

        private static TakeOnConfig alwaysTakingOn() {
            TakeOnConfig defaults = TakeOnConfig.defaults();
            TakeOnConfig.Appetite appetite = new TakeOnConfig.Appetite(1, 0, 0, 0, 105, 1, 1, 34, 1, 4, 8, 1);
            return new TakeOnConfig(defaults.trigger(), defaults.timing(), defaults.run(), defaults.odds(), appetite);
        }

        private PitchAgents.Agent add(MatchSide side, double x, double y) {
            String name = "p" + agents.all().size();
            PlayerAttributes attributes = TestTeams.uniform(65);
            Player player = TestTeams.player(name, Role.MIDFIELDER, attributes);
            PitchAgents.Agent agent = agents.add(player, side, Role.MIDFIELDER, x, y);
            EffectiveAbilities effective = new EffectiveAbilities(attributes, 1);
            abilities.enter(agent, effective);
            return agent;
        }

        private int startAnAttempt() {
            int start = config.takeOn().trigger().protectionSteps();
            for (step = 0; step <= start; step++) {
                takeOns.engage(agents, carrier, step);
            }
            return start;
        }

        private PlayerExchange exchange() {
            TransitionTimer transitions = new TransitionTimer(config.defence().transition(), 0.1,
                    TestPlans.balanced());
            BallInPlay ball = new BallInPlay(transitions, config.ball().flight(), 0.1);
            RestartTakerPicker takers = new RestartTakerPicker(geometry, ranking, abilities);
            RestartPlacer placer = new RestartPlacer(geometry, config.restart(), ranking, motion,
                    new BackLineRule(geometry, config.block(), TestPlans.balanced()), new OffsideLine(geometry));
            PhaseTracker phases = new PhaseTracker(transitions);
            ChoreographyPicker choreographies = new SeededChoreographyPicker(geometry,
                    config.restart().celebration(), 0.1, new MatchRandom(1));
            CelebrationDirector celebrations = new CelebrationDirector(choreographies, config.restart(), motion,
                    0.1);
            RestartRunner.Staff staff = new RestartRunner.Staff(takers, placer, celebrations);
            RestartRunner restarts = new RestartRunner(geometry, config.restart(), staff, ball, phases);
            ShotTaker shots = new ShotTaker(config.chance(), EngineConfig.defaults().shot(), context);
            CarrierDecider.Finishing finishing = new CarrierDecider.Finishing(shots, config.chance().shooting());
            CarrierDecider decider = new CarrierDecider(config.decision(), config.carry(), context, finishing,
                    motion, transitions);
            return new PlayerExchange(ball, restarts, takeOns, decider, geometry);
        }

        private TakeOnResolver.Outcome playUntilSettled() {
            int start = config.takeOn().trigger().protectionSteps();
            int limit = start + config.takeOn().timing().attemptSteps();
            for (step = 0; step <= limit; step++) {
                takeOns.engage(agents, carrier, step);
                Optional<TakeOnResolver.Outcome> outcome = takeOns.resolve(carrier, step);
                if (outcome.isPresent()) {
                    return outcome.get();
                }
                CarrierIntent.Urge expected = step < start ? CarrierIntent.Urge.FREE : CarrierIntent.Urge.LOCKED;
                assertThat(takeOns.urgeOf(carrier, step)).isEqualTo(expected);
            }
            throw new AssertionError("the attempt was still open after " + limit + " steps");
        }
    }
}

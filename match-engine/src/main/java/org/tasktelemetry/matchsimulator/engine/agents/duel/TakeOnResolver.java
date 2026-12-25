package org.tasktelemetry.matchsimulator.engine.agents.duel;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.ability.EffectiveAbilities;
import org.tasktelemetry.matchsimulator.engine.agents.decision.DecisionContext;
import org.tasktelemetry.matchsimulator.engine.agents.movement.PlayerMotion;
import org.tasktelemetry.matchsimulator.engine.agents.movement.ProximityRanking;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.config.agents.TakeOnConfig;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;

public final class TakeOnResolver {

    public enum Result {
        BALL_WON,
        BEATEN,
        HELD_OFF
    }

    public record Outcome(PitchAgents.Agent defender, Result result) {
    }

    private final TakeOnConfig config;
    private final DecisionContext context;
    private final ProximityRanking ranking;
    private final PlayerMotion motion;
    private final IntentChooser chooser;
    private final SkillCurve takeOnCurve;
    private final SkillCurve shieldCurve;
    private PitchAgents.Agent holder;
    private CarrierIntent intent;
    private int heldSince;
    private int quietUntil;
    private int pressedSteps;

    public TakeOnResolver(TakeOnConfig config, DecisionContext context, ProximityRanking ranking,
            PlayerMotion motion) {
        this.config = Objects.requireNonNull(config, "take-on configuration must not be null");
        this.context = Objects.requireNonNull(context, "decision context must not be null");
        this.ranking = Objects.requireNonNull(ranking, "proximity ranking must not be null");
        this.motion = Objects.requireNonNull(motion, "player motion must not be null");
        this.chooser = new IntentChooser(config.appetite(), context);
        TakeOnConfig.Odds odds = config.odds();
        this.takeOnCurve = new SkillCurve(odds.steepness(), odds.floor(), odds.ceiling());
        this.shieldCurve = new SkillCurve(odds.steepness(), odds.shieldFloor(), odds.shieldCeiling());
    }

    public void engage(PitchAgents agents, PitchAgents.Agent carrier, int step) {
        if (carrier != holder) {
            takeOver(carrier, step);
        }
        closeFinishedBreakAway(step);
        if (intent == null && mayBeChallenged(carrier, step)) {
            startIfChallenged(agents, carrier, step);
        }
        if (intent != null) {
            direct();
        }
    }

    public void forget() {
        holder = null;
        intent = null;
    }

    public boolean involves(PitchAgents.Agent player) {
        return player == holder || intent != null && player == intent.defender();
    }

    public void holdBeaten(PitchAgents agents) {
        for (PitchAgents.Agent agent : agents.all()) {
            if (agent.isBeaten()) {
                agent.headTo(agent.x(), agent.y(), 0);
            }
        }
    }

    public CarrierIntent.Urge urgeOf(PitchAgents.Agent carrier, int step) {
        if (intent == null || intent.carrier() != carrier) {
            return CarrierIntent.Urge.FREE;
        }
        return intent.urgeAt(step);
    }

    public Optional<Outcome> resolve(PitchAgents.Agent carrier, int step) {
        if (intent == null || intent.carrier() != carrier) {
            return Optional.empty();
        }
        return switch (intent.plan()) {
            case TAKE_ON -> settleTakeOn(step);
            case SHIELD, RELEASE -> challengeTheHeldBall();
            case BREAK_AWAY -> Optional.empty();
        };
    }

    private void takeOver(PitchAgents.Agent carrier, int step) {
        holder = carrier;
        intent = null;
        heldSince = step;
        quietUntil = step;
        pressedSteps = 0;
    }

    private void closeFinishedBreakAway(int step) {
        if (intent != null && intent.plan() == CarrierIntent.Plan.BREAK_AWAY && intent.isExpiredAt(step)) {
            intent = null;
        }
    }

    private boolean mayBeChallenged(PitchAgents.Agent carrier, int step) {
        boolean protectedStill = step < heldSince + config.trigger().protectionSteps();
        return !carrier.isGoalkeeper() && !protectedStill && step >= quietUntil;
    }

    private void startIfChallenged(PitchAgents agents, PitchAgents.Agent carrier, int step) {
        Optional<PitchAgents.Agent> blocker = blockerOf(agents, carrier);
        if (blocker.isPresent()) {
            faceUp(agents, carrier, blocker.get(), step);
            return;
        }
        releaseIfPressedTooLong(agents, carrier, step);
    }

    private Optional<PitchAgents.Agent> blockerOf(PitchAgents agents, PitchAgents.Agent carrier) {
        List<PitchAgents.Agent> opponents = opponentsOf(agents, carrier);
        return ranking.closest(opponents, candidate -> blockerCost(candidate, carrier));
    }

    private void faceUp(PitchAgents agents, PitchAgents.Agent carrier, PitchAgents.Agent defender, int step) {
        double chance = chanceOfBeating(carrier, defender);
        CarrierIntent.Plan plan = chooser.choose(agents, carrier, defender, chance);
        start(plan, carrier, defender, step);
    }

    private void releaseIfPressedTooLong(PitchAgents agents, PitchAgents.Agent carrier, int step) {
        List<PitchAgents.Agent> opponents = opponentsOf(agents, carrier);
        Optional<PitchAgents.Agent> presser = ranking.closest(opponents, candidate -> pressureCost(candidate, carrier,
                config.trigger().pressedDistance()));
        pressedSteps = presser.isPresent() ? pressedSteps + 1 : 0;
        if (presser.isPresent() && pressedSteps >= config.trigger().pressedSteps()) {
            start(CarrierIntent.Plan.RELEASE, carrier, presser.get(), step);
        }
    }

    private List<PitchAgents.Agent> opponentsOf(PitchAgents agents, PitchAgents.Agent carrier) {
        MatchSide defending = carrier.side().opposite();
        return agents.onSide(defending);
    }

    private double blockerCost(PitchAgents.Agent candidate, PitchAgents.Agent carrier) {
        PitchGeometry geometry = context.geometry();
        double candidateDepth = geometry.depthOf(carrier.side(), candidate.x());
        boolean ahead = candidateDepth > geometry.depthOf(carrier.side(), carrier.x());
        if (!ahead) {
            return Double.POSITIVE_INFINITY;
        }
        return pressureCost(candidate, carrier, config.trigger().engageDistance());
    }

    private double pressureCost(PitchAgents.Agent candidate, PitchAgents.Agent carrier, double reach) {
        if (candidate.isGoalkeeper() || candidate.isBeaten()) {
            return Double.POSITIVE_INFINITY;
        }
        double distance = PitchGeometry.distance(candidate.x(), candidate.y(), carrier.x(), carrier.y());
        return distance <= reach ? distance : Double.POSITIVE_INFINITY;
    }

    private void start(CarrierIntent.Plan plan, PitchAgents.Agent carrier, PitchAgents.Agent defender, int step) {
        int side = passingSide(carrier, defender);
        int deadline = step + durationOf(plan);
        intent = new CarrierIntent(plan, carrier, defender, side, deadline, false);
        pressedSteps = 0;
    }

    private int durationOf(CarrierIntent.Plan plan) {
        TakeOnConfig.Timing timing = config.timing();
        return switch (plan) {
            case TAKE_ON -> timing.attemptSteps();
            case SHIELD -> context.random().nextIntInclusive(timing.shieldSteps(),
                    timing.shieldSteps() + timing.shieldSpreadSteps());
            case RELEASE -> context.random().nextIntInclusive(timing.releaseSteps(),
                    timing.releaseSteps() + timing.releaseSpreadSteps());
            case BREAK_AWAY -> timing.breakAwaySteps();
        };
    }

    private int passingSide(PitchAgents.Agent carrier, PitchAgents.Agent defender) {
        int side = preferredSide(carrier, defender);
        double exit = defender.y() + side * config.run().exitOffset();
        double margin = config.run().edgeMargin();
        boolean offThePitch = exit < margin || exit > context.geometry().width() - margin;
        return offThePitch ? -side : side;
    }

    private int preferredSide(PitchAgents.Agent carrier, PitchAgents.Agent defender) {
        double deadZone = config.run().sideDeadZone();
        double offset = carrier.y() - defender.y();
        if (Math.abs(offset) >= deadZone) {
            return offset > 0 ? 1 : -1;
        }
        if (Math.abs(carrier.velocityY()) >= deadZone) {
            return carrier.velocityY() > 0 ? 1 : -1;
        }
        return context.random().nextIntInclusive(0, 1) == 0 ? -1 : 1;
    }

    private void direct() {
        TakeOnConfig.Run run = config.run();
        PitchAgents.Agent carrier = intent.carrier();
        switch (intent.plan()) {
            case TAKE_ON -> {
                double speed = motion.topSpeed(carrier) * run.takeOnSpeedShare();
                runPast(run.passingDepth(), run.passingOffset(), speed);
                closeDown();
            }
            case BREAK_AWAY -> {
                double speed = motion.topSpeed(carrier);
                runPast(run.exitDepth(), run.exitOffset(), speed);
            }
            case SHIELD -> carrier.headTo(carrier.x(), carrier.y(), 0);
            case RELEASE -> {
            }
        }
    }

    private void runPast(double depth, double offset, double speed) {
        PitchGeometry geometry = context.geometry();
        PitchAgents.Agent carrier = intent.carrier();
        PitchAgents.Agent defender = intent.defender();
        double margin = config.run().edgeMargin();
        double x = defender.x() + geometry.forward(carrier.side(), depth);
        double y = defender.y() + intent.side() * offset;
        double insideX = PitchGeometry.clamp(x, margin, geometry.length() - margin);
        double insideY = PitchGeometry.clamp(y, margin, geometry.width() - margin);
        carrier.sprint();
        carrier.headTo(insideX, insideY, speed);
    }

    private void closeDown() {
        PitchAgents.Agent carrier = intent.carrier();
        PitchAgents.Agent defender = intent.defender();
        defender.actOnBall();
        defender.sprint();
        defender.headTo(carrier.x(), carrier.y(), config.run().challengeSpeed());
    }

    private Optional<Outcome> settleTakeOn(int step) {
        if (!intent.isExpiredAt(step) && !isInContact()) {
            return Optional.empty();
        }
        PitchAgents.Agent defender = intent.defender();
        double chance = chanceOfBeating(intent.carrier(), defender);
        if (!context.random().occurs(chance)) {
            Outcome lost = winTheBall();
            return Optional.of(lost);
        }
        leaveBehind(defender, step);
        Outcome beaten = new Outcome(defender, Result.BEATEN);
        return Optional.of(beaten);
    }

    private Optional<Outcome> challengeTheHeldBall() {
        if (intent.challenged() || !isInContact() || intent.defender().isBeaten()) {
            return Optional.empty();
        }
        EffectiveAbilities defender = context.abilities().of(intent.defender());
        EffectiveAbilities carrier = context.abilities().of(intent.carrier());
        double advantage = defender.tackling() - carrier.dribbling();
        double chance = shieldCurve.probability(advantage);
        PitchAgents.Agent challenger = intent.defender();
        intent = intent.afterTheChallenge();
        if (!context.random().occurs(chance)) {
            Outcome heldOff = new Outcome(challenger, Result.HELD_OFF);
            return Optional.of(heldOff);
        }
        Outcome lost = winTheBall();
        return Optional.of(lost);
    }

    private Outcome winTheBall() {
        Outcome won = new Outcome(intent.defender(), Result.BALL_WON);
        intent = null;
        return won;
    }

    private void leaveBehind(PitchAgents.Agent defender, int step) {
        TakeOnConfig.Timing timing = config.timing();
        int stunned = context.random().nextIntInclusive(timing.beatenSteps(),
                timing.beatenSteps() + timing.beatenSpreadSteps());
        defender.fallBehind(stunned);
        defender.moveTo(defender.x(), defender.y(), 0, 0);
        defender.headTo(defender.x(), defender.y(), 0);
        intent = intent.breakingAway(step + timing.breakAwaySteps());
        quietUntil = step + config.trigger().quietSteps();
    }

    private boolean isInContact() {
        PitchAgents.Agent carrier = intent.carrier();
        PitchAgents.Agent defender = intent.defender();
        double gap = PitchGeometry.distance(carrier.x(), carrier.y(), defender.x(), defender.y());
        return gap <= config.run().contactDistance();
    }

    private double chanceOfBeating(PitchAgents.Agent carrier, PitchAgents.Agent defender) {
        TakeOnConfig.Odds odds = config.odds();
        EffectiveAbilities dribbler = context.abilities().of(carrier);
        EffectiveAbilities marker = context.abilities().of(defender);
        double dribblerPace = carrier.pace() / PlayerAttributes.MAX_VALUE;
        double markerPace = defender.pace() / PlayerAttributes.MAX_VALUE;
        double attack = dribbler.dribbling() * odds.dribblingWeight() + dribblerPace * (1 - odds.dribblingWeight());
        double paceWeight = 1 - odds.tacklingWeight() - odds.positioningWeight();
        double resistance = marker.tackling() * odds.tacklingWeight()
                + marker.positioning() * odds.positioningWeight() + markerPace * paceWeight;
        return takeOnCurve.probability(attack - resistance + odds.attackerEdge());
    }
}

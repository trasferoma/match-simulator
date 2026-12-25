package org.tasktelemetry.matchsimulator.engine.agents.decision;

import java.util.List;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.duel.CarrierCourse;
import org.tasktelemetry.matchsimulator.engine.agents.duel.CarrierIntent;
import org.tasktelemetry.matchsimulator.engine.agents.movement.PlayerMotion;
import org.tasktelemetry.matchsimulator.engine.agents.movement.TransitionTimer;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.agents.shot.ShotTaker;
import org.tasktelemetry.matchsimulator.engine.config.agents.CarryConfig;
import org.tasktelemetry.matchsimulator.engine.config.agents.ChanceConfig;
import org.tasktelemetry.matchsimulator.engine.config.agents.DecisionConfig;
import org.tasktelemetry.matchsimulator.engine.event.ShotKind;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;

public final class CarrierDecider {

    public sealed interface Choice {

        record Pass(PassOption option) implements Choice {
        }

        record Shoot() implements Choice {
        }
    }

    public record Finishing(ShotTaker taker, ChanceConfig.Shooting config) {
    }

    private static final CarryConfig.Heading STANDING = new CarryConfig.Heading(0, 0);

    private final DecisionConfig config;
    private final CarryConfig carry;
    private final CarrierCourse course;
    private final DecisionContext context;
    private final PassOptionFinder passes;
    private final Finishing finishing;
    private final PlayerMotion motion;
    private final TransitionTimer transitions;
    private PitchAgents.Agent holder;
    private CarryConfig.Heading heading;
    private int decideAt;
    private int settledAt;

    public CarrierDecider(DecisionConfig config, CarryConfig carry, DecisionContext context, Finishing finishing,
            PlayerMotion motion, TransitionTimer transitions) {
        this.config = config;
        this.carry = carry;
        this.course = new CarrierCourse(carry.course(), context.random());
        this.context = context;
        this.finishing = finishing;
        this.motion = motion;
        this.transitions = transitions;
        this.passes = new PassOptionFinder(config, context);
    }

    public void forgetCarrier() {
        holder = null;
    }

    public void startAfresh() {
        heading = carry.steering().headings().getFirst();
        course.reset();
    }

    public void steer(PitchAgents agents, PitchAgents.Agent carrier, int step) {
        if (carrier != holder) {
            takeOver(carrier, step);
        }
        PitchGeometry geometry = context.geometry();
        double lookahead = lookaheadOf(carrier);
        double x = carrier.x() + geometry.forward(carrier.side(), heading.forward() * lookahead);
        double y = carrier.y() + heading.sideways() * lookahead;
        double margin = carry.steering().edgeMargin();
        double speed = motion.topSpeed(carrier) * carry.steering().speedShare();
        double insideX = PitchGeometry.clamp(x, margin, geometry.length() - margin);
        double insideY = PitchGeometry.clamp(y, margin, geometry.width() - margin);
        if (maySetOff(agents, carrier, insideX, insideY, step)) {
            carrier.headTo(insideX, insideY, speed);
        } else {
            carrier.headTo(carrier.x(), carrier.y(), 0);
        }
    }

    private boolean maySetOff(PitchAgents agents, PitchAgents.Agent carrier, double x, double y, int step) {
        if (carrier.isGoalkeeper()) {
            return true;
        }
        double opponent = context.reader().spaceAt(agents, carrier.side(), carrier.x(), carrier.y());
        return course.follow(x - carrier.x(), y - carrier.y(), opponent, step);
    }

    public Optional<Choice> decide(PitchAgents agents, PitchAgents.Agent carrier, PlayPhase phase, int step,
            CarrierIntent.Urge urge) {
        if (urge == CarrierIntent.Urge.LOCKED) {
            return Optional.empty();
        }
        if (urge == CarrierIntent.Urge.RELEASE || course.isReleaseDue(step)) {
            Choice release = releaseNow(agents, carrier, phase);
            return Optional.of(release);
        }
        if (step < decideAt) {
            return Optional.empty();
        }
        scheduleNext(step);
        if (urge == CarrierIntent.Urge.SHOOT_ONLY || course.isCommitted()) {
            return shotIfWorthIt(agents, carrier, phase);
        }
        return weigh(agents, carrier, phase, step);
    }

    public PassOption restartPass(PitchAgents agents, PitchAgents.Agent taker) {
        return passes.best(agents, taker, false)
                .orElseGet(() -> passes.nearestDelivery(agents, taker));
    }

    public PassOption throwInPass(PitchAgents agents, PitchAgents.Agent taker,
            List<PitchAgents.Agent> comingShort) {
        return passes.throwInDelivery(agents, taker, comingShort);
    }

    public PassOption cornerPass(PitchAgents agents, PitchAgents.Agent taker) {
        return passes.cornerDelivery(agents, taker);
    }

    private Choice releaseNow(PitchAgents agents, PitchAgents.Agent carrier, PlayPhase phase) {
        PassOption option = bestDelivery(agents, carrier)
                .orElseGet(() -> passes.nearestDelivery(agents, carrier));
        if (beatsWithAShot(agents, carrier, phase, option.value())) {
            return new Choice.Shoot();
        }
        return new Choice.Pass(option);
    }

    private Optional<Choice> shotIfWorthIt(PitchAgents agents, PitchAgents.Agent carrier, PlayPhase phase) {
        double keeping = scoreOf(agents, carrier, STANDING);
        if (beatsWithAShot(agents, carrier, phase, keeping)) {
            Choice shot = new Choice.Shoot();
            return Optional.of(shot);
        }
        return Optional.empty();
    }

    private Optional<Choice> weigh(PitchAgents agents, PitchAgents.Agent carrier, PlayPhase phase, int step) {
        double headingScore = chooseHeading(agents, carrier);
        double keepScore = course.isHolding() ? scoreOf(agents, carrier, STANDING) : headingScore;
        double attackedDistance = carry.course().attackedDistance();
        boolean attacked = context.reader().isPressed(agents, carrier, attackedDistance);
        boolean mustCarry = !attacked && step < settledAt;
        double bar = attacked ? keepScore : keepScore + carry.keeping().calmPassMargin();
        Optional<PassOption> pass = bestDelivery(agents, carrier)
                .filter(option -> !mustCarry && option.value() > bar);
        double rival = pass.map(PassOption::value)
                .orElse(keepScore);
        if (beatsWithAShot(agents, carrier, phase, rival)) {
            Choice shot = new Choice.Shoot();
            return Optional.of(shot);
        }
        return pass.map(Choice.Pass::new);
    }

    private void takeOver(PitchAgents.Agent carrier, int step) {
        holder = carrier;
        heading = carry.steering().headings().getFirst();
        course.begin(carrier.velocityX(), carrier.velocityY());
        DecisionConfig.Timing timing = config.timing();
        settledAt = step + context.random().nextIntInclusive(timing.settleSteps(),
                timing.settleSteps() + timing.settleSpreadSteps());
        decideAt = step + timing.decisionSteps();
    }

    private void scheduleNext(int step) {
        DecisionConfig.Timing timing = config.timing();
        decideAt = step + context.random().nextIntInclusive(timing.decisionSteps(),
                timing.decisionSteps() + timing.decisionSpreadSteps());
    }

    private double lookaheadOf(PitchAgents.Agent carrier) {
        CarryConfig.Steering steering = carry.steering();
        return carrier.isGoalkeeper() ? steering.keeperLookahead() : steering.lookahead();
    }

    private double chooseHeading(PitchAgents agents, PitchAgents.Agent carrier) {
        double currentScore = scoreOf(agents, carrier, heading);
        double bestScore = currentScore;
        CarryConfig.Heading best = heading;
        for (CarryConfig.Heading candidate : carry.steering().headings()) {
            double score = scoreOf(agents, carrier, candidate);
            if (score > bestScore) {
                bestScore = score;
                best = candidate;
            }
        }
        if (bestScore > currentScore + carry.steering().switchMargin()) {
            heading = best;
            return bestScore;
        }
        return currentScore;
    }

    private double scoreOf(PitchAgents agents, PitchAgents.Agent carrier, CarryConfig.Heading candidate) {
        CarryConfig.Keeping keeping = carry.keeping();
        PitchGeometry geometry = context.geometry();
        double lookahead = lookaheadOf(carrier);
        double x = carrier.x() + geometry.forward(carrier.side(), candidate.forward() * lookahead);
        double y = carrier.y() + candidate.sideways() * lookahead;
        if (x < 0 || x > geometry.length() || y < 0 || y > geometry.width()) {
            return Double.NEGATIVE_INFINITY;
        }
        double room = roomTowards(agents, carrier, x, y);
        double dribbling = context.abilities().of(carrier).dribbling();
        double retention = PitchGeometry.clamp(
                keeping.base() + room / keeping.room() * (keeping.roomGain() + keeping.skillGain() * dribbling),
                keeping.floor(), keeping.ceiling());
        double keep = config.value().keep();
        double gain = context.reader().valueOf(carrier.side(), x, y) + keep;
        MatchSide opponents = carrier.side().opposite();
        double loss = context.reader().valueOf(opponents, x, y) + keep;
        return retention * gain - (1 - retention) * loss + keeping.bias();
    }

    private double roomTowards(PitchAgents agents, PitchAgents.Agent carrier, double x, double y) {
        double ahead = context.reader().spaceAt(agents, carrier.side(), x, y);
        double halfwayX = (carrier.x() + x) / 2;
        double halfwayY = (carrier.y() + y) / 2;
        double halfway = context.reader().spaceAt(agents, carrier.side(), halfwayX, halfwayY);
        return Math.min(ahead, halfway + 1);
    }

    private Optional<PassOption> bestDelivery(PitchAgents agents, PitchAgents.Agent carrier) {
        boolean breaking = transitions.isRunningTheBreak(carrier.side());
        Optional<PassOption> pass = passes.best(agents, carrier, breaking);
        Optional<PassOption> cross = passes.bestCross(agents, carrier);
        boolean crossIsBetter = cross.isPresent()
                && (pass.isEmpty() || cross.get().value() > pass.get().value());
        return crossIsBetter ? cross : pass;
    }

    private boolean beatsWithAShot(PitchAgents agents, PitchAgents.Agent carrier, PlayPhase phase, double rival) {
        PitchGeometry geometry = context.geometry();
        MatchSide opponents = carrier.side().opposite();
        double goalX = geometry.xAtDepth(opponents, 0);
        double goalY = geometry.centreY();
        double distance = PitchGeometry.distance(carrier.x(), carrier.y(), goalX, goalY);
        if (carrier.isGoalkeeper() || distance > finishing.config().range()) {
            return false;
        }
        double chance = finishing.taker().chanceOf(agents, carrier, ShotKind.FOOT, phase);
        if (chance < finishing.config().minimumChance()) {
            return false;
        }
        double noise = context.signedDraw() * config.value().noise();
        return chance * finishing.config().weight() + noise > rival;
    }
}

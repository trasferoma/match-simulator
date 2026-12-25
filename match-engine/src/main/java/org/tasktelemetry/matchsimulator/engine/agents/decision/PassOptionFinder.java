package org.tasktelemetry.matchsimulator.engine.agents.decision;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.ability.EffectiveAbilities;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.GamePlan;
import org.tasktelemetry.matchsimulator.engine.config.agents.DecisionConfig;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public final class PassOptionFinder {

    private final DecisionConfig config;
    private final DecisionContext context;

    public PassOptionFinder(DecisionConfig config, DecisionContext context) {
        this.config = config;
        this.context = context;
    }

    public Optional<PassOption> best(PitchAgents agents, PitchAgents.Agent passer, boolean breaking) {
        PassOption best = null;
        for (PitchAgents.Agent mate : agents.onSide(passer.side())) {
            if (mate != passer) {
                PassOption feet = optionTo(agents, passer, mate, 0, breaking);
                best = better(best, feet);
                if (isThroughBallTarget(mate)) {
                    PassOption through = optionTo(agents, passer, mate, config.passing().throughLead(), breaking);
                    best = better(best, through);
                }
            }
        }
        return Optional.ofNullable(best);
    }

    public Optional<PassOption> bestCross(PitchAgents agents, PitchAgents.Agent crosser) {
        if (!canCrossFrom(crosser)) {
            return Optional.empty();
        }
        PassOption best = null;
        for (PitchAgents.Agent mate : agents.onSide(crosser.side())) {
            if (mate != crosser && isInTheBox(mate)) {
                PassOption cross = crossTo(agents, mate);
                best = better(best, cross);
            }
        }
        return Optional.ofNullable(best);
    }

    public PassOption cornerDelivery(PitchAgents agents, PitchAgents.Agent taker) {
        Optional<PassOption> intoTheBox = bestInTheAir(agents, taker, this::isInTheBox);
        return intoTheBox.or(() -> bestInTheAir(agents, taker, mate -> true))
                .orElseThrow();
    }

    public PassOption throwInDelivery(PitchAgents agents, PitchAgents.Agent taker,
            List<PitchAgents.Agent> comingShort) {
        if (comingShort.isEmpty()) {
            return nearestDelivery(agents, taker);
        }
        PitchAgents.Agent freest = freestOf(agents, comingShort);
        return new PassOption(freest, freest.x(), freest.y(), false, false, 0);
    }

    public PassOption nearestDelivery(PitchAgents agents, PitchAgents.Agent passer) {
        PitchAgents.Agent nearest = null;
        double shortest = Double.POSITIVE_INFINITY;
        for (PitchAgents.Agent mate : agents.onSide(passer.side())) {
            if (mate != passer) {
                double distance = PitchGeometry.distance(passer.x(), passer.y(), mate.x(), mate.y());
                double tieBreak = context.random().nextDouble();
                if (distance + tieBreak < shortest) {
                    shortest = distance + tieBreak;
                    nearest = mate;
                }
            }
        }
        boolean high = shortest >= config.passing().loftedDistance();
        return new PassOption(nearest, nearest.x(), nearest.y(), high, false, 0);
    }

    private Optional<PassOption> bestInTheAir(PitchAgents agents, PitchAgents.Agent taker,
            Predicate<PitchAgents.Agent> isTarget) {
        PassOption best = null;
        for (PitchAgents.Agent mate : agents.onSide(taker.side())) {
            if (isOutfieldMate(taker, mate) && isTarget.test(mate)) {
                double value = context.abilities().of(mate).aerial() + context.random().nextDouble();
                double spot = context.geometry().xAtDepth(taker.side(), config.crossing().cornerDepth());
                double centreY = context.geometry().centreY();
                PassOption delivery = new PassOption(mate, spot, centreY, true, true, value);
                best = better(best, delivery);
            }
        }
        return Optional.ofNullable(best);
    }

    private static boolean isOutfieldMate(PitchAgents.Agent taker, PitchAgents.Agent mate) {
        return mate != taker && !mate.isGoalkeeper();
    }

    private PitchAgents.Agent freestOf(PitchAgents agents, List<PitchAgents.Agent> mates) {
        PitchAgents.Agent freest = null;
        double widest = Double.NEGATIVE_INFINITY;
        for (PitchAgents.Agent mate : mates) {
            double room = context.reader().spaceAt(agents, mate.side(), mate.x(), mate.y());
            double tieBreak = context.random().nextDouble();
            if (room + tieBreak > widest) {
                widest = room + tieBreak;
                freest = mate;
            }
        }
        return freest;
    }

    private static PassOption better(PassOption held, PassOption candidate) {
        if (candidate == null) {
            return held;
        }
        return held == null || candidate.value() > held.value() ? candidate : held;
    }

    private boolean isThroughBallTarget(PitchAgents.Agent mate) {
        double depth = context.geometry().depthOf(mate.side(), mate.x());
        return mate.sector() == Role.FORWARD && depth > config.passing().throughFromDepth();
    }

    private PassOption optionTo(PitchAgents agents, PitchAgents.Agent passer, PitchAgents.Agent mate, double lead,
            boolean breaking) {
        DecisionConfig.Passing passing = config.passing();
        PitchGeometry geometry = context.geometry();
        double leadSeconds = PitchGeometry.distance(passer.x(), passer.y(), mate.x(), mate.y()) / passing.leadSpeed();
        double reachX = mate.x() + mate.velocityX() * leadSeconds + context.geometry().forward(passer.side(), lead);
        double x = PitchGeometry.clamp(reachX, 1, geometry.length() - 1);
        double y = PitchGeometry.clamp(mate.y() + mate.velocityY() * leadSeconds, 1, geometry.width() - 1);
        double distance = PitchGeometry.distance(passer.x(), passer.y(), x, y);
        if (distance < passing.minimumDistance() || distance > passing.maximumDistance()) {
            return null;
        }
        double margin = context.reader().laneMargin(agents, passer, x, y);
        double groundChance = distance >= passing.loftedDistance() ? passing.laneBase()
                : PitchGeometry.clamp(passing.laneBase() + margin / passing.laneScale(), passing.laneFloor(),
                        passing.laneCeiling());
        boolean high = distance >= passing.highMinimumDistance() && groundChance < passing.highSuccess();
        double laneChance = high ? passing.highSuccess() : groundChance;
        double success = successOf(agents, passer, x, y, laneChance);
        double value = valueOf(passer, x, y, success) + forwardness(passer, x, breaking) - penaltyFor(mate, lead)
                + noise(passer);
        return new PassOption(mate, x, y, high, false, value);
    }

    private double successOf(PitchAgents agents, PitchAgents.Agent passer, double x, double y, double laneChance) {
        DecisionConfig.Passing passing = config.passing();
        double space = context.reader().spaceAt(agents, passer.side(), x, y);
        double openness = PitchGeometry.clamp(passing.opennessBase() + space / passing.opennessSpace(), 0, 1);
        double distance = PitchGeometry.distance(passer.x(), passer.y(), x, y);
        double skill = context.abilities().of(passer).passing();
        double risk = 1 - distance / passing.riskDistance() * (passing.risk() - passing.riskSkillGain() * skill);
        return laneChance * openness * risk;
    }

    private double valueOf(PitchAgents.Agent passer, double x, double y, double success) {
        double keep = config.value().keep();
        double gain = context.reader().valueOf(passer.side(), x, y) + keep;
        MatchSide opponents = passer.side().opposite();
        double loss = context.reader().valueOf(opponents, x, y) + keep;
        return success * gain - (1 - success) * loss;
    }

    private double forwardness(PitchAgents.Agent passer, double x, boolean breaking) {
        DecisionConfig.Passing passing = config.passing();
        double metres = context.geometry().depthOf(passer.side(), x)
                - context.geometry().depthOf(passer.side(), passer.x());
        double share = metres / passing.advanceScale();
        double urgency = breaking ? passing.breakForwardWeight() * Math.max(0, share) : 0;
        GamePlan.Verticality verticality = context.plans().planOf(passer.side()).verticality();
        double weight = passing.forwardWeight() + verticality.forwardWeightShift();
        return weight * share + urgency;
    }

    private double penaltyFor(PitchAgents.Agent mate, double lead) {
        double keeper = mate.isGoalkeeper() ? config.passing().keeperPenalty() : 0;
        double through = lead > 0 ? config.passing().throughPenalty() : 0;
        return keeper + through;
    }

    private double noise(PitchAgents.Agent passer) {
        EffectiveAbilities abilities = context.abilities().of(passer);
        double reading = (abilities.passing() + abilities.positioning()) / 2;
        double spread = config.value().noiseBase() - reading;
        return context.signedDraw() * config.value().noise() * spread;
    }

    private boolean canCrossFrom(PitchAgents.Agent crosser) {
        PitchGeometry geometry = context.geometry();
        double depth = geometry.depthOf(crosser.side(), crosser.x());
        double centreY = geometry.centreY();
        double offCentre = Math.abs(crosser.y() - centreY);
        return depth >= config.crossing().fromDepth() && offCentre >= config.crossing().fromWidth();
    }

    private boolean isInTheBox(PitchAgents.Agent mate) {
        PitchGeometry geometry = context.geometry();
        double depth = geometry.depthOf(mate.side(), mate.x());
        double centreY = geometry.centreY();
        double offCentre = Math.abs(mate.y() - centreY);
        return depth > config.crossing().boxDepth() && offCentre < config.crossing().boxHalfWidth();
    }

    private PassOption crossTo(PitchAgents agents, PitchAgents.Agent mate) {
        DecisionConfig.Crossing crossing = config.crossing();
        double space = context.reader().spaceAt(agents, mate.side(), mate.x(), mate.y());
        double marking = 1 + crossing.markerWeight() / (1 + space);
        double aerial = 1 + context.abilities().of(mate).aerial();
        double value = crossing.value() * aerial / (2 * marking) + context.signedDraw() * config.value().noise();
        return new PassOption(mate, mate.x(), mate.y(), true, true, value);
    }
}

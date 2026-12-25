package org.tasktelemetry.matchsimulator.engine.agents.shot;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.ability.EffectiveAbilities;
import org.tasktelemetry.matchsimulator.engine.agents.decision.DecisionContext;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.config.ShotConfig;
import org.tasktelemetry.matchsimulator.engine.config.agents.ChanceConfig;
import org.tasktelemetry.matchsimulator.engine.event.SaveQuality;
import org.tasktelemetry.matchsimulator.engine.event.ShotKind;
import org.tasktelemetry.matchsimulator.engine.event.ShotProfile;
import org.tasktelemetry.matchsimulator.engine.event.ShotQuality;
import org.tasktelemetry.matchsimulator.engine.resolution.shot.ExpectedGoalsModel;
import org.tasktelemetry.matchsimulator.engine.resolution.shot.ShotQualityScale;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;

public final class ShotTaker {

    public record Shot(ShotProfile profile, ShotOutcomeDrawer.Result result, SaveQuality saveQuality,
            PitchAgents.Agent keeper, double targetX, double targetY) {

        public Shot {
            Objects.requireNonNull(profile, "shot profile must not be null");
            Objects.requireNonNull(result, "shot result must not be null");
            Objects.requireNonNull(keeper, "goalkeeper must not be null");
        }
    }

    private final ChanceConfig config;
    private final DecisionContext context;
    private final ChanceModel model;
    private final ShotOutcomeDrawer drawer;
    private final ExpectedGoalsModel keeperCorrection;
    private final ShotQualityScale scale;

    public ShotTaker(ChanceConfig config, ShotConfig rules, DecisionContext context) {
        this.config = config;
        this.context = context;
        this.model = new ChanceModel(config.model(), config.shooting().goalHalfWidth());
        this.drawer = new ShotOutcomeDrawer(rules, context.random());
        this.keeperCorrection = new ExpectedGoalsModel(rules);
        this.scale = new ShotQualityScale(rules);
    }

    public double chanceOf(PitchAgents agents, PitchAgents.Agent shooter, ShotKind kind, PlayPhase phase) {
        PitchGeometry geometry = context.geometry();
        double depthToGoalLine = geometry.length() - geometry.depthOf(shooter.side(), shooter.x());
        double centreY = geometry.centreY();
        double offCentre = Math.abs(shooter.y() - centreY);
        MatchSide defending = shooter.side().opposite();
        double goalX = geometry.xAtDepth(defending, 0);
        int bodies = context.reader().bodiesBetween(agents, shooter, goalX, config.model().blockerGap());
        boolean pressed = context.reader().isPressed(agents, shooter, config.model().pressureRadius());
        double shooting = context.abilities().of(shooter).shooting();
        ChanceModel.Situation situation = new ChanceModel.Situation(depthToGoalLine, offCentre, kind, phase, bodies,
                pressed, shooting);
        return model.expectedGoals(situation);
    }

    public Shot prepare(PitchAgents agents, PitchAgents.Agent shooter, ShotKind kind, PlayPhase phase) {
        double expectedGoals = chanceOf(agents, shooter, kind, phase);
        ShotQuality quality = scale.dangerOf(expectedGoals);
        ShotProfile profile = ShotProfile.ofShot(expectedGoals, kind, quality);
        MatchSide defending = shooter.side().opposite();
        PitchAgents.Agent keeper = agents.keeperOf(defending);
        EffectiveAbilities keeping = context.abilities().of(keeper);
        double probability = keeperCorrection.goalProbability(expectedGoals, keeper.player(), keeping.factor());
        ShotOutcomeDrawer.Result result = drawer.draw(probability);
        return aimed(shooter, keeper, profile, probability, result);
    }

    public Shot preparePenalty(PitchAgents agents, PitchAgents.Agent taker) {
        EffectiveAbilities shooting = context.abilities().of(taker);
        double expectedGoals = keeperCorrection.penaltyExpectedGoals(taker.player(), shooting.factor());
        ShotQuality quality = scale.dangerOf(expectedGoals);
        ShotProfile profile = ShotProfile.ofPenalty(expectedGoals, quality);
        MatchSide defending = taker.side().opposite();
        PitchAgents.Agent keeper = agents.keeperOf(defending);
        EffectiveAbilities keeping = context.abilities().of(keeper);
        double probability = keeperCorrection.goalProbability(expectedGoals, keeper.player(), keeping.factor());
        ShotOutcomeDrawer.Result result = drawer.drawPenalty(probability);
        return aimed(taker, keeper, profile, probability, result);
    }

    private Shot aimed(PitchAgents.Agent shooter, PitchAgents.Agent keeper, ShotProfile profile, double probability,
            ShotOutcomeDrawer.Result result) {
        SaveQuality saveQuality = scale.difficultyOfSaving(probability);
        double targetX = targetX(shooter, result);
        double targetY = targetY(shooter, keeper, result);
        return new Shot(profile, result, saveQuality, keeper, targetX, targetY);
    }

    private double targetX(PitchAgents.Agent shooter, ShotOutcomeDrawer.Result result) {
        PitchGeometry geometry = context.geometry();
        MatchSide defending = shooter.side().opposite();
        double goalX = geometry.xAtDepth(defending, 0);
        double netDepth = geometry.forward(shooter.side(), config.shooting().netDepth());
        return switch (result) {
            case GOAL, OFF_TARGET -> goalX + netDepth;
            case SAVED -> goalX - netDepth;
            case BLOCKED -> shooter.x() + (goalX - shooter.x()) * config.shooting().blockShare();
        };
    }

    private double targetY(PitchAgents.Agent shooter, PitchAgents.Agent keeper, ShotOutcomeDrawer.Result result) {
        double centre = context.geometry().centreY();
        double halfWidth = config.shooting().goalHalfWidth();
        double aim = context.signedDraw() * halfWidth * config.shooting().aimShare();
        return switch (result) {
            case GOAL, SAVED -> centre + aim;
            case OFF_TARGET -> wideOfTheGoal(centre, halfWidth);
            case BLOCKED -> shooter.y() + (keeper.y() - shooter.y()) * config.shooting().blockShare();
        };
    }

    private double wideOfTheGoal(double centre, double halfWidth) {
        double side = context.signedDraw() < 0 ? -1 : 1;
        double beyond = halfWidth + config.shooting().wideMargin()
                + context.random().nextDouble() * config.shooting().wideSpread();
        return centre + side * beyond;
    }
}

package org.tasktelemetry.matchsimulator.engine.agents.rules.celebration;

import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.config.agents.CelebrationConfig;

public record ChoreographyStage(PitchGeometry geometry, CelebrationConfig config, double stepSeconds,
        PitchAgents.Agent scorer) {

    public PitchPoint scorerPosition() {
        return new PitchPoint(scorer.x(), scorer.y());
    }

    public PitchPoint inside(PitchPoint point, double inset) {
        double x = PitchGeometry.clamp(point.x(), inset, geometry.length() - inset);
        double y = PitchGeometry.clamp(point.y(), inset, geometry.width() - inset);
        return new PitchPoint(x, y);
    }
}

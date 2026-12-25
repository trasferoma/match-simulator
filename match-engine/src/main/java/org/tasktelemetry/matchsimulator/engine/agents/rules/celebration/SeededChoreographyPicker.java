package org.tasktelemetry.matchsimulator.engine.agents.rules.celebration;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.config.agents.CelebrationConfig;
import org.tasktelemetry.matchsimulator.engine.state.Score;

public final class SeededChoreographyPicker implements ChoreographyPicker {

    private final PitchGeometry geometry;
    private final CelebrationConfig config;
    private final double stepSeconds;
    private final MatchRandom random;

    public SeededChoreographyPicker(PitchGeometry geometry, CelebrationConfig config, double stepSeconds,
            MatchRandom random) {
        this.geometry = Objects.requireNonNull(geometry, "pitch geometry must not be null");
        this.config = Objects.requireNonNull(config, "celebration configuration must not be null");
        this.stepSeconds = stepSeconds;
        this.random = Objects.requireNonNull(random, "match random must not be null");
    }

    @Override
    public Choreography pick(PitchAgents.Agent scorer, Score score) {
        CelebrationStyle style = styleFor(scorer, score);
        ChoreographyStage stage = new ChoreographyStage(geometry, config, stepSeconds, scorer);
        return style.choreographyOn(stage);
    }

    private CelebrationStyle styleFor(PitchAgents.Agent scorer, Score score) {
        boolean isStillBehind = score.leadOf(scorer.side()) < 0;
        if (isStillBehind) {
            return CelebrationStyle.MIDFIELD_RUN;
        }
        CelebrationStyle[] styles = CelebrationStyle.values();
        int drawn = random.nextIntInclusive(0, styles.length - 1);
        return styles[drawn];
    }
}

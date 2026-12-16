package org.tasktelemetry.matchsimulator.narration.highlights;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.narration.PitchView;
import org.tasktelemetry.matchsimulator.narration.field.PitchScene;
import org.tasktelemetry.matchsimulator.narration.field.SetPiecePreparation;

public sealed interface NarratedSegment {

    record Frame(String line, PitchView view) implements NarratedSegment {

        public Frame {
            Objects.requireNonNull(line, "frame line must not be null");
            Objects.requireNonNull(view, "frame view must not be null");
        }
    }

    record Stop(String fieldLine, PitchView view, List<NarratedLine> lines, boolean containsChance)
            implements NarratedSegment {

        public Stop {
            Objects.requireNonNull(fieldLine, "stop field line must not be null");
            Objects.requireNonNull(view, "stop view must not be null");
            Objects.requireNonNull(lines, "stop lines must not be null");
            if (lines.isEmpty()) {
                throw new IllegalArgumentException("a stop needs at least one line");
            }
            lines = List.copyOf(lines);
        }
    }

    record ReplayStop(String fieldLine, PitchView view, List<NarratedLine> linesBefore, PitchScene openingScene,
            List<ReplayStep> steps, List<NarratedLine> linesAfter) implements NarratedSegment {

        public ReplayStop {
            Objects.requireNonNull(fieldLine, "replay stop field line must not be null");
            Objects.requireNonNull(view, "replay stop view must not be null");
            Objects.requireNonNull(linesBefore, "replay stop lines before must not be null");
            Objects.requireNonNull(openingScene, "replay stop opening scene must not be null");
            Objects.requireNonNull(steps, "replay stop steps must not be null");
            Objects.requireNonNull(linesAfter, "replay stop lines after must not be null");
            if (steps.isEmpty()) {
                throw new IllegalArgumentException("a replay stop needs at least one step");
            }
            linesBefore = List.copyOf(linesBefore);
            steps = List.copyOf(steps);
            linesAfter = List.copyOf(linesAfter);
        }

        public List<NarratedLine> lines() {
            List<NarratedLine> lines = new ArrayList<>(linesBefore);
            steps.forEach(step -> lines.addAll(step.lines()));
            lines.addAll(linesAfter);
            return List.copyOf(lines);
        }
    }

    record ScoreUpdate(String fieldLine, PitchView view) {

        public ScoreUpdate {
            Objects.requireNonNull(fieldLine, "score update field line must not be null");
            Objects.requireNonNull(view, "score update view must not be null");
        }
    }

    record ReplayStep(PitchScene scene, ReplayMovement movement, List<NarratedLine> lines,
            ScoreUpdate closingScoreUpdate, SetPiecePreparation preparation) {

        public ReplayStep {
            Objects.requireNonNull(scene, "replay step scene must not be null");
            Objects.requireNonNull(movement, "replay step movement must not be null");
            Objects.requireNonNull(lines, "replay step lines must not be null");
            lines = List.copyOf(lines);
        }

        public ReplayStep(PitchScene scene, ReplayMovement movement, List<NarratedLine> lines) {
            this(scene, movement, lines, null);
        }

        public ReplayStep(PitchScene scene, ReplayMovement movement, List<NarratedLine> lines,
                ScoreUpdate closingScoreUpdate) {
            this(scene, movement, lines, closingScoreUpdate, null);
        }

        public boolean hasScoreUpdate() {
            return closingScoreUpdate != null;
        }

        public boolean hasPreparation() {
            return preparation != null;
        }

        public boolean isNarrated() {
            return !lines.isEmpty();
        }
    }

    enum ReplayMovement {
        PACED,
        INSTANT
    }
}

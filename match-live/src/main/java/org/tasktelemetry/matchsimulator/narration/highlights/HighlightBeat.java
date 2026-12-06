package org.tasktelemetry.matchsimulator.narration.highlights;

import java.time.Duration;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.narration.PitchView;
import org.tasktelemetry.matchsimulator.narration.field.PitchScene;

public sealed interface HighlightBeat {

    record Show(String fieldLine, PitchView view, String text) implements HighlightBeat {

        private static final String NO_TEXT = "";

        public Show {
            Objects.requireNonNull(fieldLine, "shown field line must not be null");
            Objects.requireNonNull(view, "shown view must not be null");
            Objects.requireNonNull(text, "shown text must not be null");
        }

        public static Show field(String fieldLine, PitchView view) {
            return new Show(fieldLine, view, NO_TEXT);
        }

        public boolean hasText() {
            return !text.isEmpty();
        }
    }

    record Possession(PitchView view, String text) implements HighlightBeat {

        public Possession {
            Objects.requireNonNull(view, "possession view must not be null");
            Objects.requireNonNull(text, "possession text must not be null");
        }
    }

    record Wait(Duration duration) implements HighlightBeat {

        public Wait {
            Objects.requireNonNull(duration, "wait duration must not be null");
            if (duration.isNegative()) {
                throw new IllegalArgumentException("wait duration must not be negative, was " + duration.toMillis());
            }
        }
    }

    record FieldShown(PitchScene scene) implements HighlightBeat {

        public FieldShown {
            Objects.requireNonNull(scene, "shown field scene must not be null");
        }
    }

    record FieldMove(PitchScene scene, Duration duration) implements HighlightBeat {

        public FieldMove {
            Objects.requireNonNull(scene, "field move scene must not be null");
            Objects.requireNonNull(duration, "field move duration must not be null");
            if (duration.isNegative()) {
                throw new IllegalArgumentException(
                        "field move duration must not be negative, was " + duration.toMillis());
            }
        }
    }

    record FieldHidden() implements HighlightBeat {
    }
}

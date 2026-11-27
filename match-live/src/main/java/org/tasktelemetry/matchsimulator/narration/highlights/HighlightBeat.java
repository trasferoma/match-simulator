package org.tasktelemetry.matchsimulator.narration.highlights;

import java.time.Duration;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.narration.PitchView;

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

    record Wait(Duration duration) implements HighlightBeat {

        public Wait {
            Objects.requireNonNull(duration, "wait duration must not be null");
            if (duration.isNegative()) {
                throw new IllegalArgumentException("wait duration must not be negative, was " + duration.toMillis());
            }
        }
    }
}

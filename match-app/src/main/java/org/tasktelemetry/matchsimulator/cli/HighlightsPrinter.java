package org.tasktelemetry.matchsimulator.cli;

import java.io.PrintStream;
import java.time.Duration;
import java.util.List;

import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat;
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfig;
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsListener;
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsPace;
import org.tasktelemetry.matchsimulator.narration.highlights.NarratedLine;
import org.tasktelemetry.matchsimulator.narration.highlights.NarratedSegment;

final class HighlightsPrinter {

    private static final String CARRIAGE_RETURN = "\r";
    private static final String CURSOR_UP = "\u001B[1A";
    private static final String SPACE = " ";
    private static final String MESSAGE_SEPARATOR = SPACE.repeat(2);
    private static final String LINE_SEPARATOR = System.lineSeparator();

    private final PrintStream out;
    private final Pause pause;
    private final HighlightsConfig config;
    private final boolean interactiveTerminal;

    HighlightsPrinter(PrintStream out, Pause pause, HighlightsConfig config, boolean interactiveTerminal) {
        this.out = out;
        this.pause = pause;
        this.config = config;
        this.interactiveTerminal = interactiveTerminal;
    }

    HighlightsListener openSession(boolean forceAnimation) {
        if (interactiveTerminal) {
            AnimatedRows twoRows = new TwoRows();
            return new AnimatedSession(twoRows);
        }
        if (forceAnimation) {
            AnimatedRows singleRow = new SingleRow();
            return new AnimatedSession(singleRow);
        }
        return new StopsOnlySession();
    }

    void pauseAfterLineups(boolean forceAnimation) {
        if (isAnimated(forceAnimation)) {
            waitFor(config.lineupsPause());
        }
    }

    boolean isAnimated(boolean forceAnimation) {
        return interactiveTerminal || forceAnimation;
    }

    private final class AnimatedSession implements HighlightsListener {

        private final AnimatedRows rows;
        private final HighlightsPace pace;

        private AnimatedSession(AnimatedRows rows) {
            this.rows = rows;
            this.pace = new HighlightsPace(config);
        }

        @Override
        public void segmentNarrated(NarratedSegment segment) {
            List<HighlightBeat> beats = pace.beatsOf(segment);
            beats.forEach(this::play);
        }

        @Override
        public void chronicleFinished() {
            rows.finish();
            pace.forgetPendingPause();
        }

        @Override
        public void chroniclePaused() {
            rows.finish();
            pace.forgetPendingPause();
        }

        private void play(HighlightBeat beat) {
            switch (beat) {
                case HighlightBeat.Show show -> rows.show(show.fieldLine(), show.text());
                case HighlightBeat.Possession possession -> {
                }
                case HighlightBeat.Wait wait -> waitFor(wait.duration());
                case HighlightBeat.FieldShown shown -> {
                }
                case HighlightBeat.FieldMove move -> {
                }
                case HighlightBeat.FieldHidden hidden -> {
                }
            }
        }
    }

    private final class StopsOnlySession implements HighlightsListener {

        private boolean stopPrinted;

        @Override
        public void segmentNarrated(NarratedSegment segment) {
            if (segment instanceof NarratedSegment.Stop stop) {
                printStop(stop);
            }
        }

        @Override
        public void chronicleFinished() {
        }

        @Override
        public void chroniclePaused() {
        }

        private void printStop(NarratedSegment.Stop stop) {
            if (stopPrinted) {
                out.println();
            }
            out.println(stop.fieldLine());
            for (NarratedLine line : stop.lines()) {
                out.println(line.text());
            }
            stopPrinted = true;
        }
    }

    private void waitFor(Duration duration) {
        out.flush();
        pause.waitFor(duration);
    }

    private interface AnimatedRows {

        void show(String field, String message);

        void finish();
    }

    private final class TwoRows implements AnimatedRows {

        private int fieldWidth;
        private int messageWidth;
        private boolean drawn;

        @Override
        public void show(String field, String message) {
            String goToFieldRow = drawn ? CARRIAGE_RETURN + CURSOR_UP : CARRIAGE_RETURN;
            String fieldRow = coverResidue(field, fieldWidth);
            String messageRow = coverResidue(message, messageWidth);
            out.print(goToFieldRow + fieldRow + LINE_SEPARATOR + messageRow);
            fieldWidth = field.length();
            messageWidth = message.length();
            drawn = true;
        }

        @Override
        public void finish() {
            if (drawn) {
                out.println();
            }
            forgetWhatWasDrawn();
        }

        private void forgetWhatWasDrawn() {
            fieldWidth = 0;
            messageWidth = 0;
            drawn = false;
        }
    }

    private final class SingleRow implements AnimatedRows {

        private int rowWidth;
        private boolean drawn;

        @Override
        public void show(String field, String message) {
            String row = message.isEmpty() ? field : field + MESSAGE_SEPARATOR + message;
            out.print(CARRIAGE_RETURN + coverResidue(row, rowWidth));
            rowWidth = row.length();
            drawn = true;
        }

        @Override
        public void finish() {
            if (drawn) {
                out.println();
            }
            forgetWhatWasDrawn();
        }

        private void forgetWhatWasDrawn() {
            rowWidth = 0;
            drawn = false;
        }
    }

    private static String coverResidue(String text, int previousWidth) {
        int leftover = Math.max(0, previousWidth - text.length());
        return text + SPACE.repeat(leftover);
    }
}

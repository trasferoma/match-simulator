package org.tasktelemetry.matchsimulator.narration.field;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.narration.ReferenceChronicle;
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat;
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfig;
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfigReader;

class FullMatchDurationTest {

    private static final Duration MINIMUM_DURATION = Duration.ofSeconds(150);
    private static final Duration MAXIMUM_DURATION = Duration.ofSeconds(225);

    private final HighlightsConfig config = new HighlightsConfigReader().readDefault();

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 42})
    void theWholeMatchAnimatesWithinTheAcceptedDuration(long seed) {
        Path homeFile = ReferenceChronicle.homeTeamFile();
        Path awayFile = ReferenceChronicle.awayTeamFile();
        PreparedMatch match = ReferenceChronicle.prepare(homeFile, awayFile);
        BeatCollector collector = new BeatCollector();
        LiveFullMatch wiring = LiveFullMatch.standard(config);
        FullMatchView view = wiring.createView(match, collector);

        wiring.play(match, seed, view);

        Duration animation = animationOf(collector.beats());
        double animationSeconds = animation.toMillis() / 1000.0;
        String report = "FullMatchDuration seed=" + seed + " animationSeconds=" + animationSeconds;
        System.out.println(report);
        assertThat(animation).isBetween(MINIMUM_DURATION, MAXIMUM_DURATION);
    }

    private Duration animationOf(List<HighlightBeat> beats) {
        Duration total = Duration.ZERO;
        for (HighlightBeat beat : beats) {
            total = total.plus(durationOf(beat));
        }
        return total;
    }

    private Duration durationOf(HighlightBeat beat) {
        return switch (beat) {
            case HighlightBeat.FieldMove move -> move.duration();
            case HighlightBeat.Wait wait -> wait.duration();
            default -> Duration.ZERO;
        };
    }

    private static final class BeatCollector implements FullMatchListener {

        private final List<HighlightBeat> beats = new ArrayList<>();

        @Override
        public void beatsReady(List<HighlightBeat> newBeats) {
            beats.addAll(newBeats);
        }

        @Override
        public void matchFinished() {
        }

        @Override
        public void matchPaused() {
        }

        List<HighlightBeat> beats() {
            return beats;
        }
    }
}

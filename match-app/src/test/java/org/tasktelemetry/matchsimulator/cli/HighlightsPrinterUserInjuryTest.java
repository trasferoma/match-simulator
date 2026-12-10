package org.tasktelemetry.matchsimulator.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.narration.BallMark;
import org.tasktelemetry.matchsimulator.narration.MatchSetups;
import org.tasktelemetry.matchsimulator.narration.PitchView;
import org.tasktelemetry.matchsimulator.narration.TeamSetup;
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfig;
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfigReader;
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsListener;
import org.tasktelemetry.matchsimulator.narration.highlights.LinePause;
import org.tasktelemetry.matchsimulator.narration.highlights.NarratedLine;
import org.tasktelemetry.matchsimulator.narration.highlights.NarratedSegment;

class HighlightsPrinterUserInjuryTest {

    private static final String INJURY = "INFORTUNIO. 34' Bianchi si infortuna";
    private static final String SUSPENDED = "34' Partita sospesa";
    private static final TeamSetup SETUP = new TeamSetup(new Deployment(4, 4, 2), PlayStyle.BALANCED);
    private static final PitchView VIEW = new PitchView(2, BallMark.MOVING_RIGHT, Score.goalless(),
            new MatchSetups(SETUP, SETUP), new MatchTime(MatchPeriod.FIRST_HALF, 34 * 60));

    @Test
    void theAnimatedPrinterPausesBeforeShowingSuspensionInTheFinalStop() {
        HighlightsConfig config = new HighlightsConfigReader().readDefault();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(output, false, StandardCharsets.UTF_8);
        List<Duration> pauses = new ArrayList<>();
        List<String> outputAtPauses = new ArrayList<>();
        Pause pause = duration -> {
            pauses.add(duration);
            outputAtPauses.add(output.toString(StandardCharsets.UTF_8));
        };
        HighlightsPrinter printer = new HighlightsPrinter(out, pause, config, true);
        HighlightsListener session = printer.openSession(false);
        NarratedLine injury = new NarratedLine(INJURY, LinePause.EVENT_LINE, "field", VIEW, true);
        NarratedLine suspension = new NarratedLine(SUSPENDED, LinePause.EVENT_LINE, "field", VIEW);
        NarratedSegment stop = new NarratedSegment.Stop("field", VIEW, List.of(injury, suspension), false);

        session.segmentNarrated(stop);
        session.chronicleFinished();

        assertThat(pauses).containsExactly(config.eventLinePause(), config.userInjuryPause());
        assertThat(outputAtPauses.getLast()).contains(INJURY).doesNotContain(SUSPENDED);
        String chronicle = output.toString(StandardCharsets.UTF_8);
        assertThat(chronicle).contains(INJURY, SUSPENDED);
        assertThat(chronicle.indexOf(SUSPENDED)).isGreaterThan(chronicle.indexOf(INJURY));
    }
}

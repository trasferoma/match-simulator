package org.tasktelemetry.matchsimulator.narration.highlights;

import static org.assertj.core.api.Assertions.assertThat;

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

class HighlightsPaceTest {

    private static final Duration FRAME = Duration.ofMillis(11);
    private static final Duration EVENT_LINE = Duration.ofMillis(22);
    private static final Duration CHANCE_LINE = Duration.ofMillis(33);
    private static final Duration AFTER_GOAL = Duration.ofMillis(44);
    private static final Duration RESUME = Duration.ofMillis(55);
    private static final TeamSetup SETUP = new TeamSetup(new Deployment(4, 4, 2), PlayStyle.BALANCED);
    private static final PitchView VIEW = new PitchView(2, BallMark.MOVING_RIGHT, Score.goalless(),
            new MatchSetups(SETUP, SETUP), new MatchTime(MatchPeriod.FIRST_HALF, 600));

    private final HighlightsPace pace = new HighlightsPace(configWithPauses());

    @Test
    void aFrameIsShownWithoutTextAndLeavesTheFramePauseForTheNextSegment() {
        List<HighlightBeat> first = pace.beatsOf(frame("a"));
        List<HighlightBeat> second = pace.beatsOf(frame("b"));

        assertThat(first).containsExactly(show("a", ""));
        assertThat(second).containsExactly(new HighlightBeat.Wait(FRAME), show("b", ""));
    }

    @Test
    void aStopWithAChanceWaitsTheChancePauseBeforeEachLineAndAfterTheGoalLine() {
        NarratedSegment stop = stop("field", true,
                line("shot", LinePause.CHANCE_LINE),
                line("goal", LinePause.GOAL_LINE),
                line("context", LinePause.GOAL_CONTEXT_LINE));

        List<HighlightBeat> beats = pace.beatsOf(stop);

        assertThat(beats).containsExactly(
                show("field", ""),
                new HighlightBeat.Wait(CHANCE_LINE), show("line field", "shot"),
                new HighlightBeat.Wait(CHANCE_LINE), show("line field", "goal"), new HighlightBeat.Wait(AFTER_GOAL),
                new HighlightBeat.Wait(CHANCE_LINE), show("line field", "context"));
    }

    @Test
    void aStopWithoutAChanceWaitsTheEventLinePauseAlsoBeforeTheGoalLines() {
        NarratedSegment stop = stop("field", false,
                line("foul", LinePause.EVENT_LINE),
                line("goal", LinePause.GOAL_LINE),
                line("context", LinePause.GOAL_CONTEXT_LINE));

        List<HighlightBeat> beats = pace.beatsOf(stop);

        assertThat(beats).containsExactly(
                show("field", ""),
                new HighlightBeat.Wait(EVENT_LINE), show("line field", "foul"),
                new HighlightBeat.Wait(EVENT_LINE), show("line field", "goal"), new HighlightBeat.Wait(AFTER_GOAL),
                new HighlightBeat.Wait(EVENT_LINE), show("line field", "context"));
    }

    @Test
    void theResumePauseOfAStopIsWaitedBeforeTheNextSegment() {
        pace.beatsOf(stop("field", false, line("foul", LinePause.EVENT_LINE)));

        List<HighlightBeat> beats = pace.beatsOf(frame("next"));

        assertThat(beats).containsExactly(new HighlightBeat.Wait(RESUME), show("next", ""));
    }

    @Test
    void thePendingPauseIsForgottenAtTheEndOfTheChronicleOrWhenTheBenchPausesIt() {
        pace.beatsOf(frame("last"));

        pace.forgetPendingPause();
        List<HighlightBeat> afterTheBench = pace.beatsOf(frame("resumed"));

        assertThat(afterTheBench).containsExactly(show("resumed", ""));
    }

    @Test
    void theShownBeatsCarryTheViewOfTheSegmentAndOfEachLine() {
        List<HighlightBeat> beats = pace.beatsOf(stop("field", false, line("foul", LinePause.EVENT_LINE)));

        List<PitchView> views = new ArrayList<>();
        for (HighlightBeat beat : beats) {
            if (beat instanceof HighlightBeat.Show shown) {
                views.add(shown.view());
            }
        }
        assertThat(views).containsExactly(VIEW, VIEW);
    }

    @Test
    void aMatchStartsWithoutPendingPause() {
        HighlightsPace otherMatch = new HighlightsPace(configWithPauses());
        pace.beatsOf(frame("a"));

        assertThat(otherMatch.beatsOf(frame("b"))).containsExactly(show("b", ""));
    }

    private static NarratedSegment frame(String line) {
        return new NarratedSegment.Frame(line, VIEW);
    }

    private static NarratedSegment stop(String fieldLine, boolean containsChance, NarratedLine... lines) {
        return new NarratedSegment.Stop(fieldLine, VIEW, List.of(lines), containsChance);
    }

    private static NarratedLine line(String text, LinePause pause) {
        return new NarratedLine(text, pause, "line field", VIEW);
    }

    private static HighlightBeat show(String fieldLine, String text) {
        return new HighlightBeat.Show(fieldLine, VIEW, text);
    }

    private static HighlightsConfig configWithPauses() {
        HighlightsConfig defaults = new HighlightsConfigReader().readDefault();
        return new HighlightsConfig(defaults.treatments(), defaults.alsoStopsInZones(),
                defaults.maxPreparationLines(), defaults.consequenceWindow(), FRAME, EVENT_LINE, CHANCE_LINE,
                AFTER_GOAL, RESUME, Duration.ofMillis(66));
    }
}

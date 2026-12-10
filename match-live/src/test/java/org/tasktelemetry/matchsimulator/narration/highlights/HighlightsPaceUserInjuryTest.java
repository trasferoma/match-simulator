package org.tasktelemetry.matchsimulator.narration.highlights;

import static org.assertj.core.api.Assertions.assertThat;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.OPENING_SETUPS;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.narration.BallMark;
import org.tasktelemetry.matchsimulator.narration.PitchView;
import org.tasktelemetry.matchsimulator.narration.field.FieldPace;
import org.tasktelemetry.matchsimulator.narration.field.PitchPoint;
import org.tasktelemetry.matchsimulator.narration.field.PitchScene;

class HighlightsPaceUserInjuryTest {

    private static final HighlightsConfig CONFIG = new HighlightsConfigReader().readDefault();
    private static final FieldPace FIELD_PACE = new FieldPace(32.0, Duration.ofMillis(250),
            Duration.ofMillis(1500), Duration.ofMillis(101), Duration.ofMillis(102),
            Duration.ofMillis(103), Duration.ofMillis(104));
    private static final PitchView VIEW = new PitchView(2, BallMark.MOVING_RIGHT, Score.goalless(),
            OPENING_SETUPS, new MatchTime(MatchPeriod.FIRST_HALF, 600));
    private static final PitchScene SCENE = new PitchScene(List.of(), new PitchPoint(0.5, 0.5), Optional.empty());
    private static final HighlightBeat FIELD = HighlightBeat.Show.field("field", VIEW);
    private static final HighlightBeat.Wait EVENT = new HighlightBeat.Wait(CONFIG.eventLinePause());
    private static final HighlightBeat.Wait CHANCE = new HighlightBeat.Wait(CONFIG.chanceLinePause());
    private static final HighlightBeat.Wait INJURY = new HighlightBeat.Wait(CONFIG.userInjuryPause());
    private static final HighlightBeat.Wait RESUME = new HighlightBeat.Wait(CONFIG.resumePause());
    private static final HighlightBeat.Wait OPENING = new HighlightBeat.Wait(FIELD_PACE.replayOpeningPause());
    private static final HighlightBeat.Wait STEP = new HighlightBeat.Wait(FIELD_PACE.replayStepPause());
    private static final HighlightBeat.Wait AFTER_CHANCE = new HighlightBeat.Wait(FIELD_PACE.afterChancePause());

    private final HighlightsPace pace = new HighlightsPace(CONFIG);
    private final HighlightsPace replayPace = HighlightsPace.withReplays(CONFIG, FIELD_PACE);

    @Test
    void pauseAfterTheForcedChangeReplacesTheResumePause() {
        NarratedSegment stop = stop(false, injury("injury"), injury("forced change"));
        NarratedSegment frame = new NarratedSegment.Frame("following field", VIEW);

        assertThat(pace.beatsOf(stop)).containsExactly(FIELD, EVENT, show("injury"), EVENT,
                show("forced change"), INJURY);
        assertThat(pace.beatsOf(frame)).containsExactly(HighlightBeat.Show.field("following field", VIEW));
    }

    @Test
    void waitsOnceAfterTheLastRepairAndShowsTheUnrelatedLineImmediatelyAfter() {
        NarratedSegment stop = stop(false, injury("injury"), injury("forced change"), injury("repair"),
                ordinary("stoppage"));

        assertThat(pace.beatsOf(stop)).containsExactly(FIELD, EVENT, show("injury"), EVENT,
                show("forced change"), EVENT, show("repair"), INJURY, show("stoppage"));
    }

    @Test
    void waitsAfterTheRepairEvenWithoutAReplacement() {
        NarratedSegment stop = stop(false, injury("injury"), injury("repair"));

        assertThat(pace.beatsOf(stop)).containsExactly(FIELD, EVENT, show("injury"), EVENT, show("repair"),
                INJURY);
    }

    @Test
    void theExplicitPauseSurvivesAtTheEndOfAMatchSuspendedForAnInjury() {
        NarratedSegment stop = stop(false, injury("injury"), ordinary("suspended"));
        List<HighlightBeat> beats = pace.beatsOf(stop);

        pace.forgetPendingPause();

        assertThat(beats).containsExactly(FIELD, EVENT, show("injury"), INJURY, show("suspended"));
    }

    @Test
    void thePauseBeforeAnInjuryGroupWithinAChanceStaysTheChancePause() {
        NarratedLine shot = new NarratedLine("shot", LinePause.CHANCE_LINE, "field", VIEW);
        NarratedSegment stop = stop(true, shot, chanceInjury("injury"), chanceInjury("forced change"));

        assertThat(pace.beatsOf(stop)).containsExactly(FIELD, CHANCE, show("shot"), CHANCE, show("injury"),
                CHANCE, show("forced change"), INJURY);
    }

    @Test
    void anUnmarkedInjuryKeepsOrdinaryPausesAndResume() {
        NarratedSegment stop = stop(false, ordinary("opponent injury"), ordinary("voluntary change"));

        assertThat(pace.beatsOf(stop)).containsExactly(FIELD, EVENT, show("opponent injury"), EVENT,
                show("voluntary change"));
        assertThat(pace.beatsOf(new NarratedSegment.Frame("field", VIEW))).containsExactly(RESUME, FIELD);
    }

    @Test
    void aGroupAcrossTwoReplayStepsPausesOnceAfterTheChangeInsteadOfItsStepPause() {
        NarratedSegment replay = replay(List.of(),
                List.of(step(chanceInjury("injury")), step(chanceInjury("forced change")), step(ordinary("shot"))),
                List.of());

        List<HighlightBeat> beats = visibleTiming(replayPace.beatsOf(replay));

        assertThat(beats).containsExactly(OPENING, show("injury"), STEP, show("forced change"), INJURY,
                show("shot"), AFTER_CHANCE);
    }

    @Test
    void aGroupAcrossTheReplayBoundariesPausesOnlyAfterItsFinalLine() {
        NarratedSegment replay = replay(List.of(chanceInjury("injury")), List.of(step(chanceInjury("change"))),
                List.of(chanceInjury("repair"), ordinary("stoppage")));

        List<HighlightBeat> beats = visibleTiming(replayPace.beatsOf(replay));

        assertThat(beats).containsExactly(FIELD, CHANCE, show("injury"), OPENING, show("change"), AFTER_CHANCE,
                CHANCE, show("repair"), INJURY, show("stoppage"));
    }

    @Test
    void aReplayEndingOnTheInjuryGroupHasNoResumePause() {
        NarratedSegment replay = replay(List.of(), List.of(step(chanceInjury("injury"))), List.of());
        NarratedSegment frame = new NarratedSegment.Frame("field", VIEW);

        assertThat(visibleTiming(replayPace.beatsOf(replay)))
                .containsExactly(OPENING, show("injury"), INJURY);
        assertThat(replayPace.beatsOf(frame)).containsExactly(FIELD);
    }

    @Test
    void withReplaysSkippedTheSameGroupStillPausesOnlyOnce() {
        NarratedSegment replay = replay(List.of(chanceInjury("injury")), List.of(step(chanceInjury("change"))),
                List.of(chanceInjury("repair"), ordinary("stoppage")));

        assertThat(pace.beatsOf(replay)).containsExactly(FIELD, CHANCE, show("injury"), CHANCE, show("change"),
                CHANCE, show("repair"), INJURY, show("stoppage"));
    }

    private static NarratedSegment stop(boolean containsChance, NarratedLine... lines) {
        return new NarratedSegment.Stop("field", VIEW, List.of(lines), containsChance);
    }

    private static NarratedSegment replay(List<NarratedLine> before, List<NarratedSegment.ReplayStep> steps,
            List<NarratedLine> after) {
        return new NarratedSegment.ReplayStop("field", VIEW, before, SCENE, steps, after);
    }

    private static NarratedSegment.ReplayStep step(NarratedLine line) {
        return new NarratedSegment.ReplayStep(SCENE, NarratedSegment.ReplayMovement.INSTANT, List.of(line));
    }

    private static List<HighlightBeat> visibleTiming(List<HighlightBeat> beats) {
        return beats.stream()
                .filter(beat -> beat instanceof HighlightBeat.Show || beat instanceof HighlightBeat.Wait)
                .toList();
    }

    private static NarratedLine injury(String text) {
        return new NarratedLine(text, LinePause.EVENT_LINE, "field", VIEW, true);
    }

    private static NarratedLine chanceInjury(String text) {
        return new NarratedLine(text, LinePause.CHANCE_LINE, "field", VIEW, true);
    }

    private static NarratedLine ordinary(String text) {
        return new NarratedLine(text, LinePause.EVENT_LINE, "field", VIEW);
    }

    private static HighlightBeat.Show show(String text) {
        return new HighlightBeat.Show("field", VIEW, text);
    }
}

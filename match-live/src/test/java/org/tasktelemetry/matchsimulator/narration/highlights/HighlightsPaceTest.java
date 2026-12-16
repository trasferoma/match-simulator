package org.tasktelemetry.matchsimulator.narration.highlights;

import static org.assertj.core.api.Assertions.assertThat;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.AWAY_DEFENDER;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.AWAY_GOALKEEPER;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.HOME_FORWARD;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.HOME_MIDFIELDER;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.OPENING_SETUPS;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.TEAM_NAMES;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.FatigueBand;
import org.tasktelemetry.matchsimulator.engine.event.FoulSeverity;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.event.SaveQuality;
import org.tasktelemetry.matchsimulator.engine.event.ShotKind;
import org.tasktelemetry.matchsimulator.engine.event.ShotQuality;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.narration.BallMark;
import org.tasktelemetry.matchsimulator.narration.MatchSetups;
import org.tasktelemetry.matchsimulator.narration.NarratedEventFilter;
import org.tasktelemetry.matchsimulator.narration.NarrationEvents;
import org.tasktelemetry.matchsimulator.narration.PitchView;
import org.tasktelemetry.matchsimulator.narration.TeamSetup;
import org.tasktelemetry.matchsimulator.narration.field.FieldPace;
import org.tasktelemetry.matchsimulator.narration.field.PitchPoint;
import org.tasktelemetry.matchsimulator.narration.field.PitchScene;
import org.tasktelemetry.matchsimulator.narration.field.SetPiecePreparation;

class HighlightsPaceTest {

    private static final Duration FRAME = Duration.ofMillis(11);
    private static final Duration EVENT_LINE = Duration.ofMillis(22);
    private static final Duration CHANCE_LINE = Duration.ofMillis(33);
    private static final Duration AFTER_GOAL = Duration.ofMillis(44);
    private static final Duration RESUME = Duration.ofMillis(55);
    private static final Duration MOVE = Duration.ofMillis(101);
    private static final Duration STEP = Duration.ofMillis(102);
    private static final Duration OPENING = Duration.ofMillis(103);
    private static final Duration AFTER_CHANCE = Duration.ofMillis(104);
    private static final Duration SET_PIECE = Duration.ofMillis(105);
    private static final FieldPace FIELD_PACE = new FieldPace(32.0, Duration.ofMillis(250),
            Duration.ofMillis(1500), MOVE, STEP, OPENING, AFTER_CHANCE);
    private static final TeamSetup SETUP = new TeamSetup(new Deployment(4, 4, 2), PlayStyle.BALANCED);
    private static final PitchView VIEW = new PitchView(2, BallMark.MOVING_RIGHT, Score.goalless(),
            new MatchSetups(SETUP, SETUP), new MatchTime(MatchPeriod.FIRST_HALF, 600));
    private static final PitchView VIEW_AFTER_GOAL = new PitchView(2, BallMark.MOVING_RIGHT,
            new Score(1, 0), new MatchSetups(SETUP, SETUP), new MatchTime(MatchPeriod.FIRST_HALF, 600));

    private final HighlightsPace pace = new HighlightsPace(configWithPauses());
    private final HighlightsPace replayPace = HighlightsPace.withReplays(configWithPauses(), FIELD_PACE);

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

    @Test
    void aStateNotToldBetweenTheRecoveryAndThePassIsAZeroMoveWithoutShowNorWaitInsideOneReplay() {
        NarratedSegment replay = replay(List.of(), 0, List.of(
                step(1, NarratedSegment.ReplayMovement.PACED, chanceLine("intercept")),
                step(2, NarratedSegment.ReplayMovement.INSTANT),
                step(3, NarratedSegment.ReplayMovement.PACED, chanceLine("pass")),
                step(4, NarratedSegment.ReplayMovement.PACED, chanceLine("save"))), List.of());

        List<HighlightBeat> beats = replayPace.beatsOf(replay);

        assertThat(beats).containsExactly(
                new HighlightBeat.FieldShown(scene(0)), new HighlightBeat.Wait(OPENING),
                lineShow("intercept"), new HighlightBeat.FieldMove(scene(1), MOVE), new HighlightBeat.Wait(STEP),
                new HighlightBeat.FieldMove(scene(2), Duration.ZERO),
                lineShow("pass"), new HighlightBeat.FieldMove(scene(3), MOVE), new HighlightBeat.Wait(STEP),
                lineShow("save"), new HighlightBeat.FieldMove(scene(4), MOVE), new HighlightBeat.Wait(AFTER_CHANCE),
                new HighlightBeat.FieldHidden());
    }

    @Test
    void twoChancesWithACornerAndACardBetweenThemAreOneReplayWithOneFieldShownAndOneFieldHidden() {
        NarratedSegment replay = replay(List.of(), 0, List.of(
                step(1, NarratedSegment.ReplayMovement.PACED, chanceLine("recovery")),
                step(2, NarratedSegment.ReplayMovement.PACED, chanceLine("cross")),
                step(3, NarratedSegment.ReplayMovement.PACED, chanceLine("save")),
                step(4, NarratedSegment.ReplayMovement.PACED, chanceLine("corner")),
                step(5, NarratedSegment.ReplayMovement.INSTANT, chanceLine("card")),
                step(6, NarratedSegment.ReplayMovement.PACED, chanceLine("header"))), List.of());

        List<HighlightBeat> beats = replayPace.beatsOf(replay);

        assertThat(beats).containsExactly(
                new HighlightBeat.FieldShown(scene(0)), new HighlightBeat.Wait(OPENING),
                lineShow("recovery"), new HighlightBeat.FieldMove(scene(1), MOVE), new HighlightBeat.Wait(STEP),
                lineShow("cross"), new HighlightBeat.FieldMove(scene(2), MOVE), new HighlightBeat.Wait(STEP),
                lineShow("save"), new HighlightBeat.FieldMove(scene(3), MOVE), new HighlightBeat.Wait(STEP),
                lineShow("corner"), new HighlightBeat.FieldMove(scene(4), MOVE), new HighlightBeat.Wait(STEP),
                lineShow("card"), new HighlightBeat.FieldMove(scene(5), Duration.ZERO), new HighlightBeat.Wait(STEP),
                lineShow("header"), new HighlightBeat.FieldMove(scene(6), MOVE), new HighlightBeat.Wait(AFTER_CHANCE),
                new HighlightBeat.FieldHidden());
        assertThat(beats).filteredOn(HighlightBeat.FieldShown.class::isInstance).hasSize(1);
        assertThat(beats).filteredOn(HighlightBeat.FieldHidden.class::isInstance).hasSize(1);
    }

    @Test
    void aKickOffInsideTheReplayMovesWithTheDurationOfTheReplayAndAGoalInsideItWaitsTheAfterGoalPause() {
        NarratedSegment replay = replay(List.of(), 0, List.of(
                step(1, NarratedSegment.ReplayMovement.PACED, line("goal", LinePause.GOAL_LINE),
                        line("context", LinePause.GOAL_CONTEXT_LINE)),
                step(2, NarratedSegment.ReplayMovement.PACED, chanceLine("kick-off")),
                step(3, NarratedSegment.ReplayMovement.PACED, chanceLine("pass")),
                step(4, NarratedSegment.ReplayMovement.PACED, chanceLine("shot"))), List.of());

        List<HighlightBeat> beats = replayPace.beatsOf(replay);

        assertThat(beats).containsExactly(
                new HighlightBeat.FieldShown(scene(0)), new HighlightBeat.Wait(OPENING),
                lineShow("goal"), new HighlightBeat.FieldMove(scene(1), MOVE),
                lineShow("context"), new HighlightBeat.Wait(AFTER_GOAL),
                lineShow("kick-off"), new HighlightBeat.FieldMove(scene(2), MOVE), new HighlightBeat.Wait(STEP),
                lineShow("pass"), new HighlightBeat.FieldMove(scene(3), MOVE), new HighlightBeat.Wait(STEP),
                lineShow("shot"), new HighlightBeat.FieldMove(scene(4), MOVE), new HighlightBeat.Wait(AFTER_CHANCE),
                new HighlightBeat.FieldHidden());
    }

    @Test
    void aGoalAsTheLastShotWaitsTheAfterGoalPauseAfterItsContextLineAndBeforeTheFieldIsHidden() {
        NarratedSegment replay = replay(List.of(), 0, List.of(
                step(1, NarratedSegment.ReplayMovement.PACED, chanceLine("pass")),
                step(2, NarratedSegment.ReplayMovement.PACED, line("goal", LinePause.GOAL_LINE),
                        line("context", LinePause.GOAL_CONTEXT_LINE))), List.of());

        List<HighlightBeat> beats = replayPace.beatsOf(replay);

        assertThat(beats).containsExactly(
                new HighlightBeat.FieldShown(scene(0)), new HighlightBeat.Wait(OPENING),
                lineShow("pass"), new HighlightBeat.FieldMove(scene(1), MOVE), new HighlightBeat.Wait(STEP),
                lineShow("goal"), new HighlightBeat.FieldMove(scene(2), MOVE),
                lineShow("context"), new HighlightBeat.Wait(AFTER_GOAL),
                new HighlightBeat.FieldHidden());
    }

    @Test
    void aGoalStepInAReplayShowsTheNewScoreAfterTheMoveBeforeTheContextLineAndTheAfterGoalPause() {
        NarratedSegment replay = replay(List.of(), 0, List.of(
                step(1, NarratedSegment.ReplayMovement.PACED, chanceLine("pass")),
                goalStep(2, line("goal", LinePause.GOAL_LINE), line("context", LinePause.GOAL_CONTEXT_LINE))),
                List.of());

        List<HighlightBeat> beats = replayPace.beatsOf(replay);

        assertThat(beats).containsExactly(
                new HighlightBeat.FieldShown(scene(0)), new HighlightBeat.Wait(OPENING),
                lineShow("pass"), new HighlightBeat.FieldMove(scene(1), MOVE), new HighlightBeat.Wait(STEP),
                lineShow("goal"), new HighlightBeat.FieldMove(scene(2), MOVE), scoreUpdateShow(),
                lineShow("context"), new HighlightBeat.Wait(AFTER_GOAL),
                new HighlightBeat.FieldHidden());
    }

    @Test
    void aGoalStepInAReplayWithoutContextLineStillShowsTheNewScoreAfterTheMove() {
        NarratedSegment replay = replay(List.of(), 0, List.of(
                goalStep(1, line("goal", LinePause.GOAL_LINE))), List.of());

        List<HighlightBeat> beats = replayPace.beatsOf(replay);

        assertThat(beats).containsExactly(
                new HighlightBeat.FieldShown(scene(0)), new HighlightBeat.Wait(OPENING),
                lineShow("goal"), new HighlightBeat.FieldMove(scene(1), MOVE), scoreUpdateShow(),
                new HighlightBeat.Wait(AFTER_GOAL), new HighlightBeat.FieldHidden());
    }

    @Test
    void aDecisiveSetPieceMovesToItsPreparationAndHoldsItBeforeTheLineOfTheEvent() {
        NarratedSegment replay = replay(List.of(), 0, List.of(
                stepAfterPreparation(1, 50, true, chanceLine("corner")),
                step(2, NarratedSegment.ReplayMovement.PACED, chanceLine("shot"))), List.of());

        List<HighlightBeat> beats = replayPace.beatsOf(replay);

        assertThat(beats).containsExactly(
                new HighlightBeat.FieldShown(scene(0)), new HighlightBeat.Wait(OPENING),
                new HighlightBeat.FieldMove(scene(50), MOVE), new HighlightBeat.Wait(SET_PIECE),
                lineShow("corner"), new HighlightBeat.FieldMove(scene(1), MOVE), new HighlightBeat.Wait(STEP),
                lineShow("shot"), new HighlightBeat.FieldMove(scene(2), MOVE), new HighlightBeat.Wait(AFTER_CHANCE),
                new HighlightBeat.FieldHidden());
    }

    @Test
    void aRoutineSetPieceMovesToItsPreparationWithoutHoldingIt() {
        NarratedSegment replay = replay(List.of(), 0, List.of(
                stepAfterPreparation(1, 50, false, chanceLine("goal kick")),
                step(2, NarratedSegment.ReplayMovement.PACED, chanceLine("shot"))), List.of());

        List<HighlightBeat> beats = replayPace.beatsOf(replay);

        assertThat(beats).containsSubsequence(
                new HighlightBeat.FieldMove(scene(50), MOVE), lineShow("goal kick"),
                new HighlightBeat.FieldMove(scene(1), MOVE));
        assertThat(beats).doesNotContain(new HighlightBeat.Wait(SET_PIECE));
    }

    @Test
    void aSubstitutionInsideTheReplayMovesInstantlyToTheSceneWithWhoComesOn() {
        NarratedSegment replay = replay(List.of(), 0, List.of(
                step(1, NarratedSegment.ReplayMovement.PACED, chanceLine("pass")),
                step(2, NarratedSegment.ReplayMovement.INSTANT, chanceLine("substitution")),
                step(3, NarratedSegment.ReplayMovement.PACED, chanceLine("shot"))), List.of());

        List<HighlightBeat> beats = replayPace.beatsOf(replay);

        assertThat(beats).containsSubsequence(
                lineShow("substitution"), new HighlightBeat.FieldMove(scene(2), Duration.ZERO),
                new HighlightBeat.Wait(STEP));
    }

    @Test
    void theLinesBeforeTheReplayAreToldAsTodayBeforeTheFieldAndTheLinesAfterItAreToldAfterTheFieldIsHidden() {
        NarratedSegment replay = replay(List.of(chanceLine("foul"), chanceLine("card")), 0, List.of(
                step(1, NarratedSegment.ReplayMovement.PACED, chanceLine("recovery")),
                step(2, NarratedSegment.ReplayMovement.PACED, chanceLine("shot"))), List.of(chanceLine("corner")));

        List<HighlightBeat> beats = replayPace.beatsOf(replay);
        List<HighlightBeat> next = replayPace.beatsOf(frame("next"));

        assertThat(beats).containsExactly(
                show("stop field", ""),
                new HighlightBeat.Wait(CHANCE_LINE), lineShow("foul"),
                new HighlightBeat.Wait(CHANCE_LINE), lineShow("card"),
                new HighlightBeat.FieldShown(scene(0)), new HighlightBeat.Wait(OPENING),
                lineShow("recovery"), new HighlightBeat.FieldMove(scene(1), MOVE), new HighlightBeat.Wait(STEP),
                lineShow("shot"), new HighlightBeat.FieldMove(scene(2), MOVE), new HighlightBeat.Wait(AFTER_CHANCE),
                new HighlightBeat.FieldHidden(),
                new HighlightBeat.Wait(CHANCE_LINE), lineShow("corner"));
        assertThat(next).containsExactly(new HighlightBeat.Wait(RESUME), show("next", ""));
    }

    @Test
    void withoutReplaysAReplayStopIsPacedLikeTheStopWithTheSameLinesAndNeverMovesTheField() {
        NarratedSegment replay = replay(List.of(chanceLine("foul")), 0, List.of(
                step(1, NarratedSegment.ReplayMovement.PACED, line("goal", LinePause.GOAL_LINE),
                        line("context", LinePause.GOAL_CONTEXT_LINE)),
                step(2, NarratedSegment.ReplayMovement.INSTANT)), List.of(chanceLine("corner")));
        NarratedSegment equivalentStop = stop("stop field", true, chanceLine("foul"),
                line("goal", LinePause.GOAL_LINE), line("context", LinePause.GOAL_CONTEXT_LINE),
                chanceLine("corner"));
        HighlightsPace otherMatch = new HighlightsPace(configWithPauses());

        List<HighlightBeat> beats = pace.beatsOf(replay);

        assertThat(beats).isEqualTo(otherMatch.beatsOf(equivalentStop));
        assertThat(beats).noneMatch(HighlightBeat.FieldShown.class::isInstance)
                .noneMatch(HighlightBeat.FieldMove.class::isInstance)
                .noneMatch(HighlightBeat.FieldHidden.class::isInstance);
    }

    @Test
    void framesAndStopsWithoutAChanceHaveTheSameBeatsWithAndWithoutReplays() {
        List<NarratedSegment> segments = List.of(frame("a"),
                stop("field", false, line("foul", LinePause.EVENT_LINE), line("goal", LinePause.GOAL_LINE)),
                frame("b"));

        List<HighlightBeat> withReplays = beatsOf(replayPace, segments);
        List<HighlightBeat> withoutReplays = beatsOf(new HighlightsPace(configWithPauses()), segments);

        assertThat(withReplays).isEqualTo(withoutReplays);
    }

    @Test
    void theReplayPaceWithoutAFieldPaceUsesTheDefaultDurations() {
        HighlightsPace defaultPaced = HighlightsPace.withReplays(configWithPauses());
        NarratedSegment replay = replay(List.of(), 0,
                List.of(step(1, NarratedSegment.ReplayMovement.PACED, chanceLine("shot"))), List.of());
        FieldPace defaults = FieldPace.defaults();

        List<HighlightBeat> beats = defaultPaced.beatsOf(replay);

        assertThat(beats).contains(new HighlightBeat.Wait(defaults.replayOpeningPause()),
                new HighlightBeat.FieldMove(scene(1), defaults.replayEventMove()),
                new HighlightBeat.Wait(defaults.afterChancePause()));
    }

    @Test
    void theLinesOfTheReplayOfARealSelectionAreTheLinesOfTheStandardPaceInTheSameOrder() {
        List<MatchEvent> events = matchWithAFoulACardARecoveryAnUntoldStateAndACorner();
        HighlightsConfig config = configWithPauses();
        NarratedEventFilter filter = new NarratedEventFilter();
        HighlightsNarrator narrator = HighlightsNarrator.italian();
        List<HighlightSegment> standardSelection = new HighlightsSelector(config, filter).select(events);
        List<HighlightSegment> replaySelection = HighlightsSelector.withReplays(config, filter).select(events);
        List<NarratedSegment> standardSegments = narrator.narrate(standardSelection, events, TEAM_NAMES,
                OPENING_SETUPS);
        List<NarratedSegment> replaySegments = narrator.narrate(replaySelection, events, TEAM_NAMES, OPENING_SETUPS,
                scenesOf(events));

        List<HighlightBeat> standardBeats = beatsOf(new HighlightsPace(config), standardSegments);
        List<HighlightBeat> replayBeats = beatsOf(HighlightsPace.withReplays(config, FIELD_PACE), replaySegments);

        assertThat(textsOf(standardBeats)).hasSize(6);
        assertThat(textsOf(replayBeats)).containsExactlyElementsOf(textsOf(standardBeats));
        assertThat(replayBeats).filteredOn(HighlightBeat.FieldShown.class::isInstance).hasSize(1);
        assertThat(replayBeats).filteredOn(HighlightBeat.FieldHidden.class::isInstance).hasSize(1);
        int firstFieldShown = indexOfTheFirstFieldShown(replayBeats);
        assertThat(textsOf(replayBeats.subList(0, firstFieldShown))).hasSize(2);
    }

    @Test
    void theLinesBeforeAndAfterTheReplayHaveTheWaitAndTheViewTheyHaveInTheirOriginalStop() {
        List<MatchEvent> events = matchWithAFoulACardARecoveryAnUntoldStateAndACorner();
        HighlightsConfig config = configWithPauses();
        NarratedEventFilter filter = new NarratedEventFilter();
        HighlightsNarrator narrator = HighlightsNarrator.italian();
        List<HighlightSegment> standardSelection = new HighlightsSelector(config, filter).select(events);
        List<HighlightSegment> replaySelection = HighlightsSelector.withReplays(config, filter).select(events);
        List<NarratedSegment> standardSegments = narrator.narrate(standardSelection, events, TEAM_NAMES,
                OPENING_SETUPS);
        List<NarratedSegment> replaySegments = narrator.narrate(replaySelection, events, TEAM_NAMES, OPENING_SETUPS,
                scenesOf(events));

        List<HighlightBeat> standardBeats = beatsOf(new HighlightsPace(config), standardSegments);
        List<HighlightBeat> replayBeats = beatsOf(HighlightsPace.withReplays(config, FIELD_PACE), replaySegments);

        List<HighlightBeat.Show> standardShows = toldShows(standardBeats);
        List<HighlightBeat.Show> replayShows = toldShows(replayBeats);
        assertThat(replayShows).hasSameSizeAs(standardShows);
        List<Integer> linesBeforeAndAfterTheReplay = List.of(0, 1, 5);
        for (int index : linesBeforeAndAfterTheReplay) {
            HighlightBeat.Show inStandard = standardShows.get(index);
            HighlightBeat.Show inReplay = replayShows.get(index);
            assertThat(inReplay.text()).isEqualTo(inStandard.text());
            assertThat(inReplay.view()).isEqualTo(inStandard.view());
            assertThat(inReplay.fieldLine()).isEqualTo(inStandard.fieldLine());
            assertThat(waitBefore(replayBeats, inReplay)).isEqualTo(waitBefore(standardBeats, inStandard));
        }
        assertThat(waitBefore(replayBeats, replayShows.get(0))).isEqualTo(EVENT_LINE);
        assertThat(waitBefore(replayBeats, replayShows.get(5))).isEqualTo(CHANCE_LINE);
    }

    private static List<HighlightBeat.Show> toldShows(List<HighlightBeat> beats) {
        return beats.stream()
                .filter(HighlightBeat.Show.class::isInstance)
                .map(HighlightBeat.Show.class::cast)
                .filter(HighlightBeat.Show::hasText)
                .toList();
    }

    private static Duration waitBefore(List<HighlightBeat> beats, HighlightBeat.Show show) {
        int showIndex = beats.indexOf(show);
        HighlightBeat.Wait waited = (HighlightBeat.Wait) beats.get(showIndex - 1);
        return waited.duration();
    }

    private List<MatchEvent> matchWithAFoulACardARecoveryAnUntoldStateAndACorner() {
        NarrationEvents fixture = new NarrationEvents();
        fixture.add(EventType.FOUL, MatchSide.HOME, ZoneRole.MIDFIELD,
                NarrationEvents.participantsOf(AWAY_DEFENDER, HOME_FORWARD),
                EventDetail.foul(FoulSeverity.LIGHT, false));
        fixture.add(EventType.YELLOW_CARD, MatchSide.AWAY, AWAY_DEFENDER);
        fixture.add(EventType.INTERCEPTION, MatchSide.AWAY, ZoneRole.MIDFIELD,
                NarrationEvents.participantsOf(HOME_MIDFIELDER), EventDetail.none());
        fixture.addTired(MatchSide.HOME, HOME_MIDFIELDER, FatigueBand.TIRED);
        fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        EventDetail save = EventDetail.save(NarrationEvents.shotProfile(ShotKind.FOOT, ShotQuality.HALF_CHANCE),
                SaveQuality.ROUTINE);
        fixture.add(EventType.SHOT_SAVED, MatchSide.HOME, ZoneRole.OPPONENT_BOX,
                NarrationEvents.participantsOf(HOME_FORWARD, AWAY_GOALKEEPER), save);
        fixture.add(EventType.CORNER_KICK, MatchSide.HOME, ZoneRole.OPPONENT_BOX,
                NarrationEvents.participantsOf(HOME_MIDFIELDER), EventDetail.none());
        return fixture.list();
    }

    private static List<HighlightBeat> beatsOf(HighlightsPace pace, List<NarratedSegment> segments) {
        List<HighlightBeat> beats = new ArrayList<>();
        for (NarratedSegment segment : segments) {
            beats.addAll(pace.beatsOf(segment));
        }
        return beats;
    }

    private static List<String> textsOf(List<HighlightBeat> beats) {
        return beats.stream()
                .filter(HighlightBeat.Show.class::isInstance)
                .map(HighlightBeat.Show.class::cast)
                .filter(HighlightBeat.Show::hasText)
                .map(HighlightBeat.Show::text)
                .toList();
    }

    private static int indexOfTheFirstFieldShown(List<HighlightBeat> beats) {
        return IntStream.range(0, beats.size())
                .filter(index -> beats.get(index) instanceof HighlightBeat.FieldShown)
                .findFirst()
                .orElseThrow();
    }

    private static List<PitchScene> scenesOf(List<MatchEvent> events) {
        return IntStream.rangeClosed(0, events.size())
                .mapToObj(HighlightsPaceTest::scene)
                .toList();
    }

    private static PitchScene scene(int index) {
        PitchPoint ball = new PitchPoint(index / 100.0, 0.5);
        return new PitchScene(List.of(), ball, Optional.empty());
    }

    private static NarratedSegment replay(List<NarratedLine> linesBefore, int openingSceneIndex,
            List<NarratedSegment.ReplayStep> steps, List<NarratedLine> linesAfter) {
        return new NarratedSegment.ReplayStop("stop field", VIEW, linesBefore, scene(openingSceneIndex), steps,
                linesAfter);
    }

    private static NarratedSegment.ReplayStep step(int sceneIndex, NarratedSegment.ReplayMovement movement,
            NarratedLine... lines) {
        return new NarratedSegment.ReplayStep(scene(sceneIndex), movement, List.of(lines));
    }

    private static NarratedSegment.ReplayStep stepAfterPreparation(int sceneIndex, int preparationSceneIndex,
            boolean decisive, NarratedLine... lines) {
        SetPiecePreparation preparation = new SetPiecePreparation(scene(preparationSceneIndex), decisive);
        return new NarratedSegment.ReplayStep(scene(sceneIndex), NarratedSegment.ReplayMovement.PACED,
                List.of(lines), null, preparation);
    }

    private static NarratedSegment.ReplayStep goalStep(int sceneIndex, NarratedLine... lines) {
        NarratedSegment.ScoreUpdate scoreUpdate = new NarratedSegment.ScoreUpdate("score field", VIEW_AFTER_GOAL);
        return new NarratedSegment.ReplayStep(scene(sceneIndex), NarratedSegment.ReplayMovement.PACED,
                List.of(lines), scoreUpdate);
    }

    private static HighlightBeat scoreUpdateShow() {
        return HighlightBeat.Show.field("score field", VIEW_AFTER_GOAL);
    }

    private static NarratedLine chanceLine(String text) {
        return line(text, LinePause.CHANCE_LINE);
    }

    private static HighlightBeat lineShow(String text) {
        return show("line field", text);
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
                AFTER_GOAL, RESUME, Duration.ofMillis(66), RESUME, SET_PIECE);
    }
}

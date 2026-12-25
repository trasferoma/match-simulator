package org.tasktelemetry.matchsimulator.narration.topview;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.LongStream;

import org.junit.jupiter.api.Test;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.AgentMatchEngine;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.config.agents.AgentEngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.GoalContext;
import org.tasktelemetry.matchsimulator.engine.event.InjurySeverity;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutResult;
import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutStage;
import org.tasktelemetry.matchsimulator.engine.motion.BallSpot;
import org.tasktelemetry.matchsimulator.engine.motion.MotionFrame;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.live.LiveMatch;
import org.tasktelemetry.matchsimulator.live.MatchObserver;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.live.SilentObserver;
import org.tasktelemetry.matchsimulator.message.UserMessages;
import org.tasktelemetry.matchsimulator.narration.NarrationEvents;
import org.tasktelemetry.matchsimulator.narration.Narrator;
import org.tasktelemetry.matchsimulator.narration.PitchDrawing;
import org.tasktelemetry.matchsimulator.narration.ReferenceChronicle;
import org.tasktelemetry.matchsimulator.narration.UserInjuryMarker;
import org.tasktelemetry.matchsimulator.narration.field.FullMatchView;
import org.tasktelemetry.matchsimulator.narration.field.GameFlow;
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfig;
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfigReader;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;

class LiveTopViewMatchTest {

    private static final Duration GOAL_PAUSE = Duration.ofSeconds(3);
    private static final Duration INJURY_PAUSE = Duration.ofSeconds(2);

    private static final long SEEDS_AT_MOST = 200;

    private final RecordingListener listener = new RecordingListener();
    private final NarrationEvents events = new NarrationEvents();

    @Test
    void everyStretchCarriesThePositionsUpToTheInstantOfWhatItTellsAndNoneIsLost() {
        HighlightsConfig config = new HighlightsConfigReader().readDefault();
        LiveTopViewMatch topView = LiveTopViewMatch.standard(config);
        Recording reference = recordTheSameMatch();

        topView.play(prepare(), ReferenceChronicle.SEED, listener, Optional.empty());

        assertThat(listener.segments).flatExtracting(MotionSegment::frames).isEqualTo(reference.frames);
        assertThat(listener.segments).hasSameSizeAs(reference.deliveries);
        assertThat(reference.frames).extracting(MotionFrame::period).contains(MatchPeriod.SECOND_HALF);
        for (int index = 0; index < listener.segments.size(); index++) {
            assertToldOnlyOnceSeen(listener.segments.get(index), reference.deliveries.get(index));
        }
        assertThat(listener.finishedCount).isEqualTo(1);
    }

    @Test
    void aPassOutOfPlayAddsNoLineButItsStretchIsStillShownWithTheScoreSoFar() {
        TopViewNarrator narrator = narratorFor(Optional.empty());
        MatchEvent goal = events.addGoal(NarrationEvents.firstHalf(10), MatchSide.HOME,
                NarrationEvents.HOME_FORWARD, GoalContext.TAKES_THE_LEAD);
        narrator.eventsHappened(List.of(goal));
        MotionFrame frame = frameAtKickOff();
        narrator.frameRecorded(frame);
        MatchEvent pass = events.add(EventType.PASS_OUT_OF_PLAY, MatchSide.HOME, NarrationEvents.HOME_FORWARD);

        narrator.eventsHappened(List.of(pass));

        MotionSegment segment = listener.segments.getLast();
        assertThat(segment.linesAfter()).isEmpty();
        assertThat(segment.frames()).containsExactly(frame);
        assertThat(segment.viewAfter().score()).isEqualTo(new Score(1, 0));
    }

    @Test
    void onlyAGoalAndAnInjuryOfTheUserSideHoldTheScreen() {
        TopViewNarrator narrator = narratorFor(Optional.of(MatchSide.HOME));
        MatchEvent goal = events.addGoal(NarrationEvents.firstHalf(10), MatchSide.AWAY,
                NarrationEvents.AWAY_FORWARD, GoalContext.TAKES_THE_LEAD);
        MatchEvent userInjury = events.addInjury(MatchSide.HOME, NarrationEvents.HOME_FORWARD,
                InjurySeverity.LIGHT);
        MatchEvent opponentInjury = events.addInjury(MatchSide.AWAY, NarrationEvents.AWAY_DEFENDER,
                InjurySeverity.LIGHT);

        narrator.eventsHappened(List.of(goal));
        narrator.eventsHappened(List.of(userInjury));
        narrator.eventsHappened(List.of(opponentInjury));

        assertThat(listener.segments).extracting(MotionSegment::pauseAfter)
                .containsExactly(GOAL_PAUSE, INJURY_PAUSE, Duration.ZERO);
    }

    @Test
    void aCupTieWatchedFromAboveReachesThePenaltiesAndTellsEveryKickWithAPause() {
        HighlightsConfig config = new HighlightsConfigReader().readDefault();
        LiveTopViewMatch topView = LiveTopViewMatch.standard(config);
        long seed = seedDecidedOnPenalties();
        PreparedMatch prepared = prepare();
        TopViewNarrator view = topView.createView(prepared, listener);

        MatchSummary summary = topView.playKnockout(prepared, seed, view);

        KnockoutResult result = summary.knockoutResult().orElseThrow();
        List<MotionSegment> shootout = listener.segments.stream()
                .filter(segment -> segment.viewAfter().inShootout())
                .toList();
        assertThat(result.decidedIn()).isEqualTo(KnockoutStage.SHOOTOUT);
        assertThat(result.homeShootoutGoals()).isNotEqualTo(result.awayShootoutGoals());
        assertThat(shootout).isNotEmpty().allSatisfy(segment -> {
            assertThat(segment.linesAfter()).isNotEmpty();
            assertThat(segment.pauseAfter()).isPositive();
        });
    }

    private static long seedDecidedOnPenalties() {
        AgentMatchEngine engine = new AgentMatchEngine(EngineConfig.defaults(), AgentEngineConfig.defaults());
        LiveMatch liveMatch = new LiveMatch(engine);
        return LongStream.rangeClosed(1, SEEDS_AT_MOST)
                .filter(seed -> reachesThePenalties(liveMatch, seed))
                .findFirst()
                .orElseThrow();
    }

    private static boolean reachesThePenalties(LiveMatch liveMatch, long seed) {
        PreparedMatch prepared = prepare();
        List<MatchEvent> events = liveMatch.playKnockout(prepared, seed, new SilentObserver());
        return events.stream().anyMatch(event -> event.type() == EventType.SHOOTOUT_START);
    }

    private static void assertToldOnlyOnceSeen(MotionSegment segment, List<MatchEvent> delivery) {
        MatchEvent last = delivery.getLast();
        List<String> expectedTimes = delivery.stream()
                .filter(event -> GameFlow.of(event.type()) == GameFlow.STOPPED)
                .map(event -> event.time().display())
                .toList();
        List<String> eventLines = segment.linesAfter().stream()
                .filter(line -> !line.startsWith(" "))
                .toList();

        assertThat(eventLines).hasSameSizeAs(expectedTimes);
        for (int index = 0; index < eventLines.size(); index++) {
            assertThat(eventLines.get(index)).contains(expectedTimes.get(index));
        }
        assertThat(segment.viewAfter().time()).isEqualTo(last.time());
        if (last.time().seconds() > 0) {
            MotionFrame seenLast = segment.frames().getLast();
            assertThat(seenLast.period()).isEqualTo(last.time().period());
            int clockPace = AgentEngineConfig.defaults().clockPace();
            assertThat(seenLast.periodSeconds() * clockPace)
                    .isGreaterThanOrEqualTo(last.time().seconds() - 1e-9);
        }
    }

    private static PreparedMatch prepare() {
        return ReferenceChronicle.prepare(ReferenceChronicle.homeTeamFile(), ReferenceChronicle.awayTeamFile());
    }

    private static Recording recordTheSameMatch() {
        Recording recording = new Recording();
        AgentMatchEngine engine = new AgentMatchEngine(EngineConfig.defaults(), AgentEngineConfig.defaults());
        LiveMatch liveMatch = new LiveMatch(engine.watchedBy(recording.frames::add));
        liveMatch.play(prepare(), ReferenceChronicle.SEED, recording);
        return recording;
    }

    private TopViewNarrator narratorFor(Optional<MatchSide> userSide) {
        UserMessages messages = UserMessages.italian();
        PitchDrawing pitchDrawing = new PitchDrawing(messages);
        TopViewNarrator.Wording wording = new TopViewNarrator.Wording(Narrator.italian(), pitchDrawing);
        FullMatchView.Opening opening = new FullMatchView.Opening(NarrationEvents.TEAM_NAMES,
                NarrationEvents.OPENING_SETUPS);
        TopViewNarrator.Pauses pauses = new TopViewNarrator.Pauses(GOAL_PAUSE, INJURY_PAUSE, Duration.ZERO);
        UserInjuryMarker injuryMarker = new UserInjuryMarker(userSide, messages);
        return new TopViewNarrator(wording, opening, pauses, listener, injuryMarker);
    }

    private static MotionFrame frameAtKickOff() {
        BallSpot ball = new BallSpot(52.5, 34, 0, Optional.empty());
        return new MotionFrame(MatchPeriod.FIRST_HALF, 0, MatchSide.HOME, true, List.of(), ball);
    }

    private static final class Recording implements MatchObserver {

        private final List<MotionFrame> frames = new ArrayList<>();
        private final List<List<MatchEvent>> deliveries = new ArrayList<>();

        @Override
        public void eventsHappened(List<MatchEvent> newEvents) {
            deliveries.add(newEvents);
        }

        @Override
        public void matchFinished() {
        }
    }

    private static final class RecordingListener implements TopViewListener {

        private final List<MotionSegment> segments = new ArrayList<>();
        private int finishedCount;

        @Override
        public void segmentReady(MotionSegment segment) {
            segments.add(segment);
        }

        @Override
        public void matchPaused() {
        }

        @Override
        public void matchFinished() {
            finishedCount++;
        }
    }
}

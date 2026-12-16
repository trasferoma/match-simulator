package org.tasktelemetry.matchsimulator.narration.highlights;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.narration.NarratedEventFilter;
import org.tasktelemetry.matchsimulator.narration.NarrationContext;
import org.tasktelemetry.matchsimulator.narration.Narrator;
import org.tasktelemetry.matchsimulator.narration.ReferenceChronicle;
import org.tasktelemetry.matchsimulator.narration.field.ChoreographyConfig;
import org.tasktelemetry.matchsimulator.narration.field.FieldChoreographer;
import org.tasktelemetry.matchsimulator.narration.field.FieldPace;
import org.tasktelemetry.matchsimulator.narration.field.PitchScene;
import org.tasktelemetry.matchsimulator.narration.field.SetPiecePreparations;

class ReplayOnRealMatchTest {

    private static final List<EventType> KICK_OFFS = List.of(EventType.KICK_OFF, EventType.KICK_OFF_AFTER_GOAL,
            EventType.SECOND_HALF_START);

    private static final long[] REFERENCE_SEEDS = {1, 2, 3, 4, 5, 42};

    private final HighlightsConfig config = new HighlightsConfigReader().readDefault();
    private final FieldPace fieldPace = FieldPace.defaults();

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 42})
    void theWiringWithReplaysDeliversTheNarratedSelectionWithReplays(long seed) {
        RealMatch realMatch = playRealMatch(seed);
        RecordingListener listener = new RecordingListener();
        LiveHighlightsMatch wiring = LiveHighlightsMatch.standardWithReplays(config);

        LiveHighlights liveHighlights = wiring.createLiveHighlights(realMatch.match(), listener);
        wiring.play(realMatch.match(), seed, liveHighlights);

        assertThat(listener.segments).isEqualTo(narratedWithPreparations(realMatch));
    }

    @Test
    void theReferenceSeedsHaveReplaysWhoseSetPiecesAreMovedToTheirPreparation() {
        long preparedSteps = 0;
        for (long seed : REFERENCE_SEEDS) {
            RealMatch realMatch = playRealMatch(seed);
            preparedSteps += narratedWithPreparations(realMatch).stream()
                    .filter(NarratedSegment.ReplayStop.class::isInstance)
                    .map(NarratedSegment.ReplayStop.class::cast)
                    .flatMap(replay -> replay.steps().stream())
                    .filter(NarratedSegment.ReplayStep::hasPreparation)
                    .count();
        }

        assertThat(preparedSteps).isPositive();
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 42})
    void theCommandLineWiringDeliversTheSameSegmentsAsBeforeWithoutAnyReplay(long seed) {
        RealMatch realMatch = playRealMatch(seed);
        RecordingListener listener = new RecordingListener();
        LiveHighlightsMatch wiring = LiveHighlightsMatch.standard(config);

        LiveHighlights liveHighlights = wiring.createLiveHighlights(realMatch.match(), listener);
        wiring.play(realMatch.match(), seed, liveHighlights);

        assertThat(listener.segments).isEqualTo(realMatch.narratedWithoutReplays());
        assertThat(listener.segments).noneMatch(NarratedSegment.ReplayStop.class::isInstance);
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 42})
    void everyChanceIsInTheWindowOfExactlyOneReplayAndNoStopWithAChanceRemains(long seed) {
        RealMatch realMatch = playRealMatch(seed);
        List<MatchEvent> chances = realMatch.events().stream()
                .filter(this::isChance)
                .toList();

        assertThat(chances).isNotEmpty();
        for (MatchEvent chance : chances) {
            long replaysOfTheChance = realMatch.selectedReplays().stream()
                    .filter(replay -> replay.replayEvents().contains(chance))
                    .count();
            assertThat(replaysOfTheChance).as("replays of chance %d", chance.order()).isEqualTo(1);
        }
        List<HighlightSegment> stopsWithAChance = realMatch.selectedWithReplays().stream()
                .filter(HighlightSegment.Stop.class::isInstance)
                .filter(segment -> ((HighlightSegment.Stop) segment).containsChance())
                .toList();
        assertThat(stopsWithAChance).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 42})
    void theWindowOfEveryReplayStartsFromTheRecoveryAndEndsOnTheLastChance(long seed) {
        RealMatch realMatch = playRealMatch(seed);

        for (HighlightSegment.ReplayStop replay : realMatch.selectedReplays()) {
            List<MatchEvent> window = replay.replayEvents();
            MatchEvent recovery = window.get(0);
            MatchEvent lastShot = window.get(window.size() - 1);
            assertThat(isChance(lastShot)).as("last event %d of the window", lastShot.order()).isTrue();
            assertThat(recovery.type().describesPlayerState()).as("recovery %d", recovery.order()).isFalse();
            assertThat(replay.isSilent(recovery)).as("recovery %d is silent", recovery.order()).isFalse();
            assertThat(ordersOf(window)).isSorted().doesNotHaveDuplicates();
            assertThat(replay.eventsBeforeReplay()).noneMatch(this::isChance);
            assertThat(replay.eventsAfterReplay()).noneMatch(this::isChance);
        }
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 42})
    void theWindowKeepsAtMostTheMaximumPreparationAndStartsAtTheFirstPreparationEvent(long seed) {
        RealMatch realMatch = playRealMatch(seed);
        List<Integer> toldInTheStandardSelection = realMatch.orderOfEventsToldWithoutReplays();

        for (HighlightSegment.ReplayStop replay : realMatch.selectedReplays()) {
            List<MatchEvent> window = replay.replayEvents();
            MatchEvent recovery = window.get(0);
            long preparationEvents = preparationEventsBeforeTheFirstChance(window);
            assertThat(preparationEvents).as("preparation of window at %d", recovery.order())
                    .isLessThanOrEqualTo(config.maxPreparationLines());
            boolean preparationIsComplete = preparationEvents < config.maxPreparationLines();
            if (preparationIsComplete) {
                Optional<MatchEvent> beforeTheRecovery = realMatch.previousEventNotOfPlayerState(recovery);
                boolean continuesThePreparation = beforeTheRecovery.isPresent()
                        && toldInTheStandardSelection.contains(beforeTheRecovery.get().order())
                        && config.treatmentOf(beforeTheRecovery.get().type()) == HighlightTreatment.ANIMATION_ONLY;
                assertThat(continuesThePreparation).as("event before recovery %d is told preparation",
                        recovery.order()).isFalse();
            }
        }
    }

    @Test
    void theReferenceSeedsHaveReplaysWithSilentEventsAndWithAnimatedKickOffs() {
        long silentEventsInWindows = 0;
        long kickOffsInWindows = 0;
        for (long seed : REFERENCE_SEEDS) {
            RealMatch realMatch = playRealMatch(seed);
            for (HighlightSegment.ReplayStop replay : realMatch.selectedReplays()) {
                List<MatchEvent> window = replay.replayEvents();
                silentEventsInWindows += window.stream().filter(replay::isSilent).count();
                kickOffsInWindows += window.stream().filter(event -> KICK_OFFS.contains(event.type())).count();
            }
        }

        assertThat(silentEventsInWindows).isPositive();
        assertThat(kickOffsInWindows).isPositive();
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 42})
    void everyReplayShowsTheFieldOnceOnTheScenesOfTheGlobalIndexOfItsEvents(long seed) {
        RealMatch realMatch = playRealMatch(seed);
        List<Replay> replays = realMatch.replays();

        assertThat(replays).isNotEmpty();
        for (Replay replay : replays) {
            List<HighlightBeat> beats = replay.beats();
            assertThat(beats).filteredOn(HighlightBeat.FieldShown.class::isInstance).hasSize(1);
            assertThat(beats).filteredOn(HighlightBeat.FieldHidden.class::isInstance).hasSize(1);
            HighlightBeat.FieldShown shown = (HighlightBeat.FieldShown) replay.windowBeats().get(0);
            List<MatchEvent> window = replay.selected().replayEvents();
            PitchScene sceneBeforeTheWindow = realMatch.sceneBefore(window.get(0));
            assertThat(shown.scene()).isEqualTo(sceneBeforeTheWindow);
            List<HighlightBeat.FieldMove> moves = movesOf(replay.windowBeats());
            assertThat(moves).hasSameSizeAs(window);
            for (int index = 0; index < window.size(); index++) {
                PitchScene sceneAfterTheEvent = realMatch.sceneAfter(window.get(index));
                assertThat(moves.get(index).scene()).isEqualTo(sceneAfterTheEvent);
            }
        }
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 42})
    void theMovesOfSilentEventsAreInstantAndThoseOfKickOffsArePaced(long seed) {
        RealMatch realMatch = playRealMatch(seed);

        for (Replay replay : realMatch.replays()) {
            List<MatchEvent> window = replay.selected().replayEvents();
            List<HighlightBeat.FieldMove> moves = movesOf(replay.windowBeats());
            for (int index = 0; index < window.size(); index++) {
                MatchEvent event = window.get(index);
                Duration duration = moves.get(index).duration();
                if (replay.selected().isSilent(event)) {
                    assertThat(duration).as("move of silent event %d", event.order()).isZero();
                }
                if (KICK_OFFS.contains(event.type())) {
                    assertThat(duration).as("move of kick off %d", event.order()).isPositive();
                }
            }
        }
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 42})
    void theReplayTellsOneLineForEveryNarratedEventOfTheWindowInChronologicalOrder(long seed) {
        RealMatch realMatch = playRealMatch(seed);
        NarrationContext context = realMatch.narrationContext();
        Narrator narrator = Narrator.italian();

        for (Replay replay : realMatch.replays()) {
            List<String> expectedTexts = new ArrayList<>();
            for (MatchEvent event : replay.selected().replayEvents()) {
                if (!replay.selected().isSilent(event)) {
                    String eventLine = narrator.narrateEventLine(event, context);
                    expectedTexts.add(eventLine);
                    narrator.narrateGoalContextLine(event, context).ifPresent(expectedTexts::add);
                }
            }
            List<String> shownTexts = textsShownIn(replay.windowBeats());
            assertThat(shownTexts).containsExactlyElementsOf(expectedTexts);
            List<String> stepTexts = textsOfTheSteps(replay.narrated());
            assertThat(stepTexts).containsExactlyElementsOf(expectedTexts);
        }
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 42})
    void theReplayWaitsAfterEveryNarratedEventAndLongerAfterAGoalAndAfterTheLastShot(long seed) {
        RealMatch realMatch = playRealMatch(seed);

        for (Replay replay : realMatch.replays()) {
            List<MatchEvent> window = replay.selected().replayEvents();
            List<Duration> expectedWaits = new ArrayList<>();
            expectedWaits.add(fieldPace.replayOpeningPause());
            for (int index = 0; index < window.size(); index++) {
                MatchEvent event = window.get(index);
                if (!replay.selected().isSilent(event)) {
                    boolean isLast = index == window.size() - 1;
                    expectedWaits.add(waitAfter(event, isLast));
                }
            }
            List<Duration> waits = waitsIn(replay.windowBeats());
            assertThat(waits).containsExactlyElementsOf(expectedWaits);
        }
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 42})
    void theLinesOfTheListAreTheSameWithAndWithoutReplays(long seed) {
        RealMatch realMatch = playRealMatch(seed);

        List<String> withReplays = textsOf(realMatch.narratedWithReplays());
        List<String> withoutReplays = textsOf(realMatch.narratedWithoutReplays());

        assertThat(withoutReplays).isNotEmpty();
        assertThat(withReplays).containsExactlyElementsOf(withoutReplays);
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 42})
    void framesAndStopsOutsideTheReplaysAreTheSameWithAndWithoutReplays(long seed) {
        RealMatch realMatch = playRealMatch(seed);
        List<NarratedSegment> outsideTheReplays = realMatch.narratedWithReplays().stream()
                .filter(segment -> !(segment instanceof NarratedSegment.ReplayStop))
                .toList();

        assertThat(outsideTheReplays).isNotEmpty();
        assertThat(realMatch.narratedWithoutReplays()).containsAll(outsideTheReplays);
    }

    private List<NarratedSegment> narratedWithPreparations(RealMatch realMatch) {
        FieldChoreographer choreographer = new FieldChoreographer(ChoreographyConfig.defaults());
        SetPiecePreparations preparations = choreographer.preparationsOf(realMatch.match().home(),
                realMatch.match().away(), realMatch.events(), realMatch.scenes());
        return HighlightsNarrator.italian().narrate(realMatch.selectedWithReplays(), realMatch.events(),
                realMatch.match().names(), realMatch.match().openingSetups(), realMatch.scenes(),
                HighlightsNarrator.NO_USER_INJURY, preparations);
    }

    private RealMatch playRealMatch(long seed) {
        Path homeFile = ReferenceChronicle.homeTeamFile();
        Path awayFile = ReferenceChronicle.awayTeamFile();
        List<MatchEvent> events = ReferenceChronicle.play(homeFile, awayFile, seed);
        PreparedMatch match = ReferenceChronicle.prepare(homeFile, awayFile);
        FieldChoreographer choreographer = new FieldChoreographer(ChoreographyConfig.defaults());
        List<PitchScene> scenes = choreographer.scenesOf(match.home(), match.away(), events);
        NarratedEventFilter filter = new NarratedEventFilter();
        List<HighlightSegment> selectedWithReplays = HighlightsSelector.withReplays(config, filter).select(events);
        List<HighlightSegment> selectedWithoutReplays = new HighlightsSelector(config, filter).select(events);
        HighlightsNarrator narrator = HighlightsNarrator.italian();
        List<NarratedSegment> narratedWithReplays = narrator.narrate(selectedWithReplays, events, match.names(),
                match.openingSetups(), scenes);
        List<NarratedSegment> narratedWithoutReplays = narrator.narrate(selectedWithoutReplays, events,
                match.names(), match.openingSetups());
        List<Replay> replays = replaysOf(selectedWithReplays, narratedWithReplays);
        return new RealMatch(match, events, scenes, selectedWithReplays, selectedWithoutReplays, narratedWithReplays,
                narratedWithoutReplays, replays);
    }

    private List<Replay> replaysOf(List<HighlightSegment> selected, List<NarratedSegment> narrated) {
        HighlightsPace pace = HighlightsPace.withReplays(config);
        List<Replay> replays = new ArrayList<>();
        for (int index = 0; index < narrated.size(); index++) {
            NarratedSegment segment = narrated.get(index);
            List<HighlightBeat> beats = pace.beatsOf(segment);
            if (segment instanceof NarratedSegment.ReplayStop narratedReplay) {
                HighlightSegment.ReplayStop selectedReplay = (HighlightSegment.ReplayStop) selected.get(index);
                replays.add(new Replay(selectedReplay, narratedReplay, beats));
            }
        }
        return replays;
    }

    private long preparationEventsBeforeTheFirstChance(List<MatchEvent> window) {
        int firstChanceIndex = IntStream.range(0, window.size())
                .filter(index -> isChance(window.get(index)))
                .findFirst()
                .orElseThrow();
        return window.subList(0, firstChanceIndex).stream()
                .filter(event -> !event.type().describesPlayerState())
                .count();
    }

    private boolean isChance(MatchEvent event) {
        return config.treatmentOf(event.type()) == HighlightTreatment.CHANCE;
    }

    private List<Integer> ordersOf(List<MatchEvent> events) {
        return events.stream()
                .map(MatchEvent::order)
                .toList();
    }

    private List<HighlightBeat.FieldMove> movesOf(List<HighlightBeat> beats) {
        return beats.stream()
                .filter(HighlightBeat.FieldMove.class::isInstance)
                .map(HighlightBeat.FieldMove.class::cast)
                .toList();
    }

    private List<String> textsShownIn(List<HighlightBeat> beats) {
        return beats.stream()
                .filter(HighlightBeat.Show.class::isInstance)
                .map(HighlightBeat.Show.class::cast)
                .filter(HighlightBeat.Show::hasText)
                .map(HighlightBeat.Show::text)
                .toList();
    }

    private List<Duration> waitsIn(List<HighlightBeat> beats) {
        return beats.stream()
                .filter(HighlightBeat.Wait.class::isInstance)
                .map(HighlightBeat.Wait.class::cast)
                .map(HighlightBeat.Wait::duration)
                .toList();
    }

    private Duration waitAfter(MatchEvent event, boolean isLastOfTheWindow) {
        if (event.type() == EventType.GOAL) {
            return config.afterGoalPause();
        }
        return isLastOfTheWindow ? fieldPace.afterChancePause() : fieldPace.replayStepPause();
    }

    private List<String> textsOfTheSteps(NarratedSegment.ReplayStop replay) {
        return replay.steps().stream()
                .flatMap(step -> step.lines().stream())
                .map(NarratedLine::text)
                .toList();
    }

    private List<String> textsOf(List<NarratedSegment> segments) {
        return segments.stream()
                .flatMap(segment -> linesOf(segment).stream())
                .map(NarratedLine::text)
                .toList();
    }

    private List<NarratedLine> linesOf(NarratedSegment segment) {
        return switch (segment) {
            case NarratedSegment.Frame frame -> List.of();
            case NarratedSegment.Stop stop -> stop.lines();
            case NarratedSegment.ReplayStop replayStop -> replayStop.lines();
        };
    }

    private record Replay(HighlightSegment.ReplayStop selected, NarratedSegment.ReplayStop narrated,
            List<HighlightBeat> beats) {

        List<HighlightBeat> windowBeats() {
            int shownAt = IntStream.range(0, beats.size())
                    .filter(index -> beats.get(index) instanceof HighlightBeat.FieldShown)
                    .findFirst()
                    .orElseThrow();
            int hiddenAt = IntStream.range(0, beats.size())
                    .filter(index -> beats.get(index) instanceof HighlightBeat.FieldHidden)
                    .findFirst()
                    .orElseThrow();
            return beats.subList(shownAt, hiddenAt + 1);
        }
    }

    private record RealMatch(PreparedMatch match, List<MatchEvent> events, List<PitchScene> scenes,
            List<HighlightSegment> selectedWithReplays, List<HighlightSegment> selectedWithoutReplays,
            List<NarratedSegment> narratedWithReplays,
            List<NarratedSegment> narratedWithoutReplays, List<Replay> replays) {

        List<HighlightSegment.ReplayStop> selectedReplays() {
            return selectedWithReplays.stream()
                    .filter(HighlightSegment.ReplayStop.class::isInstance)
                    .map(HighlightSegment.ReplayStop.class::cast)
                    .toList();
        }

        List<Integer> orderOfEventsToldWithoutReplays() {
            return selectedWithoutReplays.stream()
                    .filter(segment -> !(segment instanceof HighlightSegment.Frame))
                    .flatMap(segment -> segment.events().stream())
                    .map(MatchEvent::order)
                    .toList();
        }

        Optional<MatchEvent> previousEventNotOfPlayerState(MatchEvent event) {
            int index = events.indexOf(event);
            return IntStream.iterate(index - 1, candidate -> candidate >= 0, candidate -> candidate - 1)
                    .filter(candidate -> !events.get(candidate).type().describesPlayerState())
                    .mapToObj(events::get)
                    .findFirst();
        }

        NarrationContext narrationContext() {
            return new NarrationContext(events, match.names(), match.openingSetups());
        }

        PitchScene sceneBefore(MatchEvent event) {
            int index = events.indexOf(event);
            return scenes.get(index);
        }

        PitchScene sceneAfter(MatchEvent event) {
            int index = events.indexOf(event);
            return scenes.get(index + 1);
        }
    }

    private static final class RecordingListener implements HighlightsListener {

        private final List<NarratedSegment> segments = new ArrayList<>();

        @Override
        public void segmentNarrated(NarratedSegment segment) {
            segments.add(segment);
        }

        @Override
        public void chronicleFinished() {
        }

        @Override
        public void chroniclePaused() {
        }
    }
}

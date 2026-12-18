package org.tasktelemetry.matchsimulator.narration.field;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchEngine;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.live.LiveMatch;
import org.tasktelemetry.matchsimulator.live.MatchObserver;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.narration.ReferenceChronicle;
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat;
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfig;
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfigReader;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.MatchSummaryCalculator;

class LiveFullMatchTest {

    private final HighlightsConfig config = new HighlightsConfigReader().readDefault();
    private final RecordingListener listener = new RecordingListener();

    @Test
    void aRealMatchAnimatesEveryEventOnTheScenesOfTheWholeMatch() {
        Path homeFile = ReferenceChronicle.homeTeamFile();
        Path awayFile = ReferenceChronicle.awayTeamFile();
        long seed = ReferenceChronicle.SEED;
        List<MatchEvent> events = ReferenceChronicle.play(homeFile, awayFile, seed);
        PreparedMatch match = ReferenceChronicle.prepare(homeFile, awayFile);
        LiveFullMatch wiring = LiveFullMatch.standard(config);

        FullMatchView view = wiring.createView(match, listener);
        MatchSummary summary = wiring.play(match, seed, view);

        FieldChoreographer choreographer = new FieldChoreographer(ChoreographyConfig.defaults());
        List<PitchScene> scenes = choreographer.scenesOf(match.home(), match.away(), events);
        List<HighlightBeat> beats = listener.beats();
        assertThat(beats.get(0)).isEqualTo(new HighlightBeat.FieldShown(scenes.get(0)));
        assertThat(beats).filteredOn(HighlightBeat.FieldShown.class::isInstance).hasSize(1);
        assertThat(beats).noneMatch(HighlightBeat.FieldHidden.class::isInstance);
        SetPiecePreparations preparations = choreographer.preparationsOf(match.home(), match.away(), events, scenes);
        assertThat(preparations.byEventOrder()).isNotEmpty();
        assertThat(scenesOfTheMoves(beats)).isEqualTo(scenesWithPreparations(events, scenes, preparations));
        assertThat(beats).filteredOn(HighlightBeat.Wait.class::isInstance)
                .hasSize(countGoals(events) + countDecisivePreparations(preparations));
        assertThat(listener.deliveries()).noneMatch(List::isEmpty);
        assertThat(listener.finishedCount).isEqualTo(1);
        assertThat(listener.pausedCount).isZero();
        assertThat(summary).isEqualTo(MatchSummaryCalculator.withAnalysis().summarize(events, match.home(), match.away()));
        assertThat(summary.ratings().home()).isNotEmpty();
        assertThat(summary.ratings().away()).isNotEmpty();
    }

    @Test
    void thePausesOfTheBenchDoNotChangeTheStepsOfTheMatch() {
        Path homeFile = ReferenceChronicle.homeTeamFile();
        Path awayFile = ReferenceChronicle.awayTeamFile();
        long seed = ReferenceChronicle.SEED;
        PreparedMatch match = ReferenceChronicle.prepare(homeFile, awayFile);
        LiveFullMatch wiring = LiveFullMatch.standard(config);
        RecordingListener withoutPauses = new RecordingListener();
        wiring.play(match, seed, wiring.createView(match, withoutPauses));
        PreparedMatch sameMatch = ReferenceChronicle.prepare(homeFile, awayFile);
        FullMatchView view = wiring.createView(sameMatch, listener);
        PausingObserver pausing = new PausingObserver(view, 5);

        LiveMatch liveMatch = new LiveMatch(new MatchEngine(EngineConfig.defaults()));
        liveMatch.play(sameMatch, seed, pausing);

        assertThat(listener.pausedCount).isPositive();
        assertThat(listener.beats()).isEqualTo(withoutPauses.beats());
    }

    @Test
    void everyStepOfAShootoutHoldsTheScreenForTheEventLinePauseOfTheConfiguration() {
        long seed = findSeedOfAKnockoutDecidedByAShootout();
        PreparedMatch match = ReferenceChronicle.prepare(ReferenceChronicle.homeTeamFile(),
                ReferenceChronicle.awayTeamFile());
        LiveFullMatch wiring = LiveFullMatch.standard(config);
        FullMatchView view = wiring.createView(match, listener);

        wiring.playKnockout(match, seed, view);

        HighlightBeat.Wait shootoutStepPause = new HighlightBeat.Wait(config.eventLinePause());
        PreparedMatch sameMatch = ReferenceChronicle.prepare(ReferenceChronicle.homeTeamFile(),
                ReferenceChronicle.awayTeamFile());
        List<MatchEvent> events = new LiveMatch(new MatchEngine(EngineConfig.defaults()))
                .playKnockout(sameMatch, seed, new SilentObserver());
        assertThat(listener.beats()).filteredOn(shootoutStepPause::equals).hasSize(countShootoutEvents(events));
    }

    private long findSeedOfAKnockoutDecidedByAShootout() {
        LiveMatch liveMatch = new LiveMatch(new MatchEngine(EngineConfig.defaults()));
        for (long seed = 1; seed < 601; seed++) {
            PreparedMatch candidate = ReferenceChronicle.prepare(ReferenceChronicle.homeTeamFile(),
                    ReferenceChronicle.awayTeamFile());
            List<MatchEvent> events = liveMatch.playKnockout(candidate, seed, new SilentObserver());
            if (countShootoutEvents(events) > 0) {
                return seed;
            }
        }
        throw new AssertionError("no knockout match decided by a shootout in 600 seeds");
    }

    private int countShootoutEvents(List<MatchEvent> events) {
        return (int) events.stream()
                .filter(event -> event.type().isShootout())
                .count();
    }

    private static final class SilentObserver implements MatchObserver {

        @Override
        public void eventsHappened(List<MatchEvent> newEvents) {
        }

        @Override
        public void matchFinished() {
        }
    }

    private List<PitchScene> scenesOfTheMoves(List<HighlightBeat> beats) {
        return beats.stream()
                .filter(HighlightBeat.FieldMove.class::isInstance)
                .map(HighlightBeat.FieldMove.class::cast)
                .map(HighlightBeat.FieldMove::scene)
                .toList();
    }

    private List<PitchScene> scenesWithPreparations(List<MatchEvent> events, List<PitchScene> scenes,
            SetPiecePreparations preparations) {
        List<PitchScene> expected = new ArrayList<>();
        for (int index = 0; index < events.size(); index++) {
            preparations.of(events.get(index)).ifPresent(preparation -> expected.add(preparation.scene()));
            expected.add(scenes.get(index + 1));
        }
        return expected;
    }

    private int countDecisivePreparations(SetPiecePreparations preparations) {
        return (int) preparations.byEventOrder().values().stream()
                .filter(SetPiecePreparation::decisive)
                .count();
    }

    private int countGoals(List<MatchEvent> events) {
        return (int) events.stream()
                .filter(event -> event.type() == EventType.GOAL)
                .count();
    }

    private static final class PausingObserver implements MatchObserver {

        private final FullMatchView view;
        private final int deliveriesBetweenPauses;
        private int deliveries;

        PausingObserver(FullMatchView view, int deliveriesBetweenPauses) {
            this.view = view;
            this.deliveriesBetweenPauses = deliveriesBetweenPauses;
        }

        @Override
        public void eventsHappened(List<MatchEvent> newEvents) {
            view.eventsHappened(newEvents);
            deliveries++;
            if (deliveries % deliveriesBetweenPauses == 0) {
                view.catchUpForPause();
            }
        }

        @Override
        public void matchFinished() {
            view.matchFinished();
        }
    }

    private static final class RecordingListener implements FullMatchListener {

        private final List<List<HighlightBeat>> deliveries = new ArrayList<>();
        private int finishedCount;
        private int pausedCount;

        @Override
        public void beatsReady(List<HighlightBeat> beats) {
            deliveries.add(beats);
        }

        @Override
        public void matchFinished() {
            finishedCount++;
        }

        @Override
        public void matchPaused() {
            pausedCount++;
        }

        List<List<HighlightBeat>> deliveries() {
            return deliveries;
        }

        List<HighlightBeat> beats() {
            return deliveries.stream()
                    .flatMap(List::stream)
                    .toList();
        }
    }
}

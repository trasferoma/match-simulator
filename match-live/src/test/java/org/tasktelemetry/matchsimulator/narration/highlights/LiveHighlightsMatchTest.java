package org.tasktelemetry.matchsimulator.narration.highlights;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.narration.NarratedEventFilter;
import org.tasktelemetry.matchsimulator.narration.ReferenceChronicle;
import org.tasktelemetry.matchsimulator.narration.field.ChoreographyConfig;
import org.tasktelemetry.matchsimulator.narration.field.FieldChoreographer;
import org.tasktelemetry.matchsimulator.narration.field.PitchScene;
import org.tasktelemetry.matchsimulator.narration.field.SetPiecePreparations;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.MatchSummaryCalculator;

class LiveHighlightsMatchTest {

    private final HighlightsConfig config = new HighlightsConfigReader().readDefault();

    @Test
    void theSharedWiringDeliversTheSegmentsAndSummaryOfTheWholeMatch() {
        Path homeFile = ReferenceChronicle.homeTeamFile();
        Path awayFile = ReferenceChronicle.awayTeamFile();
        long seed = ReferenceChronicle.SEED;
        List<MatchEvent> events = ReferenceChronicle.play(homeFile, awayFile, seed);
        PreparedMatch match = ReferenceChronicle.prepare(homeFile, awayFile);
        RecordingListener listener = new RecordingListener();
        LiveHighlightsMatch wiring = LiveHighlightsMatch.standard(config);

        LiveHighlights liveHighlights = wiring.createLiveHighlights(match, listener);
        MatchSummary summary = wiring.play(match, seed, liveHighlights);

        List<HighlightSegment> selected = new HighlightsSelector(config, new NarratedEventFilter()).select(events);
        List<NarratedSegment> expected = HighlightsNarrator.italian()
                .narrate(selected, events, match.names(), match.openingSetups());
        assertThat(expected).isNotEmpty();
        assertThat(listener.segments).isEqualTo(expected);
        assertThat(listener.finishedCount).isEqualTo(1);
        assertThat(summary).isEqualTo(MatchSummaryCalculator.withAnalysis().summarize(events, match.home(), match.away()));
        assertThat(summary.ratings().home()).isNotEmpty();
        assertThat(summary.ratings().away()).isNotEmpty();
    }

    @Test
    void theWiringWithReplaysDeliversTheReplaysOfTheWholeMatchWithTheScenesOfItsEvents() {
        Path homeFile = ReferenceChronicle.homeTeamFile();
        Path awayFile = ReferenceChronicle.awayTeamFile();
        long seed = ReferenceChronicle.SEED;
        List<MatchEvent> events = ReferenceChronicle.play(homeFile, awayFile, seed);
        PreparedMatch match = ReferenceChronicle.prepare(homeFile, awayFile);
        RecordingListener listener = new RecordingListener();
        LiveHighlightsMatch wiring = LiveHighlightsMatch.standardWithReplays(config);

        LiveHighlights liveHighlights = wiring.createLiveHighlights(match, listener);
        MatchSummary summary = wiring.play(match, seed, liveHighlights);

        HighlightsSelector selector = HighlightsSelector.withReplays(config, new NarratedEventFilter());
        FieldChoreographer choreographer = new FieldChoreographer(ChoreographyConfig.defaults());
        List<PitchScene> scenes = choreographer.scenesOf(match.home(), match.away(), events);
        SetPiecePreparations preparations = choreographer.preparationsOf(match.home(), match.away(), events, scenes);
        List<NarratedSegment> expected = HighlightsNarrator.italian().narrate(selector.select(events), events,
                match.names(), match.openingSetups(), scenes, HighlightsNarrator.NO_USER_INJURY, preparations);
        assertThat(expected).anyMatch(NarratedSegment.ReplayStop.class::isInstance);
        assertThat(listener.segments).isEqualTo(expected);
        assertThat(listener.finishedCount).isEqualTo(1);
        assertThat(summary).isEqualTo(MatchSummaryCalculator.withAnalysis().summarize(events, match.home(), match.away()));
        assertThat(summary.ratings().home()).isNotEmpty();
        assertThat(summary.ratings().away()).isNotEmpty();
    }

    @Test
    void theStandardWiringNeverDeliversAReplay() {
        Path homeFile = ReferenceChronicle.homeTeamFile();
        Path awayFile = ReferenceChronicle.awayTeamFile();
        PreparedMatch match = ReferenceChronicle.prepare(homeFile, awayFile);
        RecordingListener listener = new RecordingListener();
        LiveHighlightsMatch wiring = LiveHighlightsMatch.standard(config);

        LiveHighlights liveHighlights = wiring.createLiveHighlights(match, listener);
        wiring.play(match, ReferenceChronicle.SEED, liveHighlights);

        assertThat(listener.segments).isNotEmpty().noneMatch(NarratedSegment.ReplayStop.class::isInstance);
    }

    private static final class RecordingListener implements HighlightsListener {

        private final List<NarratedSegment> segments = new ArrayList<>();
        private int finishedCount;

        @Override
        public void segmentNarrated(NarratedSegment segment) {
            segments.add(segment);
        }

        @Override
        public void chronicleFinished() {
            finishedCount++;
        }

        @Override
        public void chroniclePaused() {
        }
    }
}

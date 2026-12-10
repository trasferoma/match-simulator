package org.tasktelemetry.matchsimulator.narration.highlights;

import static org.assertj.core.api.Assertions.assertThat;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.AWAY_DEFENDER;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.HOME_BENCH;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.HOME_MIDFIELDER;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.narration.NarrationEvents;
import org.tasktelemetry.matchsimulator.narration.ReferenceChronicle;

class HighlightsUserInjuryTest {

    private static final String LABEL = "INFORTUNIO. ";
    private static final Deployment DEPLOYMENT = new Deployment(4, 4, 2);

    private final HighlightsConfig config = new HighlightsConfigReader().readDefault();
    private final LiveHighlightsMatch highlights = LiveHighlightsMatch.standard(config);
    private final PreparedMatch prepared = ReferenceChronicle.prepare(ReferenceChronicle.homeTeamFile(),
            ReferenceChronicle.awayTeamFile());

    @Test
    void theSameMatchFactoryMarksOnlyTheSidePlayingEachGame() {
        List<MatchEvent> events = injuriesOnBothSides();
        RecordingListener home = new RecordingListener();
        RecordingListener away = new RecordingListener();
        LiveHighlights homeGame = highlights.createLiveHighlights(prepared, home, Optional.of(MatchSide.HOME));
        LiveHighlights awayGame = highlights.createLiveHighlights(prepared, away, Optional.of(MatchSide.AWAY));

        narrate(homeGame, events);
        narrate(awayGame, events);

        assertThat(home.markedLines()).hasSize(2).allMatch(line -> line.contains(HOME_MIDFIELDER.name()));
        assertThat(away.markedLines()).singleElement().satisfies(line -> assertThat(line)
                .contains(AWAY_DEFENDER.name()));
        assertThat(home.lines().stream().map(NarratedLine::userInjuryGroup)).containsExactly(true, true, false);
        assertThat(away.lines().stream().map(NarratedLine::userInjuryGroup)).containsExactly(false, false, true);
    }

    @Test
    void anExplicitlyUnguidedMatchHasTheSameLinesAndPaceAsTheOriginalEntryPoint() {
        List<MatchEvent> events = injuriesOnBothSides();
        RecordingListener original = new RecordingListener();
        RecordingListener unguided = new RecordingListener();
        LiveHighlights originalGame = highlights.createLiveHighlights(prepared, original);
        LiveHighlights unguidedGame = highlights.createLiveHighlights(prepared, unguided, Optional.empty());

        narrate(originalGame, events);
        narrate(unguidedGame, events);

        assertThat(unguided.lines()).hasSize(3);
        assertThat(unguided.markedLines()).isEmpty();
        assertThat(unguided.segments).isEqualTo(original.segments);
        assertThat(beatsOf(unguided)).isEqualTo(beatsOf(original));
    }

    private static List<MatchEvent> injuriesOnBothSides() {
        NarrationEvents events = new NarrationEvents();
        events.add(EventType.INJURY, MatchSide.HOME, HOME_MIDFIELDER);
        var players = NarrationEvents.participantsOf(HOME_MIDFIELDER, HOME_BENCH);
        EventDetail detail = EventDetail.lineupChange(Role.MIDFIELDER, ChangeReason.INJURY, DEPLOYMENT, DEPLOYMENT);
        events.add(EventType.SUBSTITUTION, MatchSide.HOME, ZoneRole.MIDFIELD, players, detail);
        events.add(EventType.INJURY, MatchSide.AWAY, AWAY_DEFENDER);
        return events.list();
    }

    private static void narrate(LiveHighlights live, List<MatchEvent> events) {
        live.eventsHappened(events);
        live.matchFinished();
    }

    private List<HighlightBeat> beatsOf(RecordingListener listener) {
        HighlightsPace pace = new HighlightsPace(config);
        return listener.segments.stream().flatMap(segment -> pace.beatsOf(segment).stream()).toList();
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

        List<NarratedLine> lines() {
            return segments.stream()
                    .filter(NarratedSegment.Stop.class::isInstance)
                    .map(NarratedSegment.Stop.class::cast)
                    .flatMap(stop -> stop.lines().stream())
                    .toList();
        }

        List<String> markedLines() {
            return lines().stream().map(NarratedLine::text).filter(text -> text.startsWith(LABEL)).toList();
        }
    }
}

package org.tasktelemetry.matchsimulator.summary.analysis;

import java.util.List;

import org.tasktelemetry.matchsimulator.coach.config.StylePrudenceScale;
import org.tasktelemetry.matchsimulator.coach.reading.LineupReader;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.team.Team;

final class SideLineupReader {

    private final LineupReader lineupReader;

    SideLineupReader() {
        StylePrudenceScale styleScale = StylePrudenceScale.defaults();
        this.lineupReader = new LineupReader(styleScale);
    }

    SideLineup read(MatchSide side, Team team, List<MatchEvent> events) {
        List<MatchEvent> playedEvents = PlayedEvents.of(events);
        SectorTimeline timeline = SectorTimeline.read(lineupReader, side, team, playedEvents);
        return timeline.lineup();
    }
}

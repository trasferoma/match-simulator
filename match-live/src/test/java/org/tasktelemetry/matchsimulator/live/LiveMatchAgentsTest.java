package org.tasktelemetry.matchsimulator.live;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import org.tasktelemetry.matchsimulator.engine.agents.AgentMatchEngine;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.config.agents.AgentEngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.narration.ReferenceChronicle;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.MatchSummaryCalculator;

class LiveMatchAgentsTest {

    @Test
    void twoAutomaticCoachesPlayAWholeMatchAndItsSummaryIsAnalysed() {
        PreparedMatch prepared = ReferenceChronicle.prepare(ReferenceChronicle.homeTeamFile(),
                ReferenceChronicle.awayTeamFile());
        AgentMatchEngine engine = new AgentMatchEngine(EngineConfig.defaults(), AgentEngineConfig.defaults());
        LiveMatch liveMatch = new LiveMatch(engine);

        List<MatchEvent> events = liveMatch.play(prepared, ReferenceChronicle.SEED, new SilentObserver());
        MatchSummaryCalculator calculator = MatchSummaryCalculator.withAnalysis();
        MatchSummary summary = calculator.summarize(events, prepared.home(), prepared.away());

        assertThat(events.getLast().type()).isEqualTo(EventType.MATCH_END);
        assertThat(events).extracting(MatchEvent::type)
                .contains(EventType.SUBSTITUTION, EventType.PLAYER_TIRED, EventType.PLAYER_RECOVERED);
        assertThat(summary.analysis()).isPresent();
    }
}

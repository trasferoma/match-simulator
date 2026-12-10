package org.tasktelemetry.matchsimulator.narration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.AWAY_DEFENDER;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.OPENING_SETUPS;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.TEAM_NAMES;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.InjurySeverity;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;

class InjuryPhrasesTest {

    private final Narrator narrator = Narrator.italian();

    @Test
    void eachInjurySeverityHasItsOwnWordingWithThePlayerAndTeam() {
        String light = lineFor(InjurySeverity.LIGHT);
        String medium = lineFor(InjurySeverity.MEDIUM);
        String serious = lineFor(InjurySeverity.SERIOUS);

        assertThat(light).contains("Neri", "Lupi", "lieve");
        assertThat(medium).contains("Neri", "Lupi", "media");
        assertThat(serious).contains("Neri", "Lupi", "grave");
        List<String> lines = List.of(light, medium, serious);
        assertThat(lines).doesNotHaveDuplicates();
    }

    private String lineFor(InjurySeverity severity) {
        NarrationEvents fixture = new NarrationEvents();
        MatchEvent event = fixture.addInjury(MatchSide.AWAY, AWAY_DEFENDER, severity);
        List<MatchEvent> events = fixture.list();
        NarrationContext context = new NarrationContext(events, TEAM_NAMES, OPENING_SETUPS);
        return narrator.narrateEventLine(event, context);
    }
}

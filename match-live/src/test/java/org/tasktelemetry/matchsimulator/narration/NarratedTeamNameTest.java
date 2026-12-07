package org.tasktelemetry.matchsimulator.narration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;

class NarratedTeamNameTest {

    private static final String HOME = "Monte Cassino Titans";
    private static final String AWAY = "Lilliput Dragons";
    private static final TeamNames NAMES = new TeamNames(HOME, AWAY, "Marini", "Fabbri");

    private final TeamShortNameConverter shortNameConverter = new TeamShortNameConverter();

    @Test
    void theChronicleTellsTheFullNamesOfBothTeams() {
        List<String> lines = chronicleLines();

        assertThat(lines).anyMatch(line -> line.contains(HOME));
        assertThat(lines).anyMatch(line -> line.contains(AWAY));
    }

    @Test
    void theChronicleNeverTellsTheShortNamesOfTheTeams() {
        List<String> lines = chronicleLines();

        String homeShortName = shortNameConverter.shortNameOf(HOME);
        String awayShortName = shortNameConverter.shortNameOf(AWAY);
        assertThat(lines).noneMatch(line -> line.contains(homeShortName));
        assertThat(lines).noneMatch(line -> line.contains(awayShortName));
    }

    private List<String> chronicleLines() {
        List<MatchEvent> events = ProducibleEvents.all();
        List<List<String>> blocks = Narrator.italian()
                .narrate(events, NAMES, NarrationEvents.OPENING_SETUPS, ChronicleMode.FULL);
        return blocks.stream()
                .flatMap(List::stream)
                .toList();
    }
}

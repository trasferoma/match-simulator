package org.tasktelemetry.matchsimulator.summary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.InjurySeverity;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class MatchIncidentTest {

    private final Player player = new Player("Rossi", Role.FORWARD, Player.DEFAULT_AGE,
            new PlayerAttributes(60, 60, 60, 60, 60, 60, 60, 60, 50));

    @Test
    void aSentOffIncidentKeepsTheSideAndThePlayer() {
        MatchIncident incident = new MatchIncident.SentOff(MatchSide.HOME, player);

        assertThat(incident.side()).isEqualTo(MatchSide.HOME);
        assertThat(incident.player()).isEqualTo(player);
    }

    @Test
    void anInjuredIncidentKeepsTheSideThePlayerAndTheSeverity() {
        MatchIncident.Injured incident = new MatchIncident.Injured(MatchSide.AWAY, player, InjurySeverity.MEDIUM);

        assertThat(incident.side()).isEqualTo(MatchSide.AWAY);
        assertThat(incident.player()).isEqualTo(player);
        assertThat(incident.severity()).isEqualTo(InjurySeverity.MEDIUM);
    }

    @Test
    void missingPartsAreRefused() {
        assertThatThrownBy(() -> new MatchIncident.SentOff(null, player)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new MatchIncident.SentOff(MatchSide.HOME, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new MatchIncident.Injured(MatchSide.HOME, player, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void theSummaryKeepsTheIncidentsAsAnUnmodifiableCopy() {
        MatchSummary empty = new MatchSummaryCalculator().summarize(List.of());
        List<MatchIncident> incidents = new ArrayList<>();
        incidents.add(new MatchIncident.SentOff(MatchSide.HOME, player));
        MatchSummary summary = new MatchSummary(empty.goals(), empty.home(), empty.away(), null, incidents);
        incidents.clear();

        assertThat(summary.incidents()).hasSize(1);
        assertThatThrownBy(() -> summary.incidents().clear()).isInstanceOf(UnsupportedOperationException.class);
    }
}

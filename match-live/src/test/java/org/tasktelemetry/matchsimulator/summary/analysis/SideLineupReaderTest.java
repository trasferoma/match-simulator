package org.tasktelemetry.matchsimulator.summary.analysis;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class SideLineupReaderTest {

    private static final Deployment FOUR_FOUR_TWO = new Deployment(4, 4, 2);

    private final SideLineupReader reader = new SideLineupReader();
    private final Team home = AnalysisTestEvents.team("H", PlayStyle.POSSESSION);
    private final Team away = AnalysisTestEvents.team("A", PlayStyle.BALANCED);

    @Test
    void aStyleChangeAndASendingOffMakeTheFinalSetupDifferentFromTheStartingOne() {
        Player defender = AnalysisTestEvents.starter(home, Role.DEFENDER, 0);
        List<MatchEvent> events = new AnalysisTestEvents()
                .elapse(600)
                .styleChange(MatchSide.HOME, PlayStyle.POSSESSION, PlayStyle.DEFENSIVE)
                .elapse(600)
                .incident(EventType.RED_CARD, MatchSide.HOME, defender)
                .elapse(60)
                .list();

        SideLineup lineup = reader.read(MatchSide.HOME, home, events);

        assertThat(lineup.start()).isEqualTo(new FieldSetup(FOUR_FOUR_TWO, PlayStyle.POSSESSION));
        assertThat(lineup.end()).isEqualTo(new FieldSetup(new Deployment(3, 4, 2), PlayStyle.DEFENSIVE));
        assertThat(lineup.hasChanged()).isTrue();
    }

    @Test
    void aSideWhoseSetupNeverChangedEndsAsItStartedWhateverTheOpponentDoes() {
        Player opponentDefender = AnalysisTestEvents.starter(away, Role.DEFENDER, 0);
        List<MatchEvent> events = new AnalysisTestEvents()
                .elapse(600)
                .styleChange(MatchSide.AWAY, PlayStyle.BALANCED, PlayStyle.ATTACKING)
                .incident(EventType.RED_CARD, MatchSide.AWAY, opponentDefender)
                .elapse(60)
                .list();

        SideLineup lineup = reader.read(MatchSide.HOME, home, events);

        assertThat(lineup.start()).isEqualTo(new FieldSetup(FOUR_FOUR_TWO, PlayStyle.POSSESSION));
        assertThat(lineup.end()).isEqualTo(lineup.start());
        assertThat(lineup.hasChanged()).isFalse();
    }
}

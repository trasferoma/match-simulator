package org.tasktelemetry.matchsimulator.narration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.AWAY_FORWARD;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.AWAY_GOALKEEPER;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.HOME_FORWARD;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.OPENING_SETUPS;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.TEAM_NAMES;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.knockout.ShootoutKickOutcome;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.team.Player;

class KnockoutNarrationTest {

    private static final int SENTENCE_LINE = 1;
    private static final int SECONDS_IN_EXTRA_TIME = 600;
    private static final MatchTime AT_THE_END_OF_EXTRA_TIME = new MatchTime(MatchPeriod.EXTRA_TIME_SECOND_HALF,
            SECONDS_IN_EXTRA_TIME);

    private final Narrator narrator = Narrator.italian();
    private final NarrationEvents fixture = new NarrationEvents();

    @Test
    void everyExtraTimeAndShootoutEventHasASentenceWithoutPlaceholders() {
        addNoPlayersEvent(EventType.REGULATION_TIME_END);
        addNoPlayersEvent(EventType.EXTRA_TIME_START);
        addNoPlayersEvent(EventType.EXTRA_TIME_FIRST_HALF_END);
        addNoPlayersEvent(EventType.EXTRA_TIME_SECOND_HALF_START);
        addNoPlayersEvent(EventType.EXTRA_TIME_END);
        addNoPlayersEvent(EventType.SHOOTOUT_START);

        List<String> sentences = narrateSentences();

        assertThat(sentences).hasSize(6);
        assertThat(sentences).allSatisfy(sentence -> assertThat(sentence).doesNotContain("{", "}"));
    }

    @Test
    void aShootoutKickNamesTheTakerTheGoalkeeperTheKickNumberAndTheSeriesScore() {
        addKick(HOME_FORWARD, MatchSide.HOME, ShootoutKickOutcome.SCORED, 1, 0, 1);
        addKick(AWAY_FORWARD, MatchSide.AWAY, ShootoutKickOutcome.SAVED, 1, 0, 1);

        List<String> sentences = narrateSentences();

        assertThat(sentences.get(0)).contains("Rossi", "Gialli", "1-0", "1");
        assertThat(sentences.get(1)).contains("Verdi", "1-0");
        assertThat(sentences).allSatisfy(sentence -> assertThat(sentence).doesNotContain("{", "}"));
    }

    @Test
    void theOutcomeOfTheKickChangesTheKeyOfThePhrase() {
        addKick(HOME_FORWARD, MatchSide.HOME, ShootoutKickOutcome.SCORED, 1, 0, 1);
        addKick(HOME_FORWARD, MatchSide.HOME, ShootoutKickOutcome.SAVED, 1, 0, 2);
        addKick(HOME_FORWARD, MatchSide.HOME, ShootoutKickOutcome.OFF_TARGET, 1, 0, 3);
        PhraseKeys keys = new PhraseKeys();

        List<String> keysOfTheKicks = fixture.list().stream().map(keys::keyOf).toList();

        assertThat(keysOfTheKicks).containsExactly("SHOOTOUT_KICK.SCORED.WITH_SECONDARY",
                "SHOOTOUT_KICK.SAVED.WITH_SECONDARY", "SHOOTOUT_KICK.OFF_TARGET.WITH_SECONDARY");
    }

    @Test
    void theMatchEndAfterTheShootoutNamesTheSideThatGoesThroughFromTheSeriesScore() {
        addKick(HOME_FORWARD, MatchSide.HOME, ShootoutKickOutcome.SCORED, 1, 0, 1);
        addKick(AWAY_FORWARD, MatchSide.AWAY, ShootoutKickOutcome.SAVED, 1, 0, 1);
        addNoPlayersEvent(EventType.MATCH_END);

        List<String> sentences = narrateSentences();

        assertThat(sentences.get(2)).contains("Aquile").doesNotContain("{", "}");
    }

    @Test
    void theMatchEndAfterTheShootoutNamesTheAwaySideWhenItLeads() {
        addKick(HOME_FORWARD, MatchSide.HOME, ShootoutKickOutcome.OFF_TARGET, 0, 0, 1);
        addKick(AWAY_FORWARD, MatchSide.AWAY, ShootoutKickOutcome.SCORED, 0, 1, 1);
        addNoPlayersEvent(EventType.MATCH_END);

        List<String> sentences = narrateSentences();

        assertThat(sentences.get(2)).contains("Lupi");
    }

    @Test
    void theMatchEndWithoutAShootoutKeepsTheOrdinaryPhrase() {
        addNoPlayersEvent(EventType.MATCH_END);

        List<String> sentences = narrateSentences();

        assertThat(sentences.get(0)).doesNotContain("rigor", "{", "}");
    }

    private void addNoPlayersEvent(EventType type) {
        fixture.add(AT_THE_END_OF_EXTRA_TIME, type, MatchSide.HOME, ZoneRole.MIDFIELD, Participants.nobody(),
                EventDetail.none());
    }

    private void addKick(Player taker, MatchSide side,
            ShootoutKickOutcome outcome, int homeScore, int awayScore, int kickNumber) {
        Participants participants = Participants.of(taker, side, AWAY_GOALKEEPER, side.opposite());
        EventDetail detail = EventDetail.shootoutKick(outcome, homeScore, awayScore, kickNumber);
        fixture.add(AT_THE_END_OF_EXTRA_TIME, EventType.SHOOTOUT_KICK, side, ZoneRole.OPPONENT_BOX, participants,
                detail);
    }

    private List<String> narrateSentences() {
        List<List<String>> blocks = narrator.narrate(fixture.list(), TEAM_NAMES, OPENING_SETUPS, ChronicleMode.FULL);
        return blocks.stream().map(block -> block.get(SENTENCE_LINE)).toList();
    }
}

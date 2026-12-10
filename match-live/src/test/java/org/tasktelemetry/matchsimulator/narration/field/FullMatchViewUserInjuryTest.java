package org.tasktelemetry.matchsimulator.narration.field;

import static org.assertj.core.api.Assertions.assertThat;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.AWAY_DEFENDER;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.HOME_BENCH;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.HOME_MIDFIELDER;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.OPENING_SETUPS;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.TEAM_NAMES;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.message.UserMessages;
import org.tasktelemetry.matchsimulator.narration.NarrationEvents;
import org.tasktelemetry.matchsimulator.narration.Narrator;
import org.tasktelemetry.matchsimulator.narration.PitchDrawing;
import org.tasktelemetry.matchsimulator.narration.UserInjuryMarker;
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat;

class FullMatchViewUserInjuryTest {

    private static final Duration AFTER_GOAL_PAUSE = Duration.ofMillis(3500);
    private static final Duration USER_INJURY_PAUSE = Duration.ofMillis(2750);
    private static final Deployment DEPLOYMENT = new Deployment(4, 4, 2);
    private static final String MARKED = "marked";
    private static final String LINE = "line";
    private static final String WAIT = "wait";

    private final NarrationEvents fixture = new NarrationEvents();
    private final RecordingListener listener = new RecordingListener();

    @Test
    void anInjuryAndItsForcedChangeAreMarkedAndFollowedByASingleWaitAfterTheChange() {
        fixture.add(EventType.INJURY, MatchSide.HOME, HOME_MIDFIELDER);
        forcedChange(MatchSide.HOME);

        deliverToTheHomeUser(fixture.list());

        assertThat(outline()).containsExactly(MARKED, MARKED, WAIT);
    }

    @Test
    void aGoalkeeperWithoutASubstituteWaitsOnceAfterTheRepair() {
        fixture.add(EventType.INJURY, MatchSide.HOME, HOME_MIDFIELDER);
        forcedChange(MatchSide.HOME);
        lineupRepair(ChangeReason.MAKESHIFT_GOALKEEPER);

        deliverToTheHomeUser(fixture.list());

        assertThat(outline()).containsExactly(MARKED, MARKED, LINE, WAIT);
    }

    @Test
    void anInjuryWithOnlyRepairsWaitsOnceAfterTheLastRepair() {
        fixture.add(EventType.INJURY, MatchSide.HOME, HOME_MIDFIELDER);
        lineupRepair(ChangeReason.EMPTIED_SECTOR);
        lineupRepair(ChangeReason.EMPTIED_SECTOR);

        deliverToTheHomeUser(fixture.list());

        assertThat(outline()).containsExactly(MARKED, LINE, LINE, WAIT);
    }

    @Test
    void anInjuryWithoutChangeNorRepairWaitsRightAfterItsLine() {
        fixture.add(EventType.INJURY, MatchSide.HOME, HOME_MIDFIELDER);

        deliverToTheHomeUser(fixture.list());

        assertThat(outline()).containsExactly(MARKED, WAIT);
    }

    @Test
    void theWaitComesBeforeTheSuspensionThatFollowsTheInjury() {
        fixture.add(EventType.INJURY, MatchSide.HOME, HOME_MIDFIELDER);
        matchSuspended();

        deliverToTheHomeUser(fixture.list());

        assertThat(outline()).containsExactly(MARKED, WAIT, LINE);
    }

    @Test
    void theWaitComesBeforeAnUnrelatedEventDeliveredWithTheGroup() {
        fixture.add(EventType.INJURY, MatchSide.HOME, HOME_MIDFIELDER);
        forcedChange(MatchSide.HOME);
        voluntaryChange();

        deliverToTheHomeUser(fixture.list());

        assertThat(outline()).containsExactly(MARKED, MARKED, WAIT, LINE);
    }

    @Test
    void anOpponentInjuryAndAVoluntaryChangeKeepTheirBeatsAsBefore() {
        fixture.add(EventType.INJURY, MatchSide.AWAY, AWAY_DEFENDER);
        voluntaryChange();
        List<MatchEvent> events = fixture.list();

        deliverToTheHomeUser(events);

        assertThat(outline()).containsExactly(LINE, LINE);
        assertThat(listener.beats()).isEqualTo(beatsWithoutUserSide(events));
    }

    @Test
    void withoutAUserSideTheUserInjuryBeatsAreTheOnesOfBefore() {
        fixture.add(EventType.INJURY, MatchSide.HOME, HOME_MIDFIELDER);
        forcedChange(MatchSide.HOME);
        List<MatchEvent> events = fixture.list();
        FullMatchView view = newView(Optional.empty(), listener);

        view.eventsHappened(events);

        assertThat(outline()).containsExactly(LINE, LINE);
        assertThat(listener.beats()).isEqualTo(beatsWithoutUserSide(events));
    }

    private List<HighlightBeat> beatsWithoutUserSide(List<MatchEvent> events) {
        RecordingListener plain = new RecordingListener();
        FullMatchView.Opening opening = opening();
        FullMatchView view = new FullMatchView(wording(), opening, this::scenesOf, pace(), plain);
        view.eventsHappened(events);
        return plain.beats();
    }

    private void deliverToTheHomeUser(List<MatchEvent> events) {
        FullMatchView view = newView(Optional.of(MatchSide.HOME), listener);
        view.eventsHappened(events);
    }

    private FullMatchView newView(Optional<MatchSide> userSide, FullMatchListener target) {
        UserMessages messages = UserMessages.italian();
        UserInjuryMarker marker = new UserInjuryMarker(userSide, messages);
        return new FullMatchView(wording(), opening(), this::scenesOf, pace(), target, marker);
    }

    private FullMatchView.Opening opening() {
        return new FullMatchView.Opening(TEAM_NAMES, OPENING_SETUPS);
    }

    private FullMatchView.Wording wording() {
        UserMessages messages = UserMessages.italian();
        PitchDrawing pitchDrawing = new PitchDrawing(messages);
        Narrator narrator = Narrator.italian();
        PossessionWording possessionWording = PossessionWording.italian();
        return new FullMatchView.Wording(narrator, pitchDrawing, possessionWording);
    }

    private FullMatchView.Pace pace() {
        return new FullMatchView.Pace(FieldPace.defaults(), AFTER_GOAL_PAUSE, USER_INJURY_PAUSE);
    }

    private List<PitchScene> scenesOf(List<MatchEvent> events) {
        PitchScene scene = new PitchScene(List.of(), new PitchPoint(0.5, 0.5), Optional.empty());
        return IntStream.rangeClosed(0, events.size())
                .mapToObj(index -> scene)
                .toList();
    }

    private void forcedChange(MatchSide side) {
        EventDetail detail = EventDetail.lineupChange(Role.MIDFIELDER, ChangeReason.INJURY, DEPLOYMENT, DEPLOYMENT);
        Participants players = NarrationEvents.participantsOf(HOME_MIDFIELDER, HOME_BENCH);
        fixture.add(EventType.SUBSTITUTION, side, ZoneRole.MIDFIELD, players, detail);
    }

    private void voluntaryChange() {
        ChangeReason reason = ChangeReason.MANAGER_DECISION;
        EventDetail detail = EventDetail.lineupChange(Role.MIDFIELDER, reason, DEPLOYMENT, DEPLOYMENT);
        Participants players = Participants.of(HOME_MIDFIELDER, MatchSide.HOME, HOME_BENCH, MatchSide.HOME);
        fixture.add(EventType.SUBSTITUTION, MatchSide.HOME, ZoneRole.MIDFIELD, players, detail);
    }

    private void lineupRepair(ChangeReason reason) {
        EventDetail detail = EventDetail.lineupChange(Role.DEFENDER, reason, DEPLOYMENT, DEPLOYMENT);
        Participants player = NarrationEvents.participantsOf(HOME_MIDFIELDER);
        fixture.add(EventType.PLAYER_MOVED, MatchSide.HOME, ZoneRole.MIDFIELD, player, detail);
    }

    private void matchSuspended() {
        Score score = new Score(1, 4);
        EventDetail detail = EventDetail.suspension(MatchSide.HOME, score, score);
        Participants nobody = Participants.nobody();
        fixture.add(EventType.MATCH_SUSPENDED, MatchSide.HOME, ZoneRole.MIDFIELD, nobody, detail);
    }

    private List<String> outline() {
        return listener.beats().stream()
                .map(this::outlineOf)
                .flatMap(Optional::stream)
                .toList();
    }

    private Optional<String> outlineOf(HighlightBeat beat) {
        return switch (beat) {
            case HighlightBeat.Show show -> Optional.of(show.text().startsWith("INFORTUNIO. ") ? MARKED : LINE);
            case HighlightBeat.Wait wait when USER_INJURY_PAUSE.equals(wait.duration()) -> Optional.of(WAIT);
            default -> Optional.empty();
        };
    }

    private static final class RecordingListener implements FullMatchListener {

        private final List<HighlightBeat> beats = new ArrayList<>();

        @Override
        public void beatsReady(List<HighlightBeat> delivered) {
            beats.addAll(delivered);
        }

        @Override
        public void matchFinished() {
        }

        @Override
        public void matchPaused() {
        }

        List<HighlightBeat> beats() {
            return beats;
        }
    }
}

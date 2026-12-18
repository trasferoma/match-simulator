package org.tasktelemetry.matchsimulator.narration.field;

import static org.assertj.core.api.Assertions.assertThat;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.AWAY_GOALKEEPER;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.HOME_BENCH;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.HOME_FORWARD;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.HOME_MIDFIELDER;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.OPENING_SETUPS;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.TEAM_NAMES;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.GoalContext;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason;
import org.tasktelemetry.matchsimulator.engine.knockout.ShootoutKickOutcome;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.message.UserMessages;
import org.tasktelemetry.matchsimulator.narration.NarrationContext;
import org.tasktelemetry.matchsimulator.narration.NarrationEvents;
import org.tasktelemetry.matchsimulator.narration.Narrator;
import org.tasktelemetry.matchsimulator.narration.PitchDrawing;
import org.tasktelemetry.matchsimulator.narration.PitchView;
import org.tasktelemetry.matchsimulator.narration.UserInjuryMarker;
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat;

class FullMatchViewTest {

    private static final Duration AFTER_GOAL_PAUSE = Duration.ofMillis(3500);
    private static final Duration MINIMUM_MOVE = Duration.ofMillis(220);
    private static final Duration SET_PIECE_PAUSE = Duration.ofMillis(1200);
    private static final Duration MOVE_OF_TWENTY_SECONDS = Duration.ofMillis(560);
    private static final Duration SHOOTOUT_STEP_PAUSE = Duration.ofMillis(1700);
    private static final int PREPARATION_TAG = 77;
    private static final String LOOSE_BALL = "Palla libera";
    private static final String BEATS = "beats";
    private static final String FINISHED = "finished";
    private static final String PAUSED = "paused";

    private final Narrator narrator = Narrator.italian();
    private final PitchDrawing pitchDrawing = new PitchDrawing(UserMessages.italian());
    private final NarrationEvents fixture = new NarrationEvents();
    private final RecordingListener listener = new RecordingListener();
    private final List<List<MatchEvent>> requestedEvents = new ArrayList<>();

    @Test
    void aPassShowsTheLooseBallAndTheFieldMovesForTheProportionalDuration() {
        fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        List<MatchEvent> events = fixture.list();
        FullMatchView view = newView(listener);

        view.eventsHappened(events);

        assertThat(listener.beats()).containsExactly(
                new HighlightBeat.FieldShown(taggedScene(0)),
                expectedPossession(events, 0, LOOSE_BALL),
                new HighlightBeat.FieldMove(taggedScene(1), MOVE_OF_TWENTY_SECONDS));
        assertThat(listener.deliveries()).hasSize(1);
    }

    @Test
    void anActionShowsWhoHoldsTheBallAndNotTheNarratedLine() {
        fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        List<MatchEvent> events = fixture.list();
        FullMatchView view = new FullMatchView(wording(), new FullMatchView.Opening(TEAM_NAMES, OPENING_SETUPS),
                this::scenesWithTheMidfielderHoldingTheBall, pace(), listener);

        view.eventsHappened(events);

        List<HighlightBeat.Possession> possessions = possessionsOf(listener.beats());
        assertThat(possessions).containsExactly(expectedPossession(events, 0, "Bianchi (centrocampista)"));
        assertThat(listener.beats()).noneMatch(HighlightBeat.Show.class::isInstance);
    }

    @Test
    void aStoppedGameShowsTheNarratedLineAndNoPossession() {
        fixture.add(EventType.KICK_OFF, MatchSide.HOME, ZoneRole.MIDFIELD, Participants.nobody(), EventDetail.none());
        List<MatchEvent> events = fixture.list();
        FullMatchView view = newView(listener);

        view.eventsHappened(events);

        assertThat(listener.beats()).contains(expectedShow(events, 0));
        assertThat(possessionsOf(listener.beats())).isEmpty();
    }

    @Test
    void aGoalIsFollowedByItsContextLineAndByTheLongPause() {
        fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        Participants scorerAndCrosser = NarrationEvents.participantsOf(HOME_FORWARD, HOME_MIDFIELDER);
        EventDetail goal = NarrationEvents.goalDetail(GoalContext.TAKES_THE_LEAD);
        fixture.add(NarrationEvents.firstHalf(40), EventType.GOAL, MatchSide.HOME, ZoneRole.OPPONENT_BOX,
                scorerAndCrosser, goal);
        List<MatchEvent> events = fixture.list();
        FullMatchView view = newView(listener);

        view.eventsHappened(events);

        HighlightBeat.Show goalShow = expectedShow(events, 1);
        HighlightBeat.Show contextShow = expectedGoalContextShow(events, 1);
        assertThat(contextShow.text()).isNotEqualTo(goalShow.text());
        assertThat(listener.beats()).containsExactly(
                new HighlightBeat.FieldShown(taggedScene(0)),
                expectedPossession(events, 0, LOOSE_BALL),
                new HighlightBeat.FieldMove(taggedScene(1), MOVE_OF_TWENTY_SECONDS),
                goalShow,
                new HighlightBeat.FieldMove(taggedScene(2), MOVE_OF_TWENTY_SECONDS),
                contextShow,
                new HighlightBeat.Wait(AFTER_GOAL_PAUSE));
        assertThat(goalShow.view().score().home()).isEqualTo(1);
    }

    @Test
    void aGoalWithoutAContextLineIsFollowedDirectlyByTheLongPause() {
        Participants scorerAndCrosser = NarrationEvents.participantsOf(HOME_FORWARD, HOME_MIDFIELDER);
        EventDetail goal = NarrationEvents.goalDetail(GoalContext.EXTENDS_THE_LEAD);
        fixture.add(NarrationEvents.firstHalf(40), EventType.GOAL, MatchSide.HOME, ZoneRole.OPPONENT_BOX,
                scorerAndCrosser, goal);
        List<MatchEvent> events = fixture.list();
        FullMatchView view = newView(listener);

        view.eventsHappened(events);

        assertThat(listener.beats()).containsExactly(
                new HighlightBeat.FieldShown(taggedScene(0)),
                expectedShow(events, 0),
                new HighlightBeat.FieldMove(taggedScene(1), MOVE_OF_TWENTY_SECONDS),
                new HighlightBeat.Wait(AFTER_GOAL_PAUSE));
    }

    @Test
    void aDecisiveSetPieceFirstMovesToItsPreparationAndHoldsItBeforeTheEventLine() {
        fixture.add(EventType.CORNER_KICK, MatchSide.HOME, HOME_MIDFIELDER);
        List<MatchEvent> events = fixture.list();
        FullMatchView view = viewPreparing(events, true);

        view.eventsHappened(events);

        assertThat(listener.beats()).containsExactly(
                new HighlightBeat.FieldShown(taggedScene(0)),
                new HighlightBeat.FieldMove(taggedScene(PREPARATION_TAG), MOVE_OF_TWENTY_SECONDS),
                new HighlightBeat.Wait(SET_PIECE_PAUSE),
                expectedShow(events, 0),
                new HighlightBeat.FieldMove(taggedScene(1), MOVE_OF_TWENTY_SECONDS));
    }

    @Test
    void aRoutineSetPieceMovesQuicklyToItsPreparationWithoutAnyPause() {
        fixture.add(EventType.GOAL_KICK, MatchSide.HOME, HOME_MIDFIELDER);
        List<MatchEvent> events = fixture.list();
        FullMatchView view = viewPreparing(events, false);

        view.eventsHappened(events);

        assertThat(listener.beats()).containsExactly(
                new HighlightBeat.FieldShown(taggedScene(0)),
                new HighlightBeat.FieldMove(taggedScene(PREPARATION_TAG), MINIMUM_MOVE),
                expectedShow(events, 0),
                new HighlightBeat.FieldMove(taggedScene(1), MOVE_OF_TWENTY_SECONDS));
    }

    @Test
    void aShootoutKickIsFollowedByTheShootoutStepPauseBeforeTheNextEvent() {
        Participants taker = Participants.of(HOME_FORWARD, MatchSide.HOME, AWAY_GOALKEEPER, MatchSide.AWAY);
        EventDetail kick = EventDetail.shootoutKick(ShootoutKickOutcome.SCORED, 1, 0, 1);
        fixture.add(EventType.SHOOTOUT_KICK, MatchSide.HOME, ZoneRole.OPPONENT_BOX, taker, kick);
        List<MatchEvent> events = withDurations(fixture.list(), 0);
        FullMatchView view = viewWithShootoutStepPause();

        view.eventsHappened(events);

        assertThat(listener.beats()).containsExactly(
                new HighlightBeat.FieldShown(taggedScene(0)),
                expectedShow(events, 0),
                new HighlightBeat.FieldMove(taggedScene(1), MINIMUM_MOVE),
                new HighlightBeat.Wait(SHOOTOUT_STEP_PAUSE));
    }

    @Test
    void anEventOfZeroSecondsMovesForTheMinimumAndALongOneForTheMaximum() {
        fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        List<MatchEvent> shortAndLong = withDurations(fixture.list(), 0, 90);
        FullMatchView view = newView(listener);

        view.eventsHappened(shortAndLong);

        List<Duration> moves = moveDurationsOf(listener.beats());
        assertThat(moves).containsExactly(Duration.ofMillis(220), Duration.ofMillis(1300));
    }

    @Test
    void aSubstitutionMovesTheFieldToTheSceneWithThePlayerWhoComesOn() {
        Deployment deployment = new Deployment(4, 4, 2);
        EventDetail lineup = EventDetail.lineupChange(Role.MIDFIELDER, ChangeReason.MANAGER_DECISION, deployment,
                deployment);
        Participants substituted = Participants.of(HOME_MIDFIELDER, MatchSide.HOME, HOME_BENCH, MatchSide.HOME);
        fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        fixture.add(EventType.SUBSTITUTION, MatchSide.HOME, ZoneRole.MIDFIELD, substituted, lineup);
        List<MatchEvent> events = fixture.list();
        FullMatchView view = new FullMatchView(wording(), new FullMatchView.Opening(TEAM_NAMES,
                OPENING_SETUPS), this::scenesWithTheSubstitutionAtIndexOne, pace(), listener);

        view.eventsHappened(events);

        FieldPlayer comingOn = new FieldPlayer(HOME_BENCH, MatchSide.HOME);
        FieldPlayer goingOff = new FieldPlayer(HOME_MIDFIELDER, MatchSide.HOME);
        List<HighlightBeat.FieldMove> moves = movesOf(listener.beats());
        assertThat(moves).hasSize(2);
        assertThat(moves.get(0).scene().positionOf(goingOff)).isPresent();
        assertThat(moves.get(1).scene().positionOf(comingOn)).isPresent();
        assertThat(moves.get(1).scene().positionOf(goingOff)).isEmpty();
        assertThat(listener.beats()).contains(expectedShow(events, 1));
    }

    @Test
    void successiveDeliveriesDoNotRepeatStepsAndReadTheScenesByGlobalIndex() {
        fixture.add(EventType.KICK_OFF, MatchSide.HOME, ZoneRole.MIDFIELD, Participants.nobody(), EventDetail.none());
        fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        List<MatchEvent> events = fixture.list();
        FullMatchView view = newView(listener);

        view.eventsHappened(events.subList(0, 1));
        view.eventsHappened(events.subList(1, 3));
        view.eventsHappened(events.subList(3, 4));

        List<Integer> requestedSizes = requestedEvents.stream().map(List::size).toList();
        assertThat(requestedSizes).containsExactly(1, 3, 4);
        assertThat(requestedEvents).allSatisfy(requested -> assertThat(requested.get(0)).isEqualTo(events.get(0)));
        assertThat(listener.deliveries()).hasSize(3);
        assertThat(listener.beats().stream().filter(HighlightBeat.FieldShown.class::isInstance)).hasSize(1);
        assertThat(listener.beats().stream().filter(HighlightBeat.FieldHidden.class::isInstance)).isEmpty();
        RecordingListener allAtOnce = new RecordingListener();
        newView(allAtOnce).eventsHappened(events);
        assertThat(listener.beats()).isEqualTo(allAtOnce.beats());
    }

    @Test
    void anEmptyDeliveryProducesNoSteps() {
        FullMatchView view = newView(listener);

        view.eventsHappened(List.of());

        assertThat(listener.calls()).isEmpty();
    }

    @Test
    void theCatchUpForAPauseOnlyAnnouncesThePauseAndTheMatchGoesOnFromTheSameScene() {
        fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        List<MatchEvent> events = fixture.list();
        FullMatchView view = newView(listener);
        view.eventsHappened(events.subList(0, 1));
        int beatsBeforeThePause = listener.beats().size();

        view.catchUpForPause();

        assertThat(listener.calls()).containsExactly(BEATS, PAUSED);
        assertThat(listener.beats()).hasSize(beatsBeforeThePause);

        view.eventsHappened(events.subList(1, 2));

        List<HighlightBeat> afterThePause = listener.deliveries().get(1);
        assertThat(afterThePause).containsExactly(expectedPossession(events, 1, LOOSE_BALL),
                new HighlightBeat.FieldMove(taggedScene(2), MOVE_OF_TWENTY_SECONDS));
    }

    @Test
    void theEndOfTheMatchIsAnnouncedOnce() {
        fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        FullMatchView view = newView(listener);
        view.eventsHappened(fixture.list());

        view.matchFinished();

        assertThat(listener.calls()).containsExactly(BEATS, FINISHED);
    }

    private FullMatchView newView(FullMatchListener target) {
        FullMatchView.Opening opening = new FullMatchView.Opening(TEAM_NAMES, OPENING_SETUPS);
        return new FullMatchView(wording(), opening, this::taggedScenesOf, pace(), target);
    }

    private FullMatchView viewPreparing(List<MatchEvent> events, boolean decisive) {
        FullMatchView.Opening opening = new FullMatchView.Opening(TEAM_NAMES, OPENING_SETUPS);
        SetPiecePreparation preparation = new SetPiecePreparation(taggedScene(PREPARATION_TAG), decisive);
        SetPiecePreparations preparations = new SetPiecePreparations(Map.of(events.get(0).order(), preparation));
        FullMatchView.Pace pace = new FullMatchView.Pace(FieldPace.defaults(), AFTER_GOAL_PAUSE, Duration.ZERO,
                SET_PIECE_PAUSE);
        return new FullMatchView(wording(), opening, this::taggedScenesOf, pace, listener, noInjuryMarker(),
                (happened, scenes) -> preparations);
    }

    private FullMatchView viewWithShootoutStepPause() {
        FullMatchView.Opening opening = new FullMatchView.Opening(TEAM_NAMES, OPENING_SETUPS);
        FullMatchView.Pace pace = new FullMatchView.Pace(FieldPace.defaults(), AFTER_GOAL_PAUSE, Duration.ZERO,
                Duration.ZERO, SHOOTOUT_STEP_PAUSE);
        return new FullMatchView(wording(), opening, this::taggedScenesOf, pace, listener);
    }

    private UserInjuryMarker noInjuryMarker() {
        Optional<MatchSide> noUserSide = Optional.empty();
        return new UserInjuryMarker(noUserSide, UserMessages.italian());
    }

    private FullMatchView.Wording wording() {
        return new FullMatchView.Wording(narrator, pitchDrawing, PossessionWording.italian());
    }

    private List<PitchScene> scenesWithTheMidfielderHoldingTheBall(List<MatchEvent> events) {
        FieldPlayer holder = new FieldPlayer(HOME_MIDFIELDER, MatchSide.HOME);
        PlayerSpot spot = new PlayerSpot(holder, new PitchPoint(0.5, 0.5));
        PitchScene scene = new PitchScene(List.of(spot), new PitchPoint(0.5, 0.5), Optional.of(holder));
        return IntStream.rangeClosed(0, events.size())
                .mapToObj(index -> scene)
                .toList();
    }

    private HighlightBeat.Possession expectedPossession(List<MatchEvent> events, int index, String text) {
        NarrationContext context = new NarrationContext(events, TEAM_NAMES, OPENING_SETUPS);
        MatchEvent event = events.get(index);
        PitchView view = pitchDrawing.view(event, context.scoreAfter(event), context.setupsAfter(event));
        return new HighlightBeat.Possession(view, text);
    }

    private List<HighlightBeat.Possession> possessionsOf(List<HighlightBeat> beats) {
        return beats.stream()
                .filter(HighlightBeat.Possession.class::isInstance)
                .map(HighlightBeat.Possession.class::cast)
                .toList();
    }

    private FullMatchView.Pace pace() {
        return new FullMatchView.Pace(FieldPace.defaults(), AFTER_GOAL_PAUSE);
    }

    private List<PitchScene> taggedScenesOf(List<MatchEvent> events) {
        requestedEvents.add(events);
        return IntStream.rangeClosed(0, events.size())
                .mapToObj(FullMatchViewTest::taggedScene)
                .toList();
    }

    private List<PitchScene> scenesWithTheSubstitutionAtIndexOne(List<MatchEvent> events) {
        FieldPlayer goingOff = new FieldPlayer(HOME_MIDFIELDER, MatchSide.HOME);
        FieldPlayer comingOn = new FieldPlayer(HOME_BENCH, MatchSide.HOME);
        return IntStream.rangeClosed(0, events.size())
                .mapToObj(index -> sceneWith(index <= 1 ? goingOff : comingOn))
                .toList();
    }

    private static PitchScene sceneWith(FieldPlayer player) {
        PlayerSpot spot = new PlayerSpot(player, new PitchPoint(0.5, 0.5));
        return new PitchScene(List.of(spot), new PitchPoint(0.5, 0.5), Optional.empty());
    }

    private static PitchScene taggedScene(int index) {
        PitchPoint ball = new PitchPoint(index / 100.0, 0.5);
        return new PitchScene(List.of(), ball, Optional.empty());
    }

    private HighlightBeat.Show expectedShow(List<MatchEvent> events, int index) {
        NarrationContext context = new NarrationContext(events, TEAM_NAMES, OPENING_SETUPS);
        MatchEvent event = events.get(index);
        PitchView view = pitchDrawing.view(event, context.scoreAfter(event), context.setupsAfter(event));
        String fieldLine = pitchDrawing.draw(view, TEAM_NAMES) + " " + view.time().display();
        String text = narrator.narrateEventLine(event, context);
        return new HighlightBeat.Show(fieldLine, view, text);
    }

    private HighlightBeat.Show expectedGoalContextShow(List<MatchEvent> events, int index) {
        NarrationContext context = new NarrationContext(events, TEAM_NAMES, OPENING_SETUPS);
        HighlightBeat.Show eventShow = expectedShow(events, index);
        String contextText = narrator.narrateGoalContextLine(events.get(index), context).orElseThrow();
        return new HighlightBeat.Show(eventShow.fieldLine(), eventShow.view(), contextText);
    }

    private List<MatchEvent> withDurations(List<MatchEvent> events, int... seconds) {
        return IntStream.range(0, events.size())
                .mapToObj(index -> withDuration(events.get(index), seconds[index]))
                .toList();
    }

    private MatchEvent withDuration(MatchEvent event, int seconds) {
        return new MatchEvent(event.order(), event.time(), event.type(), event.side(), event.zoneRole(),
                event.ball(), event.phase(), event.participants(), seconds, event.detail());
    }

    private List<HighlightBeat.FieldMove> movesOf(List<HighlightBeat> beats) {
        return beats.stream()
                .filter(HighlightBeat.FieldMove.class::isInstance)
                .map(HighlightBeat.FieldMove.class::cast)
                .toList();
    }

    private List<Duration> moveDurationsOf(List<HighlightBeat> beats) {
        return movesOf(beats).stream()
                .map(HighlightBeat.FieldMove::duration)
                .toList();
    }

    private static final class RecordingListener implements FullMatchListener {

        private final List<List<HighlightBeat>> deliveries = new ArrayList<>();
        private final List<String> calls = new ArrayList<>();

        @Override
        public void beatsReady(List<HighlightBeat> beats) {
            deliveries.add(beats);
            calls.add(BEATS);
        }

        @Override
        public void matchFinished() {
            calls.add(FINISHED);
        }

        @Override
        public void matchPaused() {
            calls.add(PAUSED);
        }

        List<List<HighlightBeat>> deliveries() {
            return deliveries;
        }

        List<HighlightBeat> beats() {
            return deliveries.stream()
                    .flatMap(List::stream)
                    .toList();
        }

        List<String> calls() {
            return calls;
        }
    }
}

package org.tasktelemetry.matchsimulator.narration.quick;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.AWAY_DEFENDER;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.AWAY_FORWARD;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.AWAY_GOALKEEPER;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.HOME_BENCH;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.HOME_FORWARD;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.HOME_MIDFIELDER;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.OPENING_SETUPS;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.TEAM_NAMES;

import java.util.ArrayList;
import java.util.List;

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
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.message.UserMessages;
import org.tasktelemetry.matchsimulator.narration.NarratedEventFilter;
import org.tasktelemetry.matchsimulator.narration.NarrationContext;
import org.tasktelemetry.matchsimulator.narration.NarrationEvents;
import org.tasktelemetry.matchsimulator.narration.Narrator;
import org.tasktelemetry.matchsimulator.narration.PitchDrawing;
import org.tasktelemetry.matchsimulator.narration.PitchView;

class QuickMatchViewTest {

    private static final int FIRST_GOAL_SECONDS = 600;
    private static final int SECOND_GOAL_SECONDS = 1200;
    private static final int THIRD_GOAL_SECONDS = 1800;

    private final Narrator narrator = Narrator.italian();
    private final NarrationEvents fixture = new NarrationEvents();
    private final RecordingQuickListener listener = new RecordingQuickListener();
    private boolean dugoutPending;

    @Test
    void aGoalOfTheUserStopsWithTheTitleTheBoardAfterTheGoalAndTheNarratedLines() {
        MatchEvent goal = homeGoal(FIRST_GOAL_SECONDS, GoalContext.TAKES_THE_LEAD);
        QuickMatchView view = newView(MatchSide.HOME);

        view.eventsHappened(List.of(goal));

        assertThat(listener.calls()).containsExactly(RecordingQuickListener.STOPPED);
        QuickStop stop = listener.stops().get(0);
        assertThat(stop.reason()).isEqualTo(QuickStopReason.GOAL);
        assertThat(stop.title()).isEqualTo("Gol");
        assertThat(stop.view().score()).isEqualTo(new Score(1, 0));
        assertThat(stop.view().time()).isEqualTo(goal.time());
        assertThat(stop.lines()).isEqualTo(linesOf(goal));
        assertThat(stop.lines()).hasSize(2);
    }

    @Test
    void theGoalOfTheOpponentStopsAsWell() {
        MatchEvent goal = awayGoal(FIRST_GOAL_SECONDS, GoalContext.TAKES_THE_LEAD);
        QuickMatchView view = newView(MatchSide.HOME);

        view.eventsHappened(List.of(goal));

        assertThat(listener.stopReasons()).containsExactly(QuickStopReason.GOAL);
        assertThat(listener.stops().get(0).view().score()).isEqualTo(new Score(0, 1));
    }

    @Test
    void aDeliveryWithNothingToStopForDoesNotCallTheListener() {
        MatchEvent pass = fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        MatchEvent opponentInjury = fixture.add(EventType.INJURY, MatchSide.AWAY, AWAY_DEFENDER);
        QuickMatchView view = newView(MatchSide.HOME);

        view.eventsHappened(List.of(pass));
        view.eventsHappened(List.of(opponentInjury));
        view.matchFinished();

        assertThat(listener.calls()).containsExactly(RecordingQuickListener.FINISHED);
    }

    @Test
    void whileTheDugoutIsRequestedAndNotOpenNoStopAppearsAndWhenItIsNotTheStopsComeBack() {
        MatchEvent firstGoal = homeGoal(FIRST_GOAL_SECONDS, GoalContext.TAKES_THE_LEAD);
        MatchEvent secondGoal = homeGoal(SECOND_GOAL_SECONDS, GoalContext.EXTENDS_THE_LEAD);
        QuickMatchView view = newView(MatchSide.HOME);
        dugoutPending = true;

        view.eventsHappened(List.of(firstGoal));

        assertThat(listener.stops()).isEmpty();

        dugoutPending = false;
        view.eventsHappened(List.of(secondGoal));

        assertThat(listener.stops()).hasSize(1);
        assertThat(listener.stops().get(0).view().score()).isEqualTo(new Score(2, 0));
    }

    @Test
    void aDeliveryWithAnInjuryAndTheSubstitutionOfTheEngineIsOneStopWithTheLinesOfBoth() {
        MatchEvent injury = fixture.add(EventType.INJURY, MatchSide.HOME, HOME_MIDFIELDER);
        MatchEvent substitution = injuryReplacement();
        List<MatchEvent> delivery = List.of(injury, substitution);
        QuickMatchView view = newView(MatchSide.HOME);

        view.eventsHappened(delivery);

        assertThat(listener.stops()).hasSize(1);
        QuickStop stop = listener.stops().get(0);
        assertThat(stop.reason()).isEqualTo(QuickStopReason.INJURY);
        assertThat(stop.title()).isEqualTo("Infortunio");
        String substitutionLine = narrator.narrateEventLine(substitution, contextOf());
        assertThat(stop.lines()).hasSize(2).contains(substitutionLine);
        assertThat(stop.lines()).isEqualTo(linesOf(injury, substitution));
        assertThat(stop.view().time()).isEqualTo(substitution.time());
    }

    @Test
    void aDismissalWithAGoalAfterItIsOneStopTitledByTheDismissal() {
        MatchEvent dismissal = fixture.add(EventType.RED_CARD, MatchSide.AWAY, ZoneRole.MIDFIELD,
                NarrationEvents.participantsOf(AWAY_DEFENDER), EventDetail.none());
        MatchEvent goal = homeGoal(FIRST_GOAL_SECONDS, GoalContext.TAKES_THE_LEAD);
        List<MatchEvent> delivery = List.of(dismissal, goal);
        QuickMatchView view = newView(MatchSide.HOME);

        view.eventsHappened(delivery);

        assertThat(listener.stops()).hasSize(1);
        QuickStop stop = listener.stops().get(0);
        assertThat(stop.reason()).isEqualTo(QuickStopReason.SENT_OFF);
        assertThat(stop.title()).isEqualTo("Espulsione");
        assertThat(stop.lines()).isEqualTo(linesOf(dismissal, goal));
        assertThat(stop.lines()).hasSize(3);
        assertThat(stop.view().score()).isEqualTo(new Score(1, 0));
    }

    @Test
    void theEndOfTheFirstHalfStopsWithItsTitle() {
        MatchEvent halfTime = fixture.add(EventType.FIRST_HALF_END, MatchSide.HOME, ZoneRole.MIDFIELD,
                Participants.nobody(), EventDetail.none());
        QuickMatchView view = newView(MatchSide.HOME);

        view.eventsHappened(List.of(halfTime));

        assertThat(listener.stops().get(0).title()).isEqualTo("Fine del primo tempo");
        assertThat(listener.stops().get(0).lines()).isEqualTo(linesOf(halfTime));
    }

    @Test
    void whenTheDugoutOpensAtHalfTimeTheEndOfTheFirstHalfDoesNotStopAndWaitsForTheCatchUp() {
        MatchEvent halfTime = fixture.add(EventType.FIRST_HALF_END, MatchSide.HOME, ZoneRole.MIDFIELD,
                Participants.nobody(), EventDetail.none());
        QuickMatchView view = newViewOpeningTheDugoutAtHalfTime(MatchSide.HOME);

        view.eventsHappened(List.of(halfTime));

        assertThat(listener.stops()).isEmpty();

        view.catchUpForPause();

        assertThat(listener.chronicles().get(0).lines()).isEqualTo(linesOf(halfTime));
    }

    @Test
    void successiveStopsKeepTheScoreOfTheWholeMatch() {
        MatchEvent firstGoal = homeGoal(FIRST_GOAL_SECONDS, GoalContext.TAKES_THE_LEAD);
        MatchEvent equaliser = awayGoal(SECOND_GOAL_SECONDS, GoalContext.EQUALISER);
        MatchEvent thirdGoal = homeGoal(THIRD_GOAL_SECONDS, GoalContext.TAKES_THE_LEAD);
        QuickMatchView view = newView(MatchSide.HOME);

        view.eventsHappened(List.of(firstGoal));
        view.eventsHappened(List.of(equaliser));
        view.eventsHappened(List.of(thirdGoal));

        List<Score> scores = listener.stops().stream()
                .map(stop -> stop.view().score())
                .toList();
        assertThat(scores).containsExactly(new Score(1, 0), new Score(1, 1), new Score(2, 1));
    }

    @Test
    void aDeliveryHeldBackByTheRequestedDugoutIsPublishedOnceByTheCatchUpWithTheGoalAlreadyInTheScore() {
        MatchEvent goal = homeGoal(FIRST_GOAL_SECONDS, GoalContext.TAKES_THE_LEAD);
        QuickMatchView view = newView(MatchSide.HOME);
        dugoutPending = true;
        view.eventsHappened(List.of(goal));

        view.catchUpForPause();

        assertThat(listener.calls()).containsExactly(RecordingQuickListener.CHRONICLE);
        QuickChronicle chronicle = listener.chronicles().get(0);
        assertThat(chronicle.view().score()).isEqualTo(new Score(1, 0));
        assertThat(chronicle.view().time()).isEqualTo(goal.time());
        assertThat(chronicle.lines()).isEqualTo(linesOf(goal));

        view.catchUpForPause();

        assertThat(listener.calls()).containsExactly(RecordingQuickListener.CHRONICLE);
    }

    @Test
    void theCatchUpWithNothingHeldBackDoesNotCallTheListener() {
        QuickMatchView view = newView(MatchSide.HOME);

        view.catchUpForPause();

        assertThat(listener.calls()).isEmpty();
    }

    @Test
    void manyHeldBackDeliveriesAreOneChronicleWithTheLastBoardAndAllTheLines() {
        MatchEvent firstGoal = homeGoal(FIRST_GOAL_SECONDS, GoalContext.TAKES_THE_LEAD);
        MatchEvent secondGoal = awayGoal(SECOND_GOAL_SECONDS, GoalContext.EQUALISER);
        QuickMatchView view = newView(MatchSide.HOME);
        dugoutPending = true;
        view.eventsHappened(List.of(firstGoal));
        view.eventsHappened(List.of(secondGoal));

        view.catchUpForPause();

        assertThat(listener.calls()).containsExactly(RecordingQuickListener.CHRONICLE);
        QuickChronicle chronicle = listener.chronicles().get(0);
        assertThat(chronicle.view().score()).isEqualTo(new Score(1, 1));
        assertThat(chronicle.lines()).isEqualTo(linesOf(firstGoal, secondGoal));
    }

    @Test
    void aDeliveryThatEndsTheMatchIsNotAStopAndItsEventsComeOutBeforeTheEndOfTheMatch() {
        MatchEvent goal = awayGoal(FIRST_GOAL_SECONDS, GoalContext.TAKES_THE_LEAD);
        MatchEvent end = fixture.add(EventType.MATCH_END, MatchSide.AWAY, ZoneRole.MIDFIELD, Participants.nobody(),
                EventDetail.none());
        List<MatchEvent> delivery = List.of(goal, end);
        QuickMatchView view = newView(MatchSide.HOME);

        view.eventsHappened(delivery);

        assertThat(listener.calls()).isEmpty();

        view.matchFinished();

        assertThat(listener.calls()).containsExactly(RecordingQuickListener.CHRONICLE,
                RecordingQuickListener.FINISHED);
        QuickChronicle chronicle = listener.chronicles().get(0);
        assertThat(chronicle.view().score()).isEqualTo(new Score(0, 1));
        assertThat(chronicle.lines()).isEqualTo(linesOf(goal, end));
    }

    @Test
    void aShootoutKickIsToldAloneAfterWhatWasHeldBackAndItIsNotAStop() {
        MatchEvent goal = homeGoal(FIRST_GOAL_SECONDS, GoalContext.TAKES_THE_LEAD);
        MatchEvent kick = shootoutKick(1, 0, 1);
        QuickMatchView view = newView(MatchSide.HOME);
        dugoutPending = true;
        view.eventsHappened(List.of(goal));
        dugoutPending = false;

        view.eventsHappened(List.of(kick));

        assertThat(listener.calls()).containsExactly(RecordingQuickListener.CHRONICLE,
                RecordingQuickListener.SHOOTOUT_STEP);
        assertThat(listener.chronicles().get(0).lines()).isEqualTo(linesOf(goal));
        QuickChronicle step = listener.shootoutSteps().get(0);
        assertThat(step.lines()).isEqualTo(linesOf(kick)).hasSize(1);
        assertThat(step.view().score()).isEqualTo(new Score(1, 0));
        assertThat(step.view().inShootout()).isTrue();
        assertThat(step.view().shootoutScore()).isEqualTo(new Score(1, 0));
    }

    @Test
    void theViewOfTheLastKickWithTheEndOfTheMatchKeepsTheFinalShootoutScore() {
        MatchEvent kick = shootoutKick(3, 2, 5);
        MatchEvent end = fixture.add(EventType.MATCH_END, MatchSide.HOME, ZoneRole.MIDFIELD, Participants.nobody(),
                EventDetail.none());
        QuickMatchView view = newView(MatchSide.HOME);

        view.eventsHappened(List.of(kick, end));

        PitchView stepView = listener.shootoutSteps().get(0).view();
        assertThat(stepView.inShootout()).isTrue();
        assertThat(stepView.shootoutScore()).isEqualTo(new Score(3, 2));
    }

    @Test
    void theLastKickWithTheEndOfTheMatchIsOneShootoutStepWithBothLinesBeforeTheEndIsAnnounced() {
        MatchEvent kick = shootoutKick(3, 2, 5);
        MatchEvent end = fixture.add(EventType.MATCH_END, MatchSide.HOME, ZoneRole.MIDFIELD, Participants.nobody(),
                EventDetail.none());
        QuickMatchView view = newView(MatchSide.HOME);

        view.eventsHappened(List.of(kick, end));
        view.matchFinished();

        assertThat(listener.calls()).containsExactly(RecordingQuickListener.SHOOTOUT_STEP,
                RecordingQuickListener.FINISHED);
        assertThat(listener.shootoutSteps().get(0).lines()).isEqualTo(linesOf(kick, end)).hasSize(2);
    }

    @Test
    void aDeliveryWithoutAStoppingEventHeldDuringTheRequestIsNotInTheChronicleButTheScoreCountsEverything() {
        MatchEvent corner = fixture.add(EventType.CORNER_KICK, MatchSide.HOME, HOME_MIDFIELDER);
        MatchEvent goal = homeGoal(FIRST_GOAL_SECONDS, GoalContext.TAKES_THE_LEAD);
        QuickMatchView view = newView(MatchSide.HOME);
        dugoutPending = true;
        view.eventsHappened(List.of(corner));
        view.eventsHappened(List.of(goal));

        view.catchUpForPause();

        assertThat(listener.calls()).containsExactly(RecordingQuickListener.CHRONICLE);
        QuickChronicle chronicle = listener.chronicles().get(0);
        String cornerLine = narrator.narrateEventLine(corner, contextOf());
        assertThat(chronicle.lines()).isEqualTo(linesOf(goal)).doesNotContain(cornerLine);
        assertThat(chronicle.view().score()).isEqualTo(new Score(1, 0));
    }

    @Test
    void aDeliveryWithOnlyTheEndOfTheMatchProducesNoChronicleButTheEndIsAnnounced() {
        MatchEvent end = fixture.add(EventType.MATCH_END, MatchSide.HOME, ZoneRole.MIDFIELD, Participants.nobody(),
                EventDetail.none());
        QuickMatchView view = newView(MatchSide.HOME);

        view.eventsHappened(List.of(end));
        view.matchFinished();

        assertThat(listener.calls()).containsExactly(RecordingQuickListener.FINISHED);
    }

    @Test
    void theEndOfTheMatchWithNothingHeldBackIsOnlyAnnounced() {
        QuickMatchView view = newView(MatchSide.HOME);

        view.matchFinished();

        assertThat(listener.calls()).containsExactly(RecordingQuickListener.FINISHED);
    }

    @Test
    void aStopFirstPublishesWhatWasHeldBack() {
        MatchEvent heldGoal = homeGoal(FIRST_GOAL_SECONDS, GoalContext.TAKES_THE_LEAD);
        MatchEvent laterGoal = awayGoal(SECOND_GOAL_SECONDS, GoalContext.EQUALISER);
        QuickMatchView view = newView(MatchSide.HOME);
        dugoutPending = true;
        view.eventsHappened(List.of(heldGoal));
        dugoutPending = false;

        view.eventsHappened(List.of(laterGoal));

        assertThat(listener.calls()).containsExactly(RecordingQuickListener.CHRONICLE,
                RecordingQuickListener.STOPPED);
    }

    @Test
    void theDeliveryReturnsOnlyAfterTheListenerHasAnswered() {
        List<String> calls = new ArrayList<>();
        RecordingQuickListener slow = new RecordingQuickListener(calls, stop -> openTheDugoutNoting(calls));
        MatchEvent goal = homeGoal(FIRST_GOAL_SECONDS, GoalContext.TAKES_THE_LEAD);
        QuickMatchView view = newView(MatchSide.HOME, slow);

        view.eventsHappened(List.of(goal));
        calls.add("returned");

        assertThat(calls).containsExactly(RecordingQuickListener.STOPPED, "answering", "returned");
    }

    @Test
    void anExceptionOfTheListenerRisesFromTheDelivery() {
        IllegalStateException failure = new IllegalStateException("listener failed");
        RecordingQuickListener failing = new RecordingQuickListener(new ArrayList<>(), stop -> failWith(failure));
        MatchEvent goal = homeGoal(FIRST_GOAL_SECONDS, GoalContext.TAKES_THE_LEAD);
        QuickMatchView view = newView(MatchSide.HOME, failing);

        assertThatThrownBy(() -> view.eventsHappened(List.of(goal))).isSameAs(failure);
    }

    @Test
    void theCollaboratorsMustNotBeNull() {
        QuickMatchView.Wording wording = newWording();
        QuickMatchView.Opening opening = new QuickMatchView.Opening(TEAM_NAMES, OPENING_SETUPS);
        QuickStopDetector detector = new QuickStopDetector(QuickStopConfig.defaults(), MatchSide.HOME);

        assertThatThrownBy(() -> new QuickMatchView(wording, opening, detector, null, listener))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("dugout pending");
        assertThatThrownBy(() -> new QuickMatchView(wording, opening, detector, () -> false, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("listener");
    }

    private QuickDecision openTheDugoutNoting(List<String> calls) {
        calls.add("answering");
        return QuickDecision.OPEN_DUGOUT;
    }

    private QuickDecision failWith(RuntimeException failure) {
        throw failure;
    }

    private QuickMatchView newView(MatchSide userSide) {
        return newView(userSide, listener);
    }

    private QuickMatchView newViewOpeningTheDugoutAtHalfTime(MatchSide userSide) {
        QuickMatchView.Opening opening = new QuickMatchView.Opening(TEAM_NAMES, OPENING_SETUPS);
        QuickStopDetector detector = new QuickStopDetector(QuickStopConfig.defaults(), userSide);
        return new QuickMatchView(newWording(), opening, detector, () -> dugoutPending, true, listener);
    }

    private QuickMatchView newView(MatchSide userSide, QuickStopListener target) {
        QuickMatchView.Opening opening = new QuickMatchView.Opening(TEAM_NAMES, OPENING_SETUPS);
        QuickStopDetector detector = new QuickStopDetector(QuickStopConfig.defaults(), userSide);
        return new QuickMatchView(newWording(), opening, detector, () -> dugoutPending, target);
    }

    private QuickMatchView.Wording newWording() {
        UserMessages messages = UserMessages.italian();
        PitchDrawing pitchDrawing = new PitchDrawing(messages);
        return new QuickMatchView.Wording(narrator, pitchDrawing, new NarratedEventFilter(), messages);
    }

    private MatchEvent homeGoal(int seconds, GoalContext context) {
        return fixture.addGoal(NarrationEvents.firstHalf(seconds), MatchSide.HOME, HOME_FORWARD, context);
    }

    private MatchEvent awayGoal(int seconds, GoalContext context) {
        return fixture.addGoal(NarrationEvents.firstHalf(seconds), MatchSide.AWAY, AWAY_FORWARD, context);
    }

    private MatchEvent shootoutKick(int homeScore, int awayScore, int kickNumber) {
        Participants taker = Participants.of(HOME_FORWARD, MatchSide.HOME, AWAY_GOALKEEPER, MatchSide.AWAY);
        EventDetail detail = EventDetail.shootoutKick(ShootoutKickOutcome.SCORED, homeScore, awayScore, kickNumber);
        return fixture.add(EventType.SHOOTOUT_KICK, MatchSide.HOME, ZoneRole.OPPONENT_BOX, taker, detail);
    }

    private MatchEvent injuryReplacement() {
        Deployment deployment = new Deployment(4, 4, 2);
        EventDetail lineup = EventDetail.lineupChange(Role.MIDFIELDER, ChangeReason.INJURY, deployment, deployment);
        Participants substituted = Participants.of(HOME_MIDFIELDER, MatchSide.HOME, HOME_BENCH, MatchSide.HOME);
        return fixture.add(EventType.SUBSTITUTION, MatchSide.HOME, ZoneRole.MIDFIELD, substituted, lineup);
    }

    private NarrationContext contextOf() {
        return new NarrationContext(fixture.list(), TEAM_NAMES, OPENING_SETUPS);
    }

    private List<String> linesOf(MatchEvent... narratedEvents) {
        NarrationContext context = contextOf();
        List<String> lines = new ArrayList<>();
        for (MatchEvent event : narratedEvents) {
            lines.add(narrator.narrateEventLine(event, context));
            narrator.narrateGoalContextLine(event, context).ifPresent(lines::add);
        }
        return lines;
    }
}

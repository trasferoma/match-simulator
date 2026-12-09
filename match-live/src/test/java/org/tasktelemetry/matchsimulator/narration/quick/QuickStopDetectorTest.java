package org.tasktelemetry.matchsimulator.narration.quick;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.narration.NarrationEvents;

class QuickStopDetectorTest {

    private static final MatchSide USER = MatchSide.HOME;
    private static final MatchSide OPPONENT = MatchSide.AWAY;

    private final NarrationEvents fixture = new NarrationEvents();
    private final QuickStopDetector detector = new QuickStopDetector(QuickStopConfig.defaults(), USER);

    @ParameterizedTest
    @EnumSource(MatchSide.class)
    void aGoalOfEitherSideStops(MatchSide side) {
        List<MatchEvent> delivery = List.of(event(EventType.GOAL, side));

        assertThat(detector.reasonOf(delivery)).contains(QuickStopReason.GOAL);
    }

    @ParameterizedTest
    @EnumSource(MatchSide.class)
    void theEndOfTheFirstHalfStopsWhoeverHasTheBall(MatchSide side) {
        List<MatchEvent> delivery = List.of(event(EventType.FIRST_HALF_END, side));

        assertThat(detector.reasonOf(delivery)).contains(QuickStopReason.HALF_TIME);
    }

    @Test
    void anInjuryOfTheUserSideStops() {
        List<MatchEvent> delivery = List.of(event(EventType.INJURY, USER));

        assertThat(detector.reasonOf(delivery)).contains(QuickStopReason.INJURY);
    }

    @Test
    void anInjuryOfTheOpponentDoesNotStop() {
        List<MatchEvent> delivery = List.of(event(EventType.INJURY, OPPONENT));

        assertThat(detector.reasonOf(delivery)).isEmpty();
        assertThat(detector.hasStoppingEvent(delivery)).isFalse();
    }

    @ParameterizedTest
    @EnumSource(value = EventType.class, names = {"RED_CARD", "SECOND_YELLOW_CARD"})
    void aDismissalOfEitherSideStopsAsSentOff(EventType dismissal) {
        List<MatchEvent> ofTheUser = List.of(event(dismissal, USER));
        List<MatchEvent> ofTheOpponent = List.of(event(dismissal, OPPONENT));

        assertThat(detector.reasonOf(ofTheUser)).contains(QuickStopReason.SENT_OFF);
        assertThat(detector.reasonOf(ofTheOpponent)).contains(QuickStopReason.SENT_OFF);
    }

    @ParameterizedTest
    @EnumSource(value = EventType.class, names = {"EXTRA_TIME_FIRST_HALF_END", "REGULATION_TIME_END", "SHOOTOUT_START",
            "SHOOTOUT_KICK", "EXTRA_TIME_END", "YELLOW_CARD", "SUBSTITUTION", "PASS_COMPLETED", "KICK_OFF_AFTER_GOAL"})
    void nothingElseStopsForEitherSide(EventType type) {
        List<MatchEvent> ofTheUser = List.of(event(type, USER));
        List<MatchEvent> ofTheOpponent = List.of(event(type, OPPONENT));

        assertThat(detector.reasonOf(ofTheUser)).isEmpty();
        assertThat(detector.reasonOf(ofTheOpponent)).isEmpty();
    }

    @Test
    void aDeliveryThatEndsTheMatchIsNotAStopEvenWithAGoalInIt() {
        List<MatchEvent> delivery = List.of(event(EventType.GOAL, OPPONENT), event(EventType.MATCH_END, OPPONENT));

        assertThat(detector.reasonOf(delivery)).isEmpty();
        assertThat(detector.hasStoppingEvent(delivery)).isTrue();
    }

    @Test
    void aDeliveryThatSuspendsTheMatchIsNotAStopEvenWithAnInjuryInIt() {
        List<MatchEvent> delivery = List.of(event(EventType.INJURY, USER), event(EventType.MATCH_SUSPENDED, USER));

        assertThat(detector.reasonOf(delivery)).isEmpty();
        assertThat(detector.hasStoppingEvent(delivery)).isTrue();
    }

    @Test
    void theReasonIsTheOneOfTheFirstEventThatStops() {
        List<MatchEvent> injuryThenSubstitution = List.of(event(EventType.INJURY, USER),
                event(EventType.SUBSTITUTION, USER));
        List<MatchEvent> dismissalThenGoal = List.of(event(EventType.RED_CARD, OPPONENT),
                event(EventType.GOAL, USER));
        List<MatchEvent> goalThenDismissal = List.of(event(EventType.GOAL, USER),
                event(EventType.RED_CARD, OPPONENT));

        assertThat(detector.reasonOf(injuryThenSubstitution)).contains(QuickStopReason.INJURY);
        assertThat(detector.reasonOf(dismissalThenGoal)).contains(QuickStopReason.SENT_OFF);
        assertThat(detector.reasonOf(goalThenDismissal)).contains(QuickStopReason.GOAL);
    }

    @Test
    void anOpponentInjuryBeforeAGoalDoesNotHideTheGoal() {
        List<MatchEvent> delivery = List.of(event(EventType.INJURY, OPPONENT), event(EventType.GOAL, OPPONENT));

        assertThat(detector.reasonOf(delivery)).contains(QuickStopReason.GOAL);
    }

    @Test
    void anEmptyDeliveryDoesNotStop() {
        assertThat(detector.reasonOf(List.of())).isEmpty();
        assertThat(detector.hasStoppingEvent(List.of())).isFalse();
    }

    @Test
    void withAnotherConfigurationTheOpponentStopsOtherThings() {
        QuickStopConfig onlyInjuries = new QuickStopConfig(Set.of(QuickStopReason.INJURY));
        QuickStopDetector changed = new QuickStopDetector(onlyInjuries, USER);

        Optional<QuickStopReason> opponentInjury = changed.reasonOf(List.of(event(EventType.INJURY, OPPONENT)));
        Optional<QuickStopReason> opponentGoal = changed.reasonOf(List.of(event(EventType.GOAL, OPPONENT)));
        Optional<QuickStopReason> opponentDismissal = changed.reasonOf(List.of(event(EventType.RED_CARD, OPPONENT)));
        Optional<QuickStopReason> userGoal = changed.reasonOf(List.of(event(EventType.GOAL, USER)));

        assertThat(opponentInjury).contains(QuickStopReason.INJURY);
        assertThat(opponentGoal).isEmpty();
        assertThat(opponentDismissal).isEmpty();
        assertThat(userGoal).contains(QuickStopReason.GOAL);
    }

    @Test
    void theHalfTimeStopsEvenWhenNothingIsAskedForTheOpponent() {
        QuickStopDetector alone = new QuickStopDetector(new QuickStopConfig(Set.of()), USER);

        List<MatchEvent> delivery = List.of(event(EventType.FIRST_HALF_END, OPPONENT));

        assertThat(alone.reasonOf(delivery)).contains(QuickStopReason.HALF_TIME);
    }

    @Test
    void theConfigurationAndTheUserSideMustNotBeNull() {
        assertThatThrownBy(() -> new QuickStopDetector(null, USER))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("config");
        assertThatThrownBy(() -> new QuickStopDetector(QuickStopConfig.defaults(), null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("user side");
    }

    private MatchEvent event(EventType type, MatchSide side) {
        return fixture.add(type, side, ZoneRole.MIDFIELD, Participants.nobody(), EventDetail.none());
    }
}

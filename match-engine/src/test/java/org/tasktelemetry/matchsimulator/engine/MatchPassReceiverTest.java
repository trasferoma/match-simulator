package org.tasktelemetry.matchsimulator.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.tasktelemetry.matchsimulator.engine.MatchDriving.move;
import static org.tasktelemetry.matchsimulator.engine.MatchDriving.substitution;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.config.InjuryConfig;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason;
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention;
import org.tasktelemetry.matchsimulator.engine.intervention.InterventionResult;
import org.tasktelemetry.matchsimulator.engine.state.MatchState;
import org.tasktelemetry.matchsimulator.engine.state.TeamOnPitch;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class MatchPassReceiverTest {

    private static final int INJURY_PRONE_MATCHES = 150;
    private static final int SEEDS_WITH_INTERVENTIONS = 40;
    private static final double FREQUENT_INJURIES = 0.3;

    private final Team home = TestTeams.team("Home", PlayStyle.ATTACKING, 65);
    private final Team away = TestTeams.team("Away", PlayStyle.DEFENSIVE, 55);

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 42, 78})
    void everyCompletedPassNamesAReceiverOfTheSameSideWhoIsNotThePasser(long seed) {
        List<MatchEvent> events = ReferenceMatch.play(seed);

        List<MatchEvent> passes = events.stream()
                .filter(event -> event.type() == EventType.PASS_COMPLETED)
                .toList();

        assertThat(passes).isNotEmpty().allSatisfy(pass -> {
            EventDetail.Pass detail = passDetailOf(pass);
            assertThat(detail.receiverSide()).isEqualTo(pass.side());
            assertThat(detail.receiver()).isNotEqualTo(pass.participants().primary().orElseThrow());
            assertThat(rosterOf(pass.side())).contains(detail.receiver());
        });
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 42, 78})
    void theActionAfterAPassIsPlayedByItsReceiver(long seed) {
        List<MatchEvent> events = ReferenceMatch.play(seed);

        int played = countActionsPlayedByTheReceiver(events);

        assertThat(played).isPositive();
    }

    @Test
    void aReceiverWhoLeavesThePitchBeforeHisActionIsForgottenAndTheCarrierIsDrawn() {
        EngineConfig injuryProne = withInjuriesOf(FREQUENT_INJURIES);
        int played = 0;
        int forgotten = 0;
        for (int seed = 1; seed <= INJURY_PRONE_MATCHES; seed++) {
            Match match = ReferenceMatch.start(seed, injuryProne);
            while (!match.isFinished()) {
                match.step();
                ReceiverInTheState inTheState = checkTheReceiverInTheState(match);
                played += inTheState == ReceiverInTheState.REMEMBERED ? 1 : 0;
                forgotten += inTheState == ReceiverInTheState.FORGOTTEN ? 1 : 0;
            }
            countActionsPlayedByTheReceiver(match.events());
        }
        assertThat(played).isPositive();
        assertThat(forgotten).isPositive();
    }

    @Test
    void aReceiverMovedToAnotherSectorBeforeHisActionStillPlaysIt() {
        int checked = 0;
        for (int seed = 1; seed <= SEEDS_WITH_INTERVENTIONS; seed++) {
            Match match = playUntilAnOutfieldReceiverIsWaiting(seed);
            Player receiver = match.state().receiver();
            MatchSide side = match.state().possession();
            Role newSector = match.teamOnPitch(side).roleOf(receiver) == Role.MIDFIELDER ? Role.FORWARD
                    : Role.MIDFIELDER;

            InterventionResult result = match.apply(move(side, receiver, newSector));

            assertThat(result.isRefused()).isFalse();
            assertThat(match.state().receiver()).isEqualTo(receiver);
            Optional<Player> carrier = carrierOfTheNextAction(match);
            checked += carrier.isPresent() ? 1 : 0;
            assertThat(carrier).isIn(Optional.empty(), Optional.of(receiver));
        }
        assertThat(checked).isPositive();
    }

    @Test
    void aStyleChangeBeforeTheActionOfTheReceiverLeavesHimInPlace() {
        int checked = 0;
        for (int seed = 1; seed <= SEEDS_WITH_INTERVENTIONS; seed++) {
            Match match = playUntilAnOutfieldReceiverIsWaiting(seed);
            Player receiver = match.state().receiver();
            MatchSide side = match.state().possession();
            PlayStyle otherStyle = match.teamOnPitch(side).style() == PlayStyle.DEFENSIVE ? PlayStyle.ATTACKING
                    : PlayStyle.DEFENSIVE;
            Intervention styleChange = new Intervention.StyleChange(side, otherStyle, ChangeReason.PROTECT_LEAD);

            InterventionResult result = match.apply(styleChange);

            assertThat(result.isRefused()).isFalse();
            assertThat(match.state().receiver()).isEqualTo(receiver);
            Optional<Player> carrier = carrierOfTheNextAction(match);
            checked += carrier.isPresent() ? 1 : 0;
            assertThat(carrier).isIn(Optional.empty(), Optional.of(receiver));
        }
        assertThat(checked).isPositive();
    }

    @Test
    void aSubstitutionOfTheReceiverBeforeHisActionMakesTheCarrierBeDrawn() {
        int checked = 0;
        for (int seed = 1; seed <= SEEDS_WITH_INTERVENTIONS; seed++) {
            Match match = playUntilAnOutfieldReceiverIsWaiting(seed);
            Player receiver = match.state().receiver();
            MatchSide side = match.state().possession();
            Optional<Player> entering = benchPlayerOfTheSameRole(match, side, receiver);
            if (entering.isEmpty()) {
                continue;
            }

            InterventionResult result = match.apply(substitution(side, receiver, entering.get()));

            assertThat(result.isRefused()).isFalse();
            assertThat(match.state().hasReceiver()).isFalse();
            Optional<Player> carrier = carrierOfTheNextAction(match);
            checked += carrier.isPresent() ? 1 : 0;
            assertThat(carrier).isNotEqualTo(Optional.of(receiver));
        }
        assertThat(checked).isPositive();
    }

    private int countActionsPlayedByTheReceiver(List<MatchEvent> events) {
        int played = 0;
        for (int index = 0; index < events.size(); index++) {
            MatchEvent pass = events.get(index);
            if (pass.type() != EventType.PASS_COMPLETED) {
                continue;
            }
            int actionIndex = indexOfTheNextAction(events, index);
            Optional<Player> carrier = actionIndex < 0 ? Optional.empty() : carrierOf(events.get(actionIndex));
            if (carrier.isEmpty()) {
                continue;
            }
            Player receiver = passDetailOf(pass).receiver();
            MatchEvent action = events.get(actionIndex);
            boolean receiverLeft = hasLeftThePitch(events.subList(index + 1, actionIndex), pass.side(), receiver);
            if (receiverLeft) {
                assertThat(carrier).as("action %s after %s", action, pass).isNotEqualTo(Optional.of(receiver));
                continue;
            }
            assertThat(action.side()).as("action %s after %s", action, pass).isEqualTo(pass.side());
            if (isPlayedByTheReceiver(action, receiver)) {
                assertThat(carrier).as("action %s after %s", action, pass).isEqualTo(Optional.of(receiver));
            }
            played++;
        }
        return played;
    }

    private boolean isPlayedByTheReceiver(MatchEvent action, Player receiver) {
        boolean isCross = action.type() == EventType.CROSS_COMPLETED || action.type() == EventType.CROSS_FAILED
                || action.type() == EventType.CROSS_DEFLECTED_TO_CORNER;
        return !isCross || receiver.role() != Role.GOALKEEPER;
    }

    private ReceiverInTheState checkTheReceiverInTheState(Match match) {
        List<MatchEvent> events = match.events();
        MatchState state = match.state();
        int lastActionIndex = indexOfTheLastAction(events);
        boolean lastActionIsAPass = lastActionIndex >= 0
                && events.get(lastActionIndex).type() == EventType.PASS_COMPLETED;
        if (!lastActionIsAPass) {
            boolean isBetweenPeriods = lastActionIndex >= 0 && isEndOfPeriod(events.get(lastActionIndex));
            if (!isBetweenPeriods) {
                assertThat(state.hasReceiver()).as("receiver in %s", state).isFalse();
            }
            return ReceiverInTheState.NONE;
        }
        MatchEvent pass = events.get(lastActionIndex);
        Player receiver = passDetailOf(pass).receiver();
        List<MatchEvent> since = events.subList(lastActionIndex + 1, events.size());
        if (hasLeftThePitch(since, pass.side(), receiver)) {
            assertThat(state.hasReceiver()).as("receiver in %s after %s", state, pass).isFalse();
            return ReceiverInTheState.FORGOTTEN;
        }
        assertThat(state.receiver()).as("receiver after %s", pass).isEqualTo(receiver);
        return ReceiverInTheState.REMEMBERED;
    }

    private Match playUntilAnOutfieldReceiverIsWaiting(long seed) {
        Match match = ReferenceMatch.start(seed);
        while (!match.isFinished()) {
            match.step();
            if (isAnOutfieldReceiverWaiting(match)) {
                return match;
            }
        }
        throw new IllegalStateException("no outfield receiver was ever waiting in the match of seed " + seed);
    }

    private boolean isAnOutfieldReceiverWaiting(Match match) {
        MatchState state = match.state();
        if (!state.hasReceiver() || match.isBallLive()) {
            return false;
        }
        TeamOnPitch team = match.teamOnPitch(state.possession());
        return team.roleOf(state.receiver()) != Role.GOALKEEPER;
    }

    private Optional<Player> benchPlayerOfTheSameRole(Match match, MatchSide side, Player leaving) {
        TeamOnPitch team = match.teamOnPitch(side);
        Role role = team.roleOf(leaving);
        return team.availableBench().stream()
                .filter(player -> player.role() == role)
                .findFirst();
    }

    private Optional<Player> carrierOfTheNextAction(Match match) {
        int eventsBefore = match.events().size();
        match.step();
        List<MatchEvent> played = match.events().subList(eventsBefore, match.events().size());
        int actionIndex = indexOfTheNextAction(played, -1);
        return actionIndex < 0 ? Optional.empty() : carrierOf(played.get(actionIndex));
    }

    private int indexOfTheNextAction(List<MatchEvent> events, int after) {
        return IntStream.range(after + 1, events.size())
                .filter(index -> isAnAction(events.get(index)))
                .findFirst()
                .orElse(-1);
    }

    private int indexOfTheLastAction(List<MatchEvent> events) {
        return IntStream.range(0, events.size())
                .map(index -> events.size() - 1 - index)
                .filter(index -> isAnAction(events.get(index)))
                .findFirst()
                .orElse(-1);
    }

    private boolean isAnAction(MatchEvent event) {
        return event.type().countsForPossession() && event.type() != EventType.STOPPAGE_ANNOUNCED;
    }

    private boolean isEndOfPeriod(MatchEvent event) {
        return event.type() == EventType.FIRST_HALF_END || event.type() == EventType.MATCH_END
                || event.type() == EventType.MATCH_SUSPENDED;
    }

    private boolean hasLeftThePitch(List<MatchEvent> events, MatchSide side, Player player) {
        return events.stream()
                .filter(event -> event.side() == side)
                .filter(event -> event.type() == EventType.INJURY || event.type() == EventType.SUBSTITUTION)
                .anyMatch(event -> event.participants().primary().equals(Optional.of(player)));
    }

    private Optional<Player> carrierOf(MatchEvent action) {
        return switch (action.type()) {
            case PASS_COMPLETED, DRIBBLE_COMPLETED, BALL_CIRCULATED, GOAL, SHOT_SAVED, SHOT_OFF_TARGET,
                    SHOT_BLOCKED, CROSS_COMPLETED, CROSS_FAILED -> action.participants().primary();
            case CROSS_DEFLECTED_TO_CORNER, FOUL -> action.participants().secondary();
            default -> Optional.empty();
        };
    }

    private EventDetail.Pass passDetailOf(MatchEvent pass) {
        assertThat(pass.detail()).as("detail of %s", pass).isInstanceOf(EventDetail.Pass.class);
        return (EventDetail.Pass) pass.detail();
    }

    private List<Player> rosterOf(MatchSide side) {
        Team team = side == MatchSide.HOME ? home : away;
        return Stream.concat(team.starters().stream(), team.bench().stream()).toList();
    }

    private EngineConfig withInjuriesOf(double probability) {
        EngineConfig defaults = TestConfigs.withoutPerformanceLoss(EngineConfig.defaults());
        InjuryConfig injury = new InjuryConfig(probability, defaults.injury().duration());
        return TestConfigs.withInjury(defaults, injury);
    }

    private enum ReceiverInTheState {
        NONE, REMEMBERED, FORGOTTEN
    }
}

package org.tasktelemetry.matchsimulator.narration.field;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.BallPosition;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.InjuryOrigin;
import org.tasktelemetry.matchsimulator.engine.event.InjurySeverity;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.narration.NarrationEvents;

class FieldLineupsTest {

    private static final Deployment DEPLOYMENT = new Deployment(4, 4, 2);
    private static final Team HOME = teamOf("H");
    private static final Team AWAY = teamOf("A");
    private static final Player SUBSTITUTE = NarrationEvents.player("H Sub", Role.MIDFIELDER);

    private final FieldLineups startingLineups = FieldLineups.startingWith(HOME, AWAY);

    @Test
    void theStartersTakeTheirNaturalSectorInTheListOrder() {
        assertThat(startingLineups.playersIn(MatchSide.HOME, Role.GOALKEEPER)).containsExactly(home(0));
        assertThat(startingLineups.playersIn(MatchSide.HOME, Role.DEFENDER))
                .containsExactly(home(1), home(2), home(3), home(4));
        assertThat(startingLineups.playersIn(MatchSide.HOME, Role.MIDFIELDER))
                .containsExactly(home(5), home(6), home(7), home(8));
        assertThat(startingLineups.playersIn(MatchSide.HOME, Role.FORWARD)).containsExactly(home(9), home(10));
        assertThat(startingLineups.playersIn(MatchSide.AWAY, Role.GOALKEEPER)).containsExactly(away(0));
    }

    @Test
    void theFieldPlayersComeInAFixedOrderHomeFirstThenBySectorAndPlace() {
        List<FieldPlayer> fieldPlayers = startingLineups.fieldPlayers();

        assertThat(fieldPlayers).hasSize(22);
        assertThat(fieldPlayers.subList(0, 11)).extracting(FieldPlayer::side).containsOnly(MatchSide.HOME);
        assertThat(fieldPlayers.subList(11, 22)).extracting(FieldPlayer::side).containsOnly(MatchSide.AWAY);
        assertThat(fieldPlayers.get(0)).isEqualTo(new FieldPlayer(home(0), MatchSide.HOME));
        assertThat(fieldPlayers.get(1)).isEqualTo(new FieldPlayer(home(1), MatchSide.HOME));
        assertThat(fieldPlayers.get(10)).isEqualTo(new FieldPlayer(home(10), MatchSide.HOME));
        assertThat(fieldPlayers.get(11)).isEqualTo(new FieldPlayer(away(0), MatchSide.AWAY));
    }

    @Test
    void aSubstituteTakesTheFixedPlaceOfWhoLeavesFromTheSameSector() {
        MatchEvent substitution = substitution(1, home(6), SUBSTITUTE, Role.MIDFIELDER);

        FieldLineups after = startingLineups.after(substitution);

        assertThat(after.playersIn(MatchSide.HOME, Role.MIDFIELDER))
                .containsExactly(home(5), SUBSTITUTE, home(7), home(8));
        assertThat(after.isOnPitch(new FieldPlayer(home(6), MatchSide.HOME))).isFalse();
    }

    @Test
    void aSubstituteInAnotherSectorComesLastInThatSectorAndLeavesTheOldOne() {
        MatchEvent substitution = substitution(1, home(6), SUBSTITUTE, Role.FORWARD);

        FieldLineups after = startingLineups.after(substitution);

        assertThat(after.playersIn(MatchSide.HOME, Role.MIDFIELDER)).containsExactly(home(5), home(7), home(8));
        assertThat(after.playersIn(MatchSide.HOME, Role.FORWARD)).containsExactly(home(9), home(10), SUBSTITUTE);
    }

    @Test
    void aSubstitutionForAnInjuredPlayerAlreadyOffComesLastInTheSector() {
        MatchEvent injury = removal(1, EventType.INJURY, home(6));
        MatchEvent substitution = substitution(2, home(6), SUBSTITUTE, Role.MIDFIELDER);

        FieldLineups after = startingLineups.after(injury).after(substitution);

        assertThat(after.playersIn(MatchSide.HOME, Role.MIDFIELDER))
                .containsExactly(home(5), home(7), home(8), SUBSTITUTE);
        assertThat(after.fieldPlayers().stream().filter(player -> player.side() == MatchSide.HOME)).hasSize(11);
    }

    @Test
    void aMovedPlayerGoesLastInTheNewSector() {
        MatchEvent move = move(1, home(1), Role.MIDFIELDER);

        FieldLineups after = startingLineups.after(move);

        assertThat(after.playersIn(MatchSide.HOME, Role.DEFENDER)).containsExactly(home(2), home(3), home(4));
        assertThat(after.playersIn(MatchSide.HOME, Role.MIDFIELDER))
                .containsExactly(home(5), home(6), home(7), home(8), home(1));
        assertThat(after.sectorOf(new FieldPlayer(home(1), MatchSide.HOME))).contains(Role.MIDFIELDER);
    }

    @ParameterizedTest
    @EnumSource(value = EventType.class, names = {"INJURY", "SECOND_YELLOW_CARD", "RED_CARD"})
    void anInjuredOrDismissedPlayerLeavesThePitchAndNobodyTakesHisPlace(EventType type) {
        MatchEvent removal = removal(1, type, home(9));

        FieldLineups after = startingLineups.after(removal);

        assertThat(after.playersIn(MatchSide.HOME, Role.FORWARD)).containsExactly(home(10));
        assertThat(after.fieldPlayers()).hasSize(21);
    }

    @Test
    void theSameNameOnTheOtherSideIsAnotherPlayerAndStaysOnThePitch() {
        FieldLineups twins = FieldLineups.startingWith(HOME, HOME);
        MatchEvent removal = removal(1, EventType.RED_CARD, home(5));

        FieldLineups after = twins.after(removal);

        assertThat(after.isOnPitch(new FieldPlayer(home(5), MatchSide.HOME))).isFalse();
        assertThat(after.isOnPitch(new FieldPlayer(home(5), MatchSide.AWAY))).isTrue();
    }

    @Test
    void anEventNamingPlayersOnThePitchLeavesTheLineupsAsTheyWere() {
        MatchEvent tackle = event(1, EventType.TACKLE, MatchSide.HOME, Participants.of(home(5), MatchSide.HOME));

        FieldLineups after = startingLineups.after(tackle);

        assertThat(after.fieldPlayers()).isEqualTo(startingLineups.fieldPlayers());
    }

    @Test
    void afterLeavesTheOriginalLineupsUntouched() {
        MatchEvent substitution = substitution(1, home(6), SUBSTITUTE, Role.MIDFIELDER);

        startingLineups.after(substitution);

        assertThat(startingLineups.playersIn(MatchSide.HOME, Role.MIDFIELDER))
                .containsExactly(home(5), home(6), home(7), home(8));
    }

    @Test
    void aNamedPlayerNotOnThePitchIsRefusedNamingTheEventAndThePlayer() {
        Player stranger = NarrationEvents.player("Estraneo", Role.FORWARD);
        MatchEvent interception = event(7, EventType.INTERCEPTION, MatchSide.HOME,
                Participants.of(stranger, MatchSide.HOME));

        assertThatThrownBy(() -> startingLineups.after(interception))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("event 7")
                .hasMessageContaining("INTERCEPTION")
                .hasMessageContaining("Estraneo")
                .hasMessageContaining("HOME");
    }

    @Test
    void aPlayerOfTheOtherTeamNamedOnThisSideIsNotOnThePitch() {
        Player awayMidfielder = away(5);
        MatchEvent tackle = event(1, EventType.TACKLE, MatchSide.HOME, Participants.of(awayMidfielder, MatchSide.HOME));

        assertThatThrownBy(() -> startingLineups.after(tackle))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(awayMidfielder.name());
    }

    @Test
    void aSubstituteAlreadyOnThePitchIsRefused() {
        MatchEvent substitution = substitution(3, home(6), home(7), Role.MIDFIELDER);

        assertThatThrownBy(() -> startingLineups.after(substitution))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("event 3")
                .hasMessageContaining("SUBSTITUTION")
                .hasMessageContaining(home(7).name());
    }

    @Test
    void aRemovalOfAPlayerNotOnThePitchIsRefused() {
        FieldLineups afterInjury = startingLineups.after(removal(1, EventType.INJURY, home(9)));
        MatchEvent dismissal = removal(2, EventType.RED_CARD, home(9));

        assertThatThrownBy(() -> afterInjury.after(dismissal))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("event 2")
                .hasMessageContaining(home(9).name());
    }

    @Test
    void aSubstitutionWithoutTheLineupDetailIsRefused() {
        Participants participants = Participants.of(home(6), MatchSide.HOME, SUBSTITUTE, MatchSide.HOME);
        MatchEvent withoutDetail = event(1, EventType.SUBSTITUTION, MatchSide.HOME, participants);

        assertThatThrownBy(() -> startingLineups.after(withoutDetail))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("lineup change");
    }

    @Test
    void aRemovalWithoutAPlayerIsRefused() {
        MatchEvent nobodyInjured = event(1, EventType.INJURY, MatchSide.HOME, Participants.nobody());

        assertThatThrownBy(() -> startingLineups.after(nobodyInjured))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("INJURY")
                .hasMessageContaining("primary");
    }

    private static Player home(int index) {
        return HOME.starters().get(index);
    }

    private static Player away(int index) {
        return AWAY.starters().get(index);
    }

    private static MatchEvent substitution(int order, Player leaving, Player entering, Role sector) {
        Participants participants = Participants.of(leaving, MatchSide.HOME, entering, MatchSide.HOME);
        EventDetail detail = EventDetail.lineupChange(sector, ChangeReason.MANAGER_DECISION, DEPLOYMENT, DEPLOYMENT);
        return event(order, EventType.SUBSTITUTION, MatchSide.HOME, participants, detail);
    }

    private static MatchEvent move(int order, Player player, Role sector) {
        Participants participants = Participants.of(player, MatchSide.HOME);
        EventDetail detail = EventDetail.lineupChange(sector, ChangeReason.MANAGER_DECISION, DEPLOYMENT, DEPLOYMENT);
        return event(order, EventType.PLAYER_MOVED, MatchSide.HOME, participants, detail);
    }

    private static MatchEvent removal(int order, EventType type, Player player) {
        Participants participants = Participants.of(player, MatchSide.HOME);
        EventDetail detail = removalDetailOf(type);
        return event(order, type, MatchSide.HOME, participants, detail);
    }

    private static EventDetail removalDetailOf(EventType type) {
        if (type == EventType.INJURY) {
            return EventDetail.injury(InjurySeverity.LIGHT, InjuryOrigin.CHANCE, DEPLOYMENT);
        }
        return EventDetail.playerRemoved(DEPLOYMENT);
    }

    private static MatchEvent event(int order, EventType type, MatchSide side, Participants participants) {
        return event(order, type, side, participants, EventDetail.none());
    }

    private static MatchEvent event(int order, EventType type, MatchSide side, Participants participants,
            EventDetail detail) {
        BallPosition ball = new BallPosition(side, ZoneRole.MIDFIELD);
        MatchTime time = NarrationEvents.firstHalf(order * 10);
        return new MatchEvent(order, time, type, side, ZoneRole.MIDFIELD, ball, PlayPhase.BUILD_UP, participants, 10,
                detail);
    }

    private static Team teamOf(String prefix) {
        List<Player> starters = new ArrayList<>();
        starters.add(NarrationEvents.player(prefix + " GK", Role.GOALKEEPER));
        for (int number = 1; number <= 4; number++) {
            starters.add(NarrationEvents.player(prefix + " D" + number, Role.DEFENDER));
        }
        for (int number = 1; number <= 4; number++) {
            starters.add(NarrationEvents.player(prefix + " M" + number, Role.MIDFIELDER));
        }
        for (int number = 1; number <= 2; number++) {
            starters.add(NarrationEvents.player(prefix + " F" + number, Role.FORWARD));
        }
        return new Team(prefix + " team", PlayStyle.BALANCED, starters, List.of());
    }
}

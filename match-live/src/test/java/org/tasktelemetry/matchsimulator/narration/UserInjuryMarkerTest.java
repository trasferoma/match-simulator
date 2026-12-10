package org.tasktelemetry.matchsimulator.narration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.AWAY_DEFENDER;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.HOME_BENCH;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.HOME_MIDFIELDER;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.message.UserMessages;

class UserInjuryMarkerTest {

    private static final String LINE = "34' cronaca";
    private static final Deployment DEPLOYMENT = new Deployment(4, 4, 2);

    private final NarrationEvents events = new NarrationEvents();
    private final UserMessages messages = UserMessages.italian();
    private final UserInjuryMarker marker = new UserInjuryMarker(Optional.of(MatchSide.HOME), messages);

    @Test
    void marksOnlyTheUserInjuryAndItsForcedChange() {
        MatchEvent injury = events.add(EventType.INJURY, MatchSide.HOME, HOME_MIDFIELDER);
        MatchEvent forced = change(EventType.SUBSTITUTION, ChangeReason.INJURY);
        MatchEvent voluntary = change(EventType.SUBSTITUTION, ChangeReason.MANAGER_DECISION);
        MatchEvent opponent = events.add(EventType.INJURY, MatchSide.AWAY, AWAY_DEFENDER);
        MatchEvent goal = events.add(EventType.GOAL, MatchSide.HOME, HOME_MIDFIELDER);

        assertThat(marker.markedLine(injury, LINE)).isEqualTo("INFORTUNIO. " + LINE);
        assertThat(marker.markedLine(forced, LINE)).isEqualTo("INFORTUNIO. " + LINE);
        assertThat(marker.markedLine(voluntary, LINE)).isEqualTo(LINE);
        assertThat(marker.markedLine(opponent, LINE)).isEqualTo(LINE);
        assertThat(marker.markedLine(goal, LINE)).isEqualTo(LINE);
    }

    @Test
    void includesConsecutiveRepairsAndEndsAtAnUnrelatedEvent() {
        MatchEvent injury = events.add(EventType.INJURY, MatchSide.HOME, HOME_MIDFIELDER);
        MatchEvent forced = change(EventType.SUBSTITUTION, ChangeReason.INJURY);
        MatchEvent repair = change(EventType.PLAYER_MOVED, ChangeReason.EMPTIED_SECTOR);
        MatchEvent voluntary = change(EventType.PLAYER_MOVED, ChangeReason.MANAGER_DECISION);
        change(EventType.PLAYER_MOVED, ChangeReason.EMPTIED_SECTOR);

        assertThat(marker.groupOrdersOf(events.list()))
                .containsExactlyInAnyOrder(injury.order(), forced.order(), repair.order());
        assertThat(marker.markedLine(repair, LINE)).isEqualTo(LINE);
        assertThat(marker.markedLine(voluntary, LINE)).isEqualTo(LINE);
    }

    @Test
    void anInjuryWithoutReplacementCanStillHaveARepair() {
        MatchEvent injury = events.add(EventType.INJURY, MatchSide.HOME, HOME_MIDFIELDER);
        MatchEvent repair = change(EventType.PLAYER_MOVED, ChangeReason.MAKESHIFT_GOALKEEPER);

        assertThat(marker.groupOrdersOf(events.list())).containsExactlyInAnyOrder(injury.order(), repair.order());
    }

    @Test
    void aMatchWithoutAUserSideLeavesEveryLineAlone() {
        MatchEvent injury = events.add(EventType.INJURY, MatchSide.HOME, HOME_MIDFIELDER);
        UserInjuryMarker friendly = new UserInjuryMarker(Optional.empty(), messages);

        assertThat(friendly.groupOrdersOf(events.list())).isEmpty();
        assertThat(friendly.markedLine(injury, LINE)).isSameAs(LINE);
    }

    private MatchEvent change(EventType type, ChangeReason reason) {
        var players = NarrationEvents.participantsOf(HOME_MIDFIELDER, HOME_BENCH);
        EventDetail detail = EventDetail.lineupChange(Role.MIDFIELDER, reason, DEPLOYMENT, DEPLOYMENT);
        return events.add(type, MatchSide.HOME, ZoneRole.MIDFIELD, players, detail);
    }
}

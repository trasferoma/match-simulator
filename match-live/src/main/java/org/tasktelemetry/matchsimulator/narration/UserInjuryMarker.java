package org.tasktelemetry.matchsimulator.narration;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class UserInjuryMarker {

    private static final String LABEL_SEPARATOR = ". ";

    private final MatchSide userSide;
    private final UserMessages messages;

    public UserInjuryMarker(Optional<MatchSide> userSide, UserMessages messages) {
        Objects.requireNonNull(userSide, "user side must not be null");
        this.userSide = userSide.orElse(null);
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
    }

    public boolean isUserInjury(MatchEvent event) {
        Objects.requireNonNull(event, "event must not be null");
        return hasUserInjury(event);
    }

    public String markedLine(MatchEvent event, String line) {
        Objects.requireNonNull(event, "event must not be null");
        if (!hasUserInjury(event)) {
            return line;
        }
        String label = messages.text(IncidentLabel.INJURY);
        return label + LABEL_SEPARATOR + line;
    }

    public Set<Integer> groupOrdersOf(List<MatchEvent> events) {
        Objects.requireNonNull(events, "events must not be null");
        if (userSide == null) {
            return Set.of();
        }
        Set<Integer> orders = new HashSet<>();
        boolean inInjuryGroup = false;
        for (MatchEvent event : events) {
            inInjuryGroup = belongsToInjuryGroup(event, inInjuryGroup);
            if (inInjuryGroup) {
                orders.add(event.order());
            }
        }
        return Set.copyOf(orders);
    }

    private boolean belongsToInjuryGroup(MatchEvent event, boolean inInjuryGroup) {
        return hasUserInjury(event) || inInjuryGroup && isUserLineupRepair(event);
    }

    private boolean hasUserInjury(MatchEvent event) {
        return event.side() == userSide && isInjuryOrForcedInjuryChange(event);
    }

    private boolean isInjuryOrForcedInjuryChange(MatchEvent event) {
        return switch (event.type()) {
            case INJURY -> true;
            case SUBSTITUTION -> hasInjuryReason(event);
            default -> false;
        };
    }

    private boolean hasInjuryReason(MatchEvent event) {
        return event.detail() instanceof EventDetail.LineupChange change && change.reason() == ChangeReason.INJURY;
    }

    private boolean isUserLineupRepair(MatchEvent event) {
        boolean movedOnUserSide = event.side() == userSide && event.type() == EventType.PLAYER_MOVED;
        return movedOnUserSide && !event.isVoluntaryIntervention();
    }
}

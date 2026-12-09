package org.tasktelemetry.matchsimulator.narration.quick;

import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;

public final class QuickStopDetector {

    private static final Set<EventType> MATCH_CLOSING_TYPES = EnumSet.of(EventType.MATCH_END,
            EventType.MATCH_SUSPENDED);

    private final QuickStopConfig config;
    private final MatchSide userSide;

    public QuickStopDetector(QuickStopConfig config, MatchSide userSide) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.userSide = Objects.requireNonNull(userSide, "user side must not be null");
    }

    public Optional<QuickStopReason> reasonOf(List<MatchEvent> delivery) {
        if (closesTheMatch(delivery)) {
            return Optional.empty();
        }
        return findFirstStoppingReason(delivery);
    }

    public boolean hasStoppingEvent(List<MatchEvent> delivery) {
        Optional<QuickStopReason> reason = findFirstStoppingReason(delivery);
        return reason.isPresent();
    }

    private boolean closesTheMatch(List<MatchEvent> delivery) {
        return delivery.stream()
                .anyMatch(this::isMatchClosing);
    }

    private boolean isMatchClosing(MatchEvent event) {
        EventType type = event.type();
        return MATCH_CLOSING_TYPES.contains(type);
    }

    private Optional<QuickStopReason> findFirstStoppingReason(List<MatchEvent> delivery) {
        for (MatchEvent event : delivery) {
            Optional<QuickStopReason> reason = reasonOfEvent(event);
            if (reason.isPresent()) {
                return reason;
            }
        }
        return Optional.empty();
    }

    private Optional<QuickStopReason> reasonOfEvent(MatchEvent event) {
        MatchSide side = event.side();
        return switch (event.type()) {
            case GOAL -> reasonWhenTheSideCounts(QuickStopReason.GOAL, side);
            case INJURY -> reasonWhenTheSideCounts(QuickStopReason.INJURY, side);
            case RED_CARD, SECOND_YELLOW_CARD -> reasonWhenTheSideCounts(QuickStopReason.SENT_OFF, side);
            case FIRST_HALF_END -> Optional.of(QuickStopReason.HALF_TIME);
            default -> Optional.empty();
        };
    }

    private Optional<QuickStopReason> reasonWhenTheSideCounts(QuickStopReason reason, MatchSide side) {
        boolean isUserSide = side == userSide;
        boolean stopsAlsoForTheOpponent = config.stopsAlsoForTheOpponent(reason);
        if (isUserSide || stopsAlsoForTheOpponent) {
            return Optional.of(reason);
        }
        return Optional.empty();
    }
}

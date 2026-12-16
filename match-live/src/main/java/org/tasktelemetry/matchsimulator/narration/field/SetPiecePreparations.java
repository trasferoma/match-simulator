package org.tasktelemetry.matchsimulator.narration.field;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;

public record SetPiecePreparations(Map<Integer, SetPiecePreparation> byEventOrder) {

    public SetPiecePreparations {
        Objects.requireNonNull(byEventOrder, "preparations must not be null");
        byEventOrder = Map.copyOf(byEventOrder);
    }

    public static SetPiecePreparations none() {
        Map<Integer, SetPiecePreparation> nothing = Map.of();
        return new SetPiecePreparations(nothing);
    }

    public Optional<SetPiecePreparation> of(MatchEvent event) {
        int order = event.order();
        SetPiecePreparation preparation = byEventOrder.get(order);
        return Optional.ofNullable(preparation);
    }
}

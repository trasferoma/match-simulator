package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.team.Role;

public record MarketFilterView(int bandIndex, Optional<Role> role) {

    public static final int ALL_BANDS = -1;

    public MarketFilterView {
        Objects.requireNonNull(role, "market filter role must not be null");
        if (bandIndex < ALL_BANDS) {
            throw new IllegalArgumentException("market filter band index must be at least " + ALL_BANDS
                    + ", was " + bandIndex);
        }
    }

    public static MarketFilterView all() {
        Optional<Role> anyRole = Optional.empty();
        return new MarketFilterView(ALL_BANDS, anyRole);
    }
}

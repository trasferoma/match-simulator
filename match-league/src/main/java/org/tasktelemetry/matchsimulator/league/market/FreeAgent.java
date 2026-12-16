package org.tasktelemetry.matchsimulator.league.market;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;

public record FreeAgent(PlayerId id, Player player, int referenceSalaryThousands, int unsoldSeasons) {

    public FreeAgent {
        Objects.requireNonNull(id, "free agent id must not be null");
        Objects.requireNonNull(player, "free agent player must not be null");
        requirePositiveReferenceSalary(referenceSalaryThousands);
        requireNotNegativeUnsoldSeasons(unsoldSeasons);
    }

    private static void requirePositiveReferenceSalary(int referenceSalaryThousands) {
        if (referenceSalaryThousands <= 0) {
            throw new IllegalArgumentException(
                    "reference salary must be positive, found " + referenceSalaryThousands);
        }
    }

    private static void requireNotNegativeUnsoldSeasons(int unsoldSeasons) {
        if (unsoldSeasons < 0) {
            throw new IllegalArgumentException("unsold seasons must not be negative, found " + unsoldSeasons);
        }
    }
}

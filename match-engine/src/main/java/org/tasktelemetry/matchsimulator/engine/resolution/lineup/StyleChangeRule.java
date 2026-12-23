package org.tasktelemetry.matchsimulator.engine.resolution.lineup;

import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.config.LineupConfig;
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention;
import org.tasktelemetry.matchsimulator.engine.intervention.RefusalReason;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;

public final class StyleChangeRule {

    private final LineupConfig config;

    public StyleChangeRule(LineupConfig config) {
        this.config = Objects.requireNonNull(config, "config must not be null");
    }

    public Optional<RefusalReason> refusalOf(Intervention.StyleChange change, int lead) {
        boolean asksForPrecaution = change.style() == PlayStyle.PRECAUTION;
        boolean leadIsTooSmall = lead < config.minimumLeadForPrecaution();
        if (asksForPrecaution && leadIsTooSmall) {
            return Optional.of(RefusalReason.PRECAUTION_NEEDS_A_LEAD);
        }
        return Optional.empty();
    }
}

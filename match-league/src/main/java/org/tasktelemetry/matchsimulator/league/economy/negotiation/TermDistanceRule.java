package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.economy.DemandMotive;
import org.tasktelemetry.matchsimulator.league.economy.DemandReason;

public final class TermDistanceRule {

    private static final int NO_DISTANCE = 0;

    private final TermDistanceProfile profile;

    private TermDistanceRule(TermDistanceProfile profile) {
        this.profile = Objects.requireNonNull(profile, "term distance profile must not be null");
    }

    public static TermDistanceRule of(TermDistanceProfile profile) {
        return new TermDistanceRule(profile);
    }

    public Optional<DemandMotive> motiveFor(int preferredYears, int years) {
        NegotiationValueUtility.requireContractYears("preferred years", preferredYears);
        NegotiationValueUtility.requireContractYears("years", years);
        int distance = Math.abs(years - preferredYears);
        if (distance == NO_DISTANCE) {
            return Optional.empty();
        }
        int percent = profile.pointsPerYearOfDistance() * distance;
        DemandMotive motive = new DemandMotive(DemandReason.UNWANTED_TERM, percent);
        return Optional.of(motive);
    }
}

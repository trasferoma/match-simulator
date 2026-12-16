package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.transition.MovementKind;

public record ClubMarketRow(long seed, int seasonNumber, String teamName, ClubGroup group,
        boolean promotedIntoSeason, MovementKind movement, int finalPosition, ClubSeasonFigures accounts,
        double meanLevel, ClubRosterFigures roster, int substitutes) {

    public ClubMarketRow {
        Objects.requireNonNull(teamName, "team name must not be null");
        Objects.requireNonNull(group, "group must not be null");
        Objects.requireNonNull(movement, "movement must not be null");
        Objects.requireNonNull(accounts, "accounts must not be null");
        Objects.requireNonNull(roster, "roster must not be null");
    }

    public boolean isPromotion() {
        return movement == MovementKind.PROMOTED;
    }

    public boolean isRelegation() {
        return movement == MovementKind.RELEGATED;
    }

    public boolean isRelegatedAfterPromotion() {
        return promotedIntoSeason && isRelegation();
    }
}

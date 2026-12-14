package org.tasktelemetry.matchsimulator.league.economy;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Player;

public final class PreferredTermRule {

    private static final int INTERMEDIATE_YEARS = 2;

    private final TermProfile profile;
    private final PlayerValuer valuer;

    private PreferredTermRule(TermProfile profile, PlayerValuer valuer) {
        this.profile = Objects.requireNonNull(profile, "term profile must not be null");
        this.valuer = Objects.requireNonNull(valuer, "player valuer must not be null");
    }

    public static PreferredTermRule of(TermProfile profile, PlayerValuer valuer) {
        return new PreferredTermRule(profile, valuer);
    }

    public int yearsFor(Player player) {
        Objects.requireNonNull(player, "player must not be null");
        int age = player.age();
        int yearsByAge = yearsByAgeOf(age);
        if (isStrongAndNotMature(player)) {
            return oneYearShorter(yearsByAge);
        }
        return yearsByAge;
    }

    private int oneYearShorter(int years) {
        return Math.max(PlayerContract.MIN_YEARS, years - 1);
    }

    private int yearsByAgeOf(int age) {
        if (age <= profile.youngestAgeForOneYear()) {
            return PlayerContract.MIN_YEARS;
        }
        if (age >= profile.matureAge()) {
            return PlayerContract.MAX_YEARS;
        }
        return INTERMEDIATE_YEARS;
    }

    private boolean isStrongAndNotMature(Player player) {
        boolean isNotMature = player.age() < profile.matureAge();
        double levelFraction = valuer.levelFractionOf(player);
        boolean isStrong = levelFraction >= profile.strongLevelFraction();
        return isNotMature && isStrong;
    }
}

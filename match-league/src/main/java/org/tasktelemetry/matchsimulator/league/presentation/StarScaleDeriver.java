package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Arrays;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.RoleProfiles;

public final class StarScaleDeriver {

    private final StarScaleSettings settings;
    private final RoleProfiles roles;
    private final StarRater rater;

    public StarScaleDeriver(StarScaleSettings settings, RoleProfiles roles, StarRater rater) {
        this.settings = Objects.requireNonNull(settings, "settings must not be null");
        this.roles = Objects.requireNonNull(roles, "role profiles must not be null");
        this.rater = Objects.requireNonNull(rater, "star rater must not be null");
    }

    public static StarScaleDeriver standard() {
        StarScaleSettings settings = StarScaleSettings.defaults();
        RoleProfiles roles = RoleProfiles.defaults();
        StarRater rater = new StarRater();
        return new StarScaleDeriver(settings, roles, rater);
    }

    public StarScale derive(LeagueProfile profile) {
        Objects.requireNonNull(profile, "profile must not be null");
        int weakestStrength = profile.weakestTypicalStrength();
        int strongestStrength = profile.strongestTypicalStrength();
        double weakestRating = lowestRatingAt(weakestStrength);
        double strongestRating = highestRatingAt(strongestStrength);
        int floor = toWholeRating(weakestRating);
        int threshold = toWholeRating(strongestRating) - settings.fiveStarMargin();
        return new StarScale(floor, threshold);
    }

    private double lowestRatingAt(int strength) {
        Role[] allRoles = Role.values();
        return Arrays.stream(allRoles)
                .mapToDouble(role -> typicalRatingOf(role, strength))
                .min()
                .orElseThrow();
    }

    private double highestRatingAt(int strength) {
        Role[] allRoles = Role.values();
        return Arrays.stream(allRoles)
                .mapToDouble(role -> typicalRatingOf(role, strength))
                .max()
                .orElseThrow();
    }

    private double typicalRatingOf(Role role, int strength) {
        PlayerAttributes attributes = roles.typicalAttributesOf(role, strength);
        return rater.ratingOf(role, attributes);
    }

    private static int toWholeRating(double rating) {
        long rounded = Math.round(rating);
        return Math.toIntExact(rounded);
    }
}

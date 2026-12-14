package org.tasktelemetry.matchsimulator.league.economy;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;

public final class PlayerValuer {

    private static final double MIN_LEVEL_FRACTION = 0;
    private static final double MAX_LEVEL_FRACTION = 1.2;
    private static final double PERCENT_DIVISOR = 100;
    private static final int NO_PERCENT = 0;

    private final ValueProfile profile;
    private final StarScale scale;
    private final StarRater rater;

    private PlayerValuer(ValueProfile profile, StarScale scale) {
        this.profile = Objects.requireNonNull(profile, "value profile must not be null");
        this.scale = Objects.requireNonNull(scale, "star scale must not be null");
        this.rater = new StarRater(scale);
    }

    public static PlayerValuer of(ValueProfile profile, StarScale scale) {
        return new PlayerValuer(profile, scale);
    }

    public int valueOf(Player player) {
        double levelFraction = levelFractionOf(player);
        double levelValue = valueAtLevel(levelFraction);
        double ageAdjustedValue = adjustForAge(levelValue, player);
        return roundWithinProfileRange(ageAdjustedValue);
    }

    public double levelFractionOf(Player player) {
        double rating = rater.ratingOf(player);
        double span = scale.fiveStarThreshold() - scale.floor();
        double fraction = (rating - scale.floor()) / span;
        double atMost = Math.min(MAX_LEVEL_FRACTION, fraction);
        return Math.max(MIN_LEVEL_FRACTION, atMost);
    }

    private double valueAtLevel(double levelFraction) {
        double minimum = profile.minimumThousands();
        double ratio = profile.maximumThousands() / minimum;
        return minimum * StrictMath.pow(ratio, levelFraction);
    }

    private double adjustForAge(double levelValue, Player player) {
        double agePercent = agePercentOf(player);
        return levelValue * (1 + agePercent / PERCENT_DIVISOR);
    }

    private double agePercentOf(Player player) {
        double youthPremium = youthPremiumPercentOf(player);
        int ageDiscount = profile.ageDiscountByAge().getOrDefault(player.age(), NO_PERCENT);
        return youthPremium + ageDiscount;
    }

    private double youthPremiumPercentOf(Player player) {
        int premium = profile.youthPremiumByAge().getOrDefault(player.age(), NO_PERCENT);
        double growth = player.traits().growth();
        return premium * growth / profile.talentWeight();
    }

    private int roundWithinProfileRange(double thousands) {
        long value = Math.round(thousands);
        long atMost = Math.min(profile.maximumThousands(), value);
        long limited = Math.max(profile.minimumThousands(), atMost);
        return Math.toIntExact(limited);
    }
}

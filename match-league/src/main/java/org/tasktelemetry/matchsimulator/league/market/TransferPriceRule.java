package org.tasktelemetry.matchsimulator.league.market;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;

public final class TransferPriceRule {

    private static final double PERCENT_DIVISOR = 100;
    private static final int PERCENT_SCALE = 100;
    private static final int LOWEST_PERCENT = 1;

    private final PriceProfile profile;
    private final PlayerValuer valuer;

    private TransferPriceRule(PriceProfile profile, PlayerValuer valuer) {
        this.profile = profile;
        this.valuer = valuer;
    }

    public static TransferPriceRule of(PriceProfile profile, PlayerValuer valuer) {
        Objects.requireNonNull(profile, "price profile must not be null");
        Objects.requireNonNull(valuer, "player valuer must not be null");
        return new TransferPriceRule(profile, valuer);
    }

    public int priceOf(Player player, int percent) {
        Objects.requireNonNull(player, "player must not be null");
        requireListingPercent(percent);
        int value = valuer.valueOf(player);
        double share = value * (double) percent / PERCENT_DIVISOR;
        double scaledShare = share * profile.priceMultiplier();
        long rounded = Math.round(scaledShare);
        long atLeastMinimum = Math.max(profile.minimumPriceThousands(), rounded);
        return Math.toIntExact(atLeastMinimum);
    }

    public int freeAgentPriceOf(Player player) {
        int freeAgentPercent = profile.freeAgentPercent();
        return priceOf(player, freeAgentPercent);
    }

    public boolean isBargain(Player player, int priceThousands) {
        Objects.requireNonNull(player, "player must not be null");
        long value = valuer.valueOf(player);
        double fullPrice = value * profile.priceMultiplier();
        double scaledPrice = (double) priceThousands * PERCENT_SCALE;
        double bargainLimit = fullPrice * profile.bargainBelowPercent();
        return scaledPrice < bargainLimit;
    }

    private static void requireListingPercent(int percent) {
        if (percent < LOWEST_PERCENT || percent > SaleListing.MAXIMUM_PERCENT) {
            throw new IllegalArgumentException("price percent must be between " + LOWEST_PERCENT + " and "
                    + SaleListing.MAXIMUM_PERCENT + ", found " + percent);
        }
    }
}

package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record MarketLineView(
        int playerId,
        String name,
        String roleLabel,
        String detailLine,
        int stars,
        int maxStars,
        String saleMark,
        String priceLabel,
        String roleSymbol) {

    private static final String NO_PRICE = "";
    private static final String NO_SYMBOL = "";

    public MarketLineView(
            int playerId,
            String name,
            String roleLabel,
            String detailLine,
            int stars,
            int maxStars,
            String saleMark) {
        this(playerId, name, roleLabel, detailLine, stars, maxStars, saleMark, NO_PRICE, NO_SYMBOL);
    }

    public MarketLineView {
        Objects.requireNonNull(name, "market line name must not be null");
        Objects.requireNonNull(roleLabel, "market line role label must not be null");
        Objects.requireNonNull(detailLine, "market line detail line must not be null");
        Objects.requireNonNull(saleMark, "market line sale mark must not be null");
        Objects.requireNonNull(priceLabel, "market line price label must not be null");
        Objects.requireNonNull(roleSymbol, "market line role symbol must not be null");
        requirePositivePlayerId(playerId);
        requireStarsWithinMaxStars(name, stars, maxStars);
    }

    private static void requirePositivePlayerId(int playerId) {
        if (playerId < 1) {
            throw new IllegalArgumentException("market line player id must be positive, was " + playerId);
        }
    }

    private static void requireStarsWithinMaxStars(String name, int stars, int maxStars) {
        if (stars < SquadPlayerView.MIN_STARS || stars > maxStars) {
            String message = "stars of " + name + " must be between " + SquadPlayerView.MIN_STARS + " and "
                    + maxStars + ", were " + stars;
            throw new IllegalArgumentException(message);
        }
    }
}

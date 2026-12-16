package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record SquadPlayerView(
        int index,
        String name,
        String roleLabel,
        int stars,
        String letter,
        boolean outOfPosition,
        String statusLabel,
        boolean selectable,
        boolean youth,
        String contractMark,
        String saleMark,
        String roleSymbol) {

    public static final int MIN_STARS = 1;

    private static final String NO_CONTRACT_MARK = "";
    private static final String NO_SALE_MARK = "";
    private static final String NO_ROLE_SYMBOL = "";

    public SquadPlayerView(
            int index,
            String name,
            String roleLabel,
            int stars,
            String letter,
            boolean outOfPosition,
            String statusLabel,
            boolean selectable,
            boolean youth) {
        this(index, name, roleLabel, stars, letter, outOfPosition, statusLabel, selectable, youth,
                NO_CONTRACT_MARK);
    }

    public SquadPlayerView(
            int index,
            String name,
            String roleLabel,
            int stars,
            String letter,
            boolean outOfPosition,
            String statusLabel,
            boolean selectable,
            boolean youth,
            String contractMark) {
        this(index, name, roleLabel, stars, letter, outOfPosition, statusLabel, selectable, youth, contractMark,
                NO_SALE_MARK);
    }

    public SquadPlayerView(
            int index,
            String name,
            String roleLabel,
            int stars,
            String letter,
            boolean outOfPosition,
            String statusLabel,
            boolean selectable,
            boolean youth,
            String contractMark,
            String saleMark) {
        this(index, name, roleLabel, stars, letter, outOfPosition, statusLabel, selectable, youth, contractMark,
                saleMark, NO_ROLE_SYMBOL);
    }

    public SquadPlayerView {
        Objects.requireNonNull(name, "squad player name must not be null");
        Objects.requireNonNull(roleLabel, "squad player role label must not be null");
        Objects.requireNonNull(letter, "squad player letter must not be null");
        Objects.requireNonNull(statusLabel, "squad player status label must not be null");
        Objects.requireNonNull(contractMark, "squad player contract mark must not be null");
        Objects.requireNonNull(saleMark, "squad player sale mark must not be null");
        Objects.requireNonNull(roleSymbol, "squad player role symbol must not be null");
        requireAtLeastMinimumStars(name, stars);
        requireNonNegativeIndex(name, index);
    }

    public SquadPlayerView withSaleMark(String newSaleMark) {
        return new SquadPlayerView(index, name, roleLabel, stars, letter, outOfPosition, statusLabel, selectable,
                youth, contractMark, newSaleMark, roleSymbol);
    }

    public SquadPlayerView withRoleSymbol(String newRoleSymbol) {
        return new SquadPlayerView(index, name, roleLabel, stars, letter, outOfPosition, statusLabel, selectable,
                youth, contractMark, saleMark, newRoleSymbol);
    }

    private static void requireAtLeastMinimumStars(String name, int stars) {
        if (stars < MIN_STARS) {
            String message = "stars of " + name + " must be at least " + MIN_STARS + ", were " + stars;
            throw new IllegalArgumentException(message);
        }
    }

    private static void requireNonNegativeIndex(String name, int index) {
        if (index < 0) {
            String message = "index of " + name + " must not be negative, was " + index;
            throw new IllegalArgumentException(message);
        }
    }
}

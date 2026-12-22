package org.tasktelemetry.matchsimulator.coach.lineup;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Team;

public final class SideSelection {

    private static final List<Player> NO_PLAYERS = List.of();
    private static final SideSelection FREE = new SideSelection(NO_PLAYERS, null, Team.NEUTRAL_STRENGTH_FACTOR);

    private final List<Player> unavailable;
    private final LineupDraft humanLineup;
    private final double strengthFactor;

    private SideSelection(List<Player> unavailable, LineupDraft humanLineup, double strengthFactor) {
        this.unavailable = unavailable;
        this.humanLineup = humanLineup;
        this.strengthFactor = strengthFactor;
    }

    public static SideSelection free() {
        return FREE;
    }

    public static SideSelection of(List<Player> unavailable) {
        Objects.requireNonNull(unavailable, "unavailable players must not be null");
        List<Player> copy = List.copyOf(unavailable);
        return new SideSelection(copy, null, Team.NEUTRAL_STRENGTH_FACTOR);
    }

    public static SideSelection chosen(List<Player> unavailable, LineupDraft draft) {
        Objects.requireNonNull(unavailable, "unavailable players must not be null");
        Objects.requireNonNull(draft, "lineup draft must not be null");
        List<Player> copy = List.copyOf(unavailable);
        return new SideSelection(copy, draft, Team.NEUTRAL_STRENGTH_FACTOR);
    }

    public SideSelection withStrengthFactor(double factor) {
        requireValidStrengthFactor(factor);
        return new SideSelection(unavailable, humanLineup, factor);
    }

    public double strengthFactor() {
        return strengthFactor;
    }

    public List<Player> unavailable() {
        return unavailable;
    }

    public Optional<LineupDraft> humanLineup() {
        return Optional.ofNullable(humanLineup);
    }

    public List<Player> availableAmong(List<Player> players) {
        return players.stream()
                .filter(player -> !unavailable.contains(player))
                .toList();
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof SideSelection that)) {
            return false;
        }
        return unavailable.equals(that.unavailable) && Objects.equals(humanLineup, that.humanLineup)
                && Double.compare(strengthFactor, that.strengthFactor) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(unavailable, humanLineup, strengthFactor);
    }

    @Override
    public String toString() {
        return "SideSelection[unavailable=" + unavailable + ", humanLineup=" + humanLineup
                + ", strengthFactor=" + strengthFactor + "]";
    }

    private static void requireValidStrengthFactor(double factor) {
        if (!Double.isFinite(factor) || factor <= 0.0) {
            throw new IllegalArgumentException("strength factor must be finite and greater than zero, found "
                    + factor);
        }
    }
}

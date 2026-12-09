package org.tasktelemetry.matchsimulator.coach.lineup;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.engine.team.Player;

public final class SideSelection {

    private static final List<Player> NO_PLAYERS = List.of();
    private static final SideSelection FREE = new SideSelection(NO_PLAYERS, null);

    private final List<Player> unavailable;
    private final LineupDraft humanLineup;

    private SideSelection(List<Player> unavailable, LineupDraft humanLineup) {
        this.unavailable = unavailable;
        this.humanLineup = humanLineup;
    }

    public static SideSelection free() {
        return FREE;
    }

    public static SideSelection of(List<Player> unavailable) {
        Objects.requireNonNull(unavailable, "unavailable players must not be null");
        List<Player> copy = List.copyOf(unavailable);
        return new SideSelection(copy, null);
    }

    public static SideSelection chosen(List<Player> unavailable, LineupDraft draft) {
        Objects.requireNonNull(unavailable, "unavailable players must not be null");
        Objects.requireNonNull(draft, "lineup draft must not be null");
        List<Player> copy = List.copyOf(unavailable);
        return new SideSelection(copy, draft);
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
        return unavailable.equals(that.unavailable) && Objects.equals(humanLineup, that.humanLineup);
    }

    @Override
    public int hashCode() {
        return Objects.hash(unavailable, humanLineup);
    }

    @Override
    public String toString() {
        return "SideSelection[unavailable=" + unavailable + ", humanLineup=" + humanLineup + "]";
    }
}

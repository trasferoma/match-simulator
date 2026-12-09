package org.tasktelemetry.matchsimulator.coach.human;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public record LineupDraft(Formation formation, int requiredReserves, Map<Player, LineupLetter> letters) {

    private static final int GOALKEEPERS_REQUIRED = 1;

    public LineupDraft {
        Objects.requireNonNull(formation, "formation must not be null");
        requireAtLeastOneReserve(requiredReserves);
        Objects.requireNonNull(letters, "letters must not be null");
        letters = unmodifiableCopyOf(letters);
    }

    public static LineupDraft empty(Formation formation, int requiredReserves) {
        Map<Player, LineupLetter> noLetters = new LinkedHashMap<>();
        return new LineupDraft(formation, requiredReserves, noLetters);
    }

    public LineupDraft withLetter(Player player, LineupLetter letter) {
        Objects.requireNonNull(player, "player must not be null");
        Objects.requireNonNull(letter, "letter must not be null");
        LineupDraft withoutPreviousLetter = withoutLetter(player);
        if (!withoutPreviousLetter.canAssign(letter)) {
            throw new IllegalArgumentException("letter " + letter + " already has " + assignedOf(letter)
                    + " of " + requiredOf(letter) + " players");
        }
        Map<Player, LineupLetter> updated = new LinkedHashMap<>(withoutPreviousLetter.letters);
        updated.put(player, letter);
        return new LineupDraft(formation, requiredReserves, updated);
    }

    public LineupDraft withoutLetter(Player player) {
        Objects.requireNonNull(player, "player must not be null");
        Map<Player, LineupLetter> updated = new LinkedHashMap<>(letters);
        updated.remove(player);
        return new LineupDraft(formation, requiredReserves, updated);
    }

    public LineupDraft withFormation(Formation newFormation) {
        return new LineupDraft(newFormation, requiredReserves, letters);
    }

    public LineupDraft without(Collection<Player> players) {
        Objects.requireNonNull(players, "players must not be null");
        Map<Player, LineupLetter> updated = new LinkedHashMap<>(letters);
        updated.keySet().removeAll(players);
        return new LineupDraft(formation, requiredReserves, updated);
    }

    public Optional<LineupLetter> letterOf(Player player) {
        LineupLetter assigned = letters.get(player);
        return Optional.ofNullable(assigned);
    }

    public int assignedOf(LineupLetter letter) {
        return (int) letters.values().stream()
                .filter(assigned -> assigned == letter)
                .count();
    }

    public int requiredOf(LineupLetter letter) {
        return switch (letter) {
            case GOALKEEPER -> GOALKEEPERS_REQUIRED;
            case DEFENDER -> formation.playersIn(Role.DEFENDER);
            case MIDFIELDER -> formation.playersIn(Role.MIDFIELDER);
            case FORWARD -> formation.playersIn(Role.FORWARD);
            case RESERVE -> requiredReserves;
        };
    }

    public int surplusOf(LineupLetter letter) {
        int assigned = assignedOf(letter);
        int required = requiredOf(letter);
        return Math.max(0, assigned - required);
    }

    public boolean canAssign(LineupLetter letter) {
        return assignedOf(letter) < requiredOf(letter);
    }

    public boolean isComplete() {
        return Arrays.stream(LineupLetter.values())
                .allMatch(letter -> assignedOf(letter) == requiredOf(letter));
    }

    public boolean isOutOfPosition(Player player) {
        Optional<LineupLetter> letter = letterOf(player);
        if (letter.isEmpty()) {
            return false;
        }
        LineupLetter assigned = letter.get();
        Optional<Role> letterRole = assigned.role();
        return letterRole.isPresent() && letterRole.get() != player.role();
    }

    private static void requireAtLeastOneReserve(int requiredReserves) {
        if (requiredReserves < 1) {
            throw new IllegalArgumentException("required reserves must be at least 1, was " + requiredReserves);
        }
    }

    private static Map<Player, LineupLetter> unmodifiableCopyOf(Map<Player, LineupLetter> source) {
        Map<Player, LineupLetter> copy = new LinkedHashMap<>();
        for (Map.Entry<Player, LineupLetter> entry : source.entrySet()) {
            Player player = Objects.requireNonNull(entry.getKey(), "letters must not contain a null player");
            LineupLetter letter = Objects.requireNonNull(entry.getValue(), "letters must not contain a null letter");
            copy.put(player, letter);
        }
        return Collections.unmodifiableMap(copy);
    }
}

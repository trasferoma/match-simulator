package org.tasktelemetry.matchsimulator.league.cup;

import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.league.model.Fixture;

public record CupDraw(int turn, List<Fixture> ties, List<String> byes) {

    public CupDraw {
        Objects.requireNonNull(ties, "cup draw ties must not be null");
        Objects.requireNonNull(byes, "cup draw byes must not be null");
        ties = List.copyOf(ties);
        byes = List.copyOf(byes);
        requireTurnFromOne(turn);
        requireAtLeastOneTie(ties);
    }

    public OptionalInt tieIndexOf(String team) {
        Objects.requireNonNull(team, "team must not be null");
        return IntStream.range(0, ties.size())
                .filter(tieIndex -> isPlayedBy(ties.get(tieIndex), team))
                .findFirst();
    }

    private static boolean isPlayedBy(Fixture tie, String team) {
        return tie.home().equals(team) || tie.away().equals(team);
    }

    private static void requireTurnFromOne(int turn) {
        if (turn < 1) {
            throw new IllegalArgumentException("a cup turn is numbered from 1, found " + turn);
        }
    }

    private static void requireAtLeastOneTie(List<Fixture> ties) {
        if (ties.isEmpty()) {
            throw new IllegalArgumentException("a cup draw needs at least one tie");
        }
    }
}

package org.tasktelemetry.matchsimulator.league.model;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

public record CupTurnResult(int turn, List<CupTie> ties, List<String> byes) {

    public CupTurnResult {
        Objects.requireNonNull(ties, "cup turn ties must not be null");
        Objects.requireNonNull(byes, "cup turn byes must not be null");
        ties = List.copyOf(ties);
        byes = List.copyOf(byes);
        requireTurnFromOne(turn);
        requireAtLeastOneTie(ties);
        List<String> participants = participantsOf(ties, byes);
        requireNoRepeatedTeam(participants);
    }

    public int survivorsAtStart() {
        return 2 * ties.size() + byes.size();
    }

    public List<String> teamsThrough() {
        Stream<String> winners = ties.stream().map(CupTie::winner);
        Stream<String> passing = byes.stream();
        return Stream.concat(winners, passing).toList();
    }

    public List<String> participants() {
        return participantsOf(ties, byes);
    }

    private static List<String> participantsOf(List<CupTie> ties, List<String> byes) {
        Stream<String> played = ties.stream().flatMap(tie -> Stream.of(tie.home(), tie.away()));
        Stream<String> passing = byes.stream();
        return Stream.concat(played, passing).toList();
    }

    private static void requireTurnFromOne(int turn) {
        if (turn < 1) {
            throw new IllegalArgumentException("a cup turn is numbered from 1, found " + turn);
        }
    }

    private static void requireAtLeastOneTie(List<CupTie> ties) {
        if (ties.isEmpty()) {
            throw new IllegalArgumentException("a cup turn needs at least one tie");
        }
    }

    private static void requireNoRepeatedTeam(List<String> participants) {
        Set<String> seen = new LinkedHashSet<>();
        for (String team : participants) {
            if (!seen.add(team)) {
                throw new IllegalArgumentException(
                        "a team appears once in a cup turn, between ties and byes, repeated: " + team);
            }
        }
    }
}

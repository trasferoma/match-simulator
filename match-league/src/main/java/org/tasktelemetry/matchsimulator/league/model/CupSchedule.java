package org.tasktelemetry.matchsimulator.league.model;

import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

public record CupSchedule(List<Integer> turnsAfterRound) {

    private static final int MINIMUM_TEAMS = 2;

    public CupSchedule {
        Objects.requireNonNull(turnsAfterRound, "cup turns after round must not be null");
        turnsAfterRound = List.copyOf(turnsAfterRound);
        requireRoundsFromOne(turnsAfterRound);
        requireStrictlyIncreasingRounds(turnsAfterRound);
    }

    public static CupSchedule none() {
        List<Integer> noRounds = List.of();
        return new CupSchedule(noRounds);
    }

    public static int turnsNeeded(int teamCount) {
        if (teamCount < MINIMUM_TEAMS) {
            throw new IllegalArgumentException(
                    "a cup needs at least " + MINIMUM_TEAMS + " teams, found " + teamCount);
        }
        return Integer.SIZE - Integer.numberOfLeadingZeros(teamCount - 1);
    }

    public static CupSchedule spreadOver(int teamCount, int roundCount) {
        int turns = turnsNeeded(teamCount);
        int roundsBeforeTheLast = roundCount - 1;
        requireRoomForTurns(turns, roundsBeforeTheLast, roundCount);
        List<Integer> rounds = IntStream.rangeClosed(1, turns)
                .mapToObj(turn -> turn * roundsBeforeTheLast / turns)
                .toList();
        return new CupSchedule(rounds);
    }

    public int turnCount() {
        return turnsAfterRound.size();
    }

    public int afterRoundOfTurn(int turn) {
        if (turn < 1 || turn > turnsAfterRound.size()) {
            throw new IllegalArgumentException(
                    "cup turn must be between 1 and " + turnsAfterRound.size() + ", was " + turn);
        }
        return turnsAfterRound.get(turn - 1);
    }

    private static void requireRoomForTurns(int turns, int roundsBeforeTheLast, int roundCount) {
        if (roundsBeforeTheLast < turns) {
            throw new IllegalArgumentException("a cup of " + turns + " turns needs at least " + (turns + 1)
                    + " rounds in the season, found " + roundCount);
        }
    }

    private static void requireRoundsFromOne(List<Integer> rounds) {
        for (int round : rounds) {
            if (round < 1) {
                throw new IllegalArgumentException("a cup turn follows a round numbered from 1, found " + round);
            }
        }
    }

    private static void requireStrictlyIncreasingRounds(List<Integer> rounds) {
        for (int index = 1; index < rounds.size(); index++) {
            if (rounds.get(index) <= rounds.get(index - 1)) {
                throw new IllegalArgumentException("cup turns must follow strictly increasing rounds, found "
                        + rounds.get(index - 1) + " then " + rounds.get(index));
            }
        }
    }
}

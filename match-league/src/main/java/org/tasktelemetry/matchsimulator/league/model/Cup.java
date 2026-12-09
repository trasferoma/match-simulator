package org.tasktelemetry.matchsimulator.league.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

public record Cup(CupSchedule schedule, List<CupTurnResult> closedTurns) {

    public Cup {
        Objects.requireNonNull(schedule, "cup schedule must not be null");
        Objects.requireNonNull(closedTurns, "cup closed turns must not be null");
        closedTurns = List.copyOf(closedTurns);
        requireNoMoreTurnsThanScheduled(schedule, closedTurns);
        requireConsecutiveTurns(closedTurns);
        requireNoEliminatedTeamPlaysAgain(closedTurns);
        requireFinalTurnIsASingleTie(schedule, closedTurns);
    }

    public static Cup none() {
        CupSchedule noSchedule = CupSchedule.none();
        List<CupTurnResult> noTurns = List.of();
        return new Cup(noSchedule, noTurns);
    }

    public static Cup scheduled(CupSchedule schedule) {
        List<CupTurnResult> noTurns = List.of();
        return new Cup(schedule, noTurns);
    }

    public Cup withClosedTurn(CupTurnResult result) {
        Objects.requireNonNull(result, "cup turn result must not be null");
        List<CupTurnResult> turns = new ArrayList<>(closedTurns);
        turns.add(result);
        return new Cup(schedule, turns);
    }

    public boolean isScheduled() {
        return schedule.turnCount() > 0;
    }

    public int turnCount() {
        return schedule.turnCount();
    }

    public OptionalInt nextTurn() {
        int next = closedTurns.size() + 1;
        return next <= schedule.turnCount() ? OptionalInt.of(next) : OptionalInt.empty();
    }

    public boolean isComplete() {
        return isScheduled() && closedTurns.size() == schedule.turnCount();
    }

    public List<String> survivors(List<String> teamsInLeagueOrder) {
        Objects.requireNonNull(teamsInLeagueOrder, "teams in league order must not be null");
        List<String> eliminated = eliminatedTeams(closedTurns);
        return teamsInLeagueOrder.stream()
                .filter(team -> !eliminated.contains(team))
                .toList();
    }

    public Optional<String> winner() {
        if (!isComplete()) {
            return Optional.empty();
        }
        CupTurnResult finalTurn = closedTurns.getLast();
        CupTie finalTie = finalTurn.ties().getFirst();
        return Optional.of(finalTie.winner());
    }

    public OptionalInt eliminationTurnOf(String team) {
        Objects.requireNonNull(team, "team must not be null");
        return closedTurns.stream()
                .filter(turn -> hasLostIn(turn, team))
                .mapToInt(CupTurnResult::turn)
                .findFirst();
    }

    public int turnsPlayedBy(String team) {
        Objects.requireNonNull(team, "team must not be null");
        long played = closedTurns.stream()
                .flatMap(turn -> turn.ties().stream())
                .filter(tie -> isPlayedBy(tie, team))
                .count();
        return (int) played;
    }

    private static boolean hasLostIn(CupTurnResult turn, String team) {
        return turn.ties().stream().anyMatch(tie -> tie.loser().equals(team));
    }

    private static boolean isPlayedBy(CupTie tie, String team) {
        return tie.home().equals(team) || tie.away().equals(team);
    }

    private static List<String> losersOf(CupTurnResult turn) {
        return turn.ties().stream().map(CupTie::loser).toList();
    }

    private static List<String> eliminatedTeams(List<CupTurnResult> turns) {
        return turns.stream()
                .flatMap(turn -> losersOf(turn).stream())
                .toList();
    }

    private static void requireNoMoreTurnsThanScheduled(CupSchedule schedule, List<CupTurnResult> closedTurns) {
        if (closedTurns.size() > schedule.turnCount()) {
            throw new IllegalArgumentException("a cup of " + schedule.turnCount() + " turns cannot have "
                    + closedTurns.size() + " closed turns");
        }
    }

    private static void requireConsecutiveTurns(List<CupTurnResult> closedTurns) {
        for (int index = 0; index < closedTurns.size(); index++) {
            int expected = index + 1;
            int found = closedTurns.get(index).turn();
            if (found != expected) {
                throw new IllegalArgumentException(
                        "cup turns are closed in order, expected turn " + expected + ", found " + found);
            }
        }
    }

    private static void requireNoEliminatedTeamPlaysAgain(List<CupTurnResult> closedTurns) {
        List<String> eliminated = new ArrayList<>();
        for (CupTurnResult turn : closedTurns) {
            for (String team : turn.participants()) {
                if (eliminated.contains(team)) {
                    throw new IllegalArgumentException(
                            "an eliminated team cannot play again, " + team + " appears in turn " + turn.turn());
                }
            }
            List<String> losers = losersOf(turn);
            eliminated.addAll(losers);
        }
    }

    private static void requireFinalTurnIsASingleTie(CupSchedule schedule, List<CupTurnResult> closedTurns) {
        boolean isComplete = schedule.turnCount() > 0 && closedTurns.size() == schedule.turnCount();
        if (!isComplete) {
            return;
        }
        CupTurnResult finalTurn = closedTurns.getLast();
        boolean isSingleTie = finalTurn.ties().size() == 1 && finalTurn.byes().isEmpty();
        if (!isSingleTie) {
            throw new IllegalArgumentException("the final turn of a cup is one tie without byes, found "
                    + finalTurn.ties().size() + " ties and " + finalTurn.byes().size() + " byes");
        }
    }
}

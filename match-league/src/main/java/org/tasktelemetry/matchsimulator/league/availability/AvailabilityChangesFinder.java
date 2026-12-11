package org.tasktelemetry.matchsimulator.league.availability;

import java.util.List;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;

public final class AvailabilityChangesFinder {

    public AvailabilityChanges find(Absences beforeTheRound, Absences afterTheRound, LeagueTeam team,
            int closedRound) {
        String teamName = team.name();
        List<String> playerNames = rosterNamesOf(team);
        int nextRound = closedRound + 1;
        List<ReturningPlayer> returning = findReturning(beforeTheRound, afterTheRound, teamName, playerNames,
                nextRound);
        List<NewAbsence> newAbsences = findNewAbsences(beforeTheRound, afterTheRound, teamName, playerNames,
                nextRound);
        List<NewAbsence> newlyInjured = keepWithCause(newAbsences, AbsenceCause.INJURED);
        List<NewAbsence> newlySuspended = keepWithCause(newAbsences, AbsenceCause.SUSPENDED);
        return new AvailabilityChanges(returning, newlyInjured, newlySuspended);
    }

    private List<String> rosterNamesOf(LeagueTeam team) {
        return team.squad().players().stream()
                .map(Player::name)
                .toList();
    }

    private List<ReturningPlayer> findReturning(Absences beforeTheRound, Absences afterTheRound, String teamName,
            List<String> playerNames, int nextRound) {
        return playerNames.stream()
                .map(playerName -> findReturn(beforeTheRound, afterTheRound, teamName, playerName, nextRound))
                .flatMap(Optional::stream)
                .toList();
    }

    private List<NewAbsence> findNewAbsences(Absences beforeTheRound, Absences afterTheRound, String teamName,
            List<String> playerNames, int nextRound) {
        return playerNames.stream()
                .map(playerName -> findNewAbsence(beforeTheRound, afterTheRound, teamName, playerName, nextRound))
                .flatMap(Optional::stream)
                .toList();
    }

    private Optional<ReturningPlayer> findReturn(Absences beforeTheRound, Absences afterTheRound, String teamName,
            String playerName, int nextRound) {
        Optional<Absence> absenceBefore = beforeTheRound.of(teamName, playerName);
        Optional<Absence> absenceAfter = afterTheRound.of(teamName, playerName);
        if (absenceBefore.isEmpty() || absenceAfter.isPresent()) {
            return Optional.empty();
        }
        Absence ended = absenceBefore.get();
        if (ended.returnRound() != nextRound) {
            return Optional.empty();
        }
        ReturningPlayer returning = new ReturningPlayer(playerName, ended.cause());
        return Optional.of(returning);
    }

    private Optional<NewAbsence> findNewAbsence(Absences beforeTheRound, Absences afterTheRound, String teamName,
            String playerName, int nextRound) {
        Optional<Absence> absenceBefore = beforeTheRound.of(teamName, playerName);
        Optional<Absence> absenceAfter = afterTheRound.of(teamName, playerName);
        if (absenceBefore.isPresent() || absenceAfter.isEmpty()) {
            return Optional.empty();
        }
        Absence started = absenceAfter.get();
        if (!started.isAbsentAt(nextRound)) {
            return Optional.empty();
        }
        int roundsMissed = started.roundsLeftAt(nextRound);
        NewAbsence newAbsence = new NewAbsence(playerName, started.cause(), roundsMissed);
        return Optional.of(newAbsence);
    }

    private List<NewAbsence> keepWithCause(List<NewAbsence> newAbsences, AbsenceCause cause) {
        return newAbsences.stream()
                .filter(newAbsence -> newAbsence.cause() == cause)
                .toList();
    }
}

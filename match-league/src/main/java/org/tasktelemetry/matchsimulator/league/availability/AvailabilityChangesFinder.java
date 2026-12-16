package org.tasktelemetry.matchsimulator.league.availability;

import java.util.List;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;

public final class AvailabilityChangesFinder {

    public AvailabilityChanges find(Absences beforeTheRound, Absences afterTheRound, LeagueTeam team,
            int closedRound) {
        List<Player> players = team.squad().players();
        int nextRound = closedRound + 1;
        List<ReturningPlayer> returning = findReturning(beforeTheRound, afterTheRound, team, players, nextRound);
        List<NewAbsence> newAbsences = findNewAbsences(beforeTheRound, afterTheRound, team, players, nextRound);
        List<NewAbsence> newlyInjured = keepWithCause(newAbsences, AbsenceCause.INJURED);
        List<NewAbsence> newlySuspended = keepWithCause(newAbsences, AbsenceCause.SUSPENDED);
        return new AvailabilityChanges(returning, newlyInjured, newlySuspended);
    }

    private List<ReturningPlayer> findReturning(Absences beforeTheRound, Absences afterTheRound, LeagueTeam team,
            List<Player> players, int nextRound) {
        return players.stream()
                .map(player -> findReturn(beforeTheRound, afterTheRound, team, player, nextRound))
                .flatMap(Optional::stream)
                .toList();
    }

    private List<NewAbsence> findNewAbsences(Absences beforeTheRound, Absences afterTheRound, LeagueTeam team,
            List<Player> players, int nextRound) {
        return players.stream()
                .map(player -> findNewAbsence(beforeTheRound, afterTheRound, team, player, nextRound))
                .flatMap(Optional::stream)
                .toList();
    }

    private Optional<ReturningPlayer> findReturn(Absences beforeTheRound, Absences afterTheRound, LeagueTeam team,
            Player player, int nextRound) {
        PlayerId id = team.idOf(player.name());
        Optional<Absence> absenceBefore = beforeTheRound.absenceOf(id);
        Optional<Absence> absenceAfter = afterTheRound.absenceOf(id);
        if (absenceBefore.isEmpty() || absenceAfter.isPresent()) {
            return Optional.empty();
        }
        Absence ended = absenceBefore.get();
        if (ended.returnRound() != nextRound) {
            return Optional.empty();
        }
        ReturningPlayer returning = new ReturningPlayer(player.name(), ended.cause());
        return Optional.of(returning);
    }

    private Optional<NewAbsence> findNewAbsence(Absences beforeTheRound, Absences afterTheRound, LeagueTeam team,
            Player player, int nextRound) {
        PlayerId id = team.idOf(player.name());
        Optional<Absence> absenceBefore = beforeTheRound.absenceOf(id);
        Optional<Absence> absenceAfter = afterTheRound.absenceOf(id);
        if (absenceBefore.isPresent() || absenceAfter.isEmpty()) {
            return Optional.empty();
        }
        Absence started = absenceAfter.get();
        if (!started.isAbsentAt(nextRound)) {
            return Optional.empty();
        }
        int roundsMissed = started.roundsLeftAt(nextRound);
        NewAbsence newAbsence = new NewAbsence(player.name(), started.cause(), roundsMissed);
        return Optional.of(newAbsence);
    }

    private List<NewAbsence> keepWithCause(List<NewAbsence> newAbsences, AbsenceCause cause) {
        return newAbsences.stream()
                .filter(newAbsence -> newAbsence.cause() == cause)
                .toList();
    }
}

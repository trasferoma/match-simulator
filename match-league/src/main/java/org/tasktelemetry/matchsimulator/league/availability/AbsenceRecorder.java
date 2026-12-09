package org.tasktelemetry.matchsimulator.league.availability;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.event.InjurySeverity;
import org.tasktelemetry.matchsimulator.summary.MatchIncident;

public final class AbsenceRecorder {

    private final AvailabilityProfile profile;

    public AbsenceRecorder(AvailabilityProfile profile) {
        this.profile = Objects.requireNonNull(profile, "availability profile must not be null");
    }

    public Absences record(Absences current, int round, List<TeamIncident> incidents) {
        Objects.requireNonNull(current, "current absences must not be null");
        Objects.requireNonNull(incidents, "incidents must not be null");
        Absences stillAbsent = removeThoseBackByNextRound(current, round);
        Absences updated = stillAbsent;
        for (TeamIncident incident : incidents) {
            Objects.requireNonNull(incident, "incidents must not contain null");
            requireCouldPlay(current, updated, round, incident);
            updated = addAbsenceOf(updated, round, incident);
        }
        return updated;
    }

    private Absences removeThoseBackByNextRound(Absences current, int round) {
        int nextRound = round + 1;
        return current.retaining(absence -> absence.isAbsentAt(nextRound));
    }

    private void requireCouldPlay(Absences current, Absences updated, int round, TeamIncident incident) {
        String teamName = incident.teamName();
        String playerName = incident.incident().player().name();
        boolean wasAbsent = current.isAbsentAt(teamName, playerName, round);
        boolean alreadyHasAnIncident = updated.of(teamName, playerName).isPresent();
        if (wasAbsent || alreadyHasAnIncident) {
            throw new IllegalStateException("player " + playerName + " of " + teamName
                    + " cannot have an incident in round " + round + " because he is not available");
        }
    }

    private Absences addAbsenceOf(Absences absences, int round, TeamIncident incident) {
        String teamName = incident.teamName();
        String playerName = incident.incident().player().name();
        MatchIncident matchIncident = incident.incident();
        Absence absence = absenceAfter(round, matchIncident);
        return absences.with(teamName, playerName, absence);
    }

    private Absence absenceAfter(int round, MatchIncident incident) {
        return switch (incident) {
            case MatchIncident.SentOff sentOff -> suspensionAfter(round);
            case MatchIncident.Injured injured -> injuryAfter(round, injured);
        };
    }

    private Absence suspensionAfter(int round) {
        int returnRound = round + profile.suspensionRounds() + 1;
        return new Absence(AbsenceCause.SUSPENDED, returnRound);
    }

    private Absence injuryAfter(int round, MatchIncident.Injured injured) {
        InjurySeverity severity = injured.severity();
        int injuryRounds = profile.roundsOf(severity);
        int returnRound = round + injuryRounds + 1;
        return new Absence(AbsenceCause.INJURED, returnRound);
    }
}

package org.tasktelemetry.matchsimulator.league.availability;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

import org.tasktelemetry.matchsimulator.league.model.PlayerId;

public final class Absences {

    private static final Absences NONE = withoutAbsences();

    private final Map<PlayerId, Absence> absenceByPlayer;

    private Absences(Map<PlayerId, Absence> absenceByPlayer) {
        this.absenceByPlayer = absenceByPlayer;
    }

    public static Absences none() {
        return NONE;
    }

    private static Absences withoutAbsences() {
        Map<PlayerId, Absence> noAbsences = new LinkedHashMap<>();
        return new Absences(noAbsences);
    }

    public Optional<Absence> absenceOf(PlayerId id) {
        Objects.requireNonNull(id, "player id must not be null");
        Absence absence = absenceByPlayer.get(id);
        return Optional.ofNullable(absence);
    }

    public boolean isAbsentAt(PlayerId id, int round) {
        Optional<Absence> absence = absenceOf(id);
        return absence.isPresent() && absence.get().isAbsentAt(round);
    }

    public Absences with(PlayerId id, Absence absence) {
        Objects.requireNonNull(id, "player id must not be null");
        Objects.requireNonNull(absence, "absence must not be null");
        Map<PlayerId, Absence> updated = new LinkedHashMap<>(absenceByPlayer);
        updated.put(id, absence);
        return new Absences(updated);
    }

    public Absences retaining(Predicate<Absence> keep) {
        Objects.requireNonNull(keep, "predicate must not be null");
        Map<PlayerId, Absence> kept = new LinkedHashMap<>();
        for (Map.Entry<PlayerId, Absence> entry : absenceByPlayer.entrySet()) {
            if (keep.test(entry.getValue())) {
                kept.put(entry.getKey(), entry.getValue());
            }
        }
        return new Absences(kept);
    }

    public List<Entry> entries() {
        List<Entry> entries = new ArrayList<>();
        for (Map.Entry<PlayerId, Absence> mapEntry : absenceByPlayer.entrySet()) {
            Entry entry = new Entry(mapEntry.getKey(), mapEntry.getValue());
            entries.add(entry);
        }
        return List.copyOf(entries);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Absences absences && absenceByPlayer.equals(absences.absenceByPlayer);
    }

    @Override
    public int hashCode() {
        return absenceByPlayer.hashCode();
    }

    @Override
    public String toString() {
        return "Absences" + entries();
    }

    public record Entry(PlayerId playerId, Absence absence) {

        public Entry {
            Objects.requireNonNull(playerId, "entry player id must not be null");
            Objects.requireNonNull(absence, "entry absence must not be null");
        }
    }
}

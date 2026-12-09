package org.tasktelemetry.matchsimulator.league.availability;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

public final class Absences {

    private static final Absences NONE = withoutAbsences();

    private final Map<PlayerKey, Absence> absenceByPlayer;

    private Absences(Map<PlayerKey, Absence> absenceByPlayer) {
        this.absenceByPlayer = absenceByPlayer;
    }

    public static Absences none() {
        return NONE;
    }

    private static Absences withoutAbsences() {
        Map<PlayerKey, Absence> noAbsences = new LinkedHashMap<>();
        return new Absences(noAbsences);
    }

    public Optional<Absence> of(String teamName, String playerName) {
        Objects.requireNonNull(teamName, "team name must not be null");
        Objects.requireNonNull(playerName, "player name must not be null");
        PlayerKey key = new PlayerKey(teamName, playerName);
        Absence absence = absenceByPlayer.get(key);
        return Optional.ofNullable(absence);
    }

    public boolean isAbsentAt(String teamName, String playerName, int round) {
        Optional<Absence> absence = of(teamName, playerName);
        return absence.isPresent() && absence.get().isAbsentAt(round);
    }

    public Absences with(String teamName, String playerName, Absence absence) {
        Objects.requireNonNull(teamName, "team name must not be null");
        Objects.requireNonNull(playerName, "player name must not be null");
        Objects.requireNonNull(absence, "absence must not be null");
        Map<PlayerKey, Absence> updated = new LinkedHashMap<>(absenceByPlayer);
        PlayerKey key = new PlayerKey(teamName, playerName);
        updated.put(key, absence);
        return new Absences(updated);
    }

    public Absences retaining(Predicate<Absence> keep) {
        Objects.requireNonNull(keep, "predicate must not be null");
        Map<PlayerKey, Absence> kept = new LinkedHashMap<>();
        for (Map.Entry<PlayerKey, Absence> entry : absenceByPlayer.entrySet()) {
            if (keep.test(entry.getValue())) {
                kept.put(entry.getKey(), entry.getValue());
            }
        }
        return new Absences(kept);
    }

    public List<Entry> entries() {
        List<Entry> entries = new ArrayList<>();
        for (Map.Entry<PlayerKey, Absence> mapEntry : absenceByPlayer.entrySet()) {
            PlayerKey key = mapEntry.getKey();
            Entry entry = new Entry(key.teamName(), key.playerName(), mapEntry.getValue());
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

    public record Entry(String teamName, String playerName, Absence absence) {

        public Entry {
            Objects.requireNonNull(teamName, "entry team name must not be null");
            Objects.requireNonNull(playerName, "entry player name must not be null");
            Objects.requireNonNull(absence, "entry absence must not be null");
        }
    }

    private record PlayerKey(String teamName, String playerName) {
    }
}

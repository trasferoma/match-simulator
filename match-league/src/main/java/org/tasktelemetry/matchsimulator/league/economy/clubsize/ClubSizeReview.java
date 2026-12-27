package org.tasktelemetry.matchsimulator.league.economy.clubsize;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public record ClubSizeReview(Map<String, ClubSizeVerdict> verdictByTeam) {

    private static final Map<String, ClubSizeVerdict> NO_VERDICTS = Collections.emptyMap();
    private static final ClubSizeReview NONE = new ClubSizeReview(NO_VERDICTS);

    public ClubSizeReview {
        Objects.requireNonNull(verdictByTeam, "club size review must not be null");
        verdictByTeam = copyOf(verdictByTeam);
    }

    public static ClubSizeReview none() {
        return NONE;
    }

    public Optional<ClubSizeVerdict> verdictOf(String teamName) {
        ClubSizeVerdict verdict = verdictByTeam.get(teamName);
        return Optional.ofNullable(verdict);
    }

    public Optional<ClubSizeVerdict> changeOf(String teamName) {
        return verdictOf(teamName).filter(ClubSizeVerdict::isChange);
    }

    public Map<String, ClubSizeVerdict> changes() {
        Map<String, ClubSizeVerdict> changes = new LinkedHashMap<>();
        for (Map.Entry<String, ClubSizeVerdict> entry : verdictByTeam.entrySet()) {
            if (entry.getValue().isChange()) {
                changes.put(entry.getKey(), entry.getValue());
            }
        }
        return Collections.unmodifiableMap(changes);
    }

    private static Map<String, ClubSizeVerdict> copyOf(Map<String, ClubSizeVerdict> source) {
        Map<String, ClubSizeVerdict> copy = new LinkedHashMap<>();
        for (Map.Entry<String, ClubSizeVerdict> entry : source.entrySet()) {
            String teamName = Objects.requireNonNull(entry.getKey(), "club size review team name must not be null");
            ClubSizeVerdict verdict = Objects.requireNonNull(entry.getValue(),
                    "club size review verdict of " + teamName + " must not be null");
            copy.put(teamName, verdict);
        }
        return Collections.unmodifiableMap(copy);
    }
}

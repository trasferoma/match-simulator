package org.tasktelemetry.matchsimulator.calibration.fatigue;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.event.FatigueBand;

public record TeamFatigue(Map<Integer, BandCounts> countsAtCheckpoints, List<PitchPlayerState> playersAtEnd,
        MinuteSample firstTiredMinutes, MinuteSample fullMatchFirstTiredMinutes, int fullMatchPlayersNeverTired,
        MinuteSample firstExhaustedMinutes, int substitutions, List<PlayerFatigueHistory> playedHistories) {

    public TeamFatigue {
        Objects.requireNonNull(countsAtCheckpoints, "counts at checkpoints must not be null");
        Objects.requireNonNull(playersAtEnd, "players at the end must not be null");
        Objects.requireNonNull(firstTiredMinutes, "first tired minutes must not be null");
        Objects.requireNonNull(fullMatchFirstTiredMinutes, "full match first tired minutes must not be null");
        Objects.requireNonNull(firstExhaustedMinutes, "first exhausted minutes must not be null");
        Objects.requireNonNull(playedHistories, "played histories must not be null");
        Map<Integer, BandCounts> countsCopy = new LinkedHashMap<>(countsAtCheckpoints);
        countsAtCheckpoints = Collections.unmodifiableMap(countsCopy);
        playersAtEnd = List.copyOf(playersAtEnd);
        playedHistories = List.copyOf(playedHistories);
    }

    public int exhaustedPlayers() {
        return firstExhaustedMinutes.size();
    }

    public int exhaustedPlayersAtEnd() {
        return (int) playersAtEnd.stream()
                .filter(player -> player.band() == FatigueBand.EXHAUSTED)
                .count();
    }

    public boolean hasExhaustedPlayers() {
        return !firstExhaustedMinutes.isEmpty();
    }

    public double firstExhaustedMinute() {
        return firstExhaustedMinutes.min();
    }
}

package org.tasktelemetry.matchsimulator.calibration.fatigue;

import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

import org.tasktelemetry.matchsimulator.engine.event.FatigueBand;

public final class FatigueStatistics {

    private final List<MatchFatigue> matches;
    private final List<TeamFatigue> teams;
    private final FatigueMeterConfig config;

    public FatigueStatistics(List<MatchFatigue> matches, FatigueMeterConfig config) {
        Objects.requireNonNull(matches, "matches must not be null");
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.matches = List.copyOf(matches);
        this.teams = this.matches.stream()
                .flatMap(match -> match.teams().stream())
                .toList();
    }

    public int matchCount() {
        return matches.size();
    }

    public int teamMatchCount() {
        return teams.size();
    }

    public BandCounts countsAt(int minute) {
        BandCounts nobody = BandCounts.none();
        return teams.stream()
                .map(team -> team.countsAtCheckpoints().get(minute))
                .reduce(nobody, BandCounts::plus);
    }

    public double shareOfMatchesWithExhaustedPlayers() {
        long withExhausted = matches.stream()
                .filter(MatchFatigue::hasExhaustedPlayers)
                .count();
        return (double) withExhausted / matches.size();
    }

    public IntSummaryStatistics exhaustedPlayersPerTeam() {
        return teams.stream()
                .mapToInt(TeamFatigue::exhaustedPlayers)
                .summaryStatistics();
    }

    public IntSummaryStatistics exhaustedPlayersAtEndPerTeam() {
        return teams.stream()
                .mapToInt(TeamFatigue::exhaustedPlayersAtEnd)
                .summaryStatistics();
    }

    public MinuteSample firstExhaustedMinutePerTeam() {
        List<Double> minutes = teams.stream()
                .filter(TeamFatigue::hasExhaustedPlayers)
                .map(TeamFatigue::firstExhaustedMinute)
                .toList();
        return new MinuteSample(minutes);
    }

    public double shareOfExhaustionsBeforeLateMinute() {
        MinuteSample exhaustions = exhaustionMinutes();
        if (exhaustions.isEmpty()) {
            return 0.0;
        }
        long early = exhaustions.minutes().stream()
                .filter(minute -> minute < config.lateExhaustionMinute())
                .count();
        return (double) early / exhaustions.size();
    }

    public MinuteSample firstTiredMinutes() {
        List<MinuteSample> samples = teams.stream()
                .map(TeamFatigue::firstTiredMinutes)
                .toList();
        return MinuteSample.combining(samples);
    }

    public MinuteSample fullMatchFirstTiredMinutes() {
        List<MinuteSample> samples = teams.stream()
                .map(TeamFatigue::fullMatchFirstTiredMinutes)
                .toList();
        return MinuteSample.combining(samples);
    }

    public int fullMatchPlayersNeverTired() {
        return teams.stream()
                .mapToInt(TeamFatigue::fullMatchPlayersNeverTired)
                .sum();
    }

    public BandCounts endCountsOf(Predicate<PitchPlayerState> group) {
        List<FatigueBand> bands = teams.stream()
                .flatMap(team -> team.playersAtEnd().stream())
                .filter(group)
                .map(PitchPlayerState::band)
                .toList();
        return BandCounts.of(bands);
    }

    public FatigueExposure exposureOf(Predicate<PlayerFatigueHistory> group) {
        List<PlayerFatigueHistory> histories = teams.stream()
                .flatMap(team -> team.playedHistories().stream())
                .filter(group)
                .toList();
        return FatigueExposure.of(histories);
    }

    public double substitutionsPerTeam() {
        return teams.stream()
                .mapToInt(TeamFatigue::substitutions)
                .average()
                .orElse(0.0);
    }

    private MinuteSample exhaustionMinutes() {
        List<MinuteSample> samples = teams.stream()
                .map(TeamFatigue::firstExhaustedMinutes)
                .toList();
        return MinuteSample.combining(samples);
    }
}

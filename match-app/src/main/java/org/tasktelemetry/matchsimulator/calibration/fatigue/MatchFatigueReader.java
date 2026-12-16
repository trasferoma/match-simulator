package org.tasktelemetry.matchsimulator.calibration.fatigue;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.coach.reading.FatigueReading;
import org.tasktelemetry.matchsimulator.coach.reading.LineupReading;
import org.tasktelemetry.matchsimulator.coach.reading.MatchReader;
import org.tasktelemetry.matchsimulator.coach.reading.MatchReading;
import org.tasktelemetry.matchsimulator.coach.reading.PlayedTime;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.FatigueBand;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

final class MatchFatigueReader {

    private final MatchReader matchReader;
    private final FatigueMeterConfig config;

    MatchFatigueReader(MatchReader matchReader, FatigueMeterConfig config) {
        this.matchReader = Objects.requireNonNull(matchReader, "match reader must not be null");
        this.config = Objects.requireNonNull(config, "config must not be null");
    }

    MatchFatigue read(Team home, Team away, List<MatchEvent> events) {
        MatchReading opening = matchReader.begin(home, away);
        ReplayedMatch replayed = replay(opening, events);
        FatigueOnsets onsets = FatigueOnsets.from(events);
        TeamFatigue homeFatigue = readTeam(MatchSide.HOME, home, replayed, onsets, events);
        TeamFatigue awayFatigue = readTeam(MatchSide.AWAY, away, replayed, onsets, events);
        return new MatchFatigue(homeFatigue, awayFatigue);
    }

    private ReplayedMatch replay(MatchReading opening, List<MatchEvent> events) {
        Map<Integer, MatchReading> atCheckpoints = new LinkedHashMap<>();
        List<Integer> checkpointMinutes = config.checkpointMinutes();
        Deque<Integer> pendingMinutes = new ArrayDeque<>(checkpointMinutes);
        MatchReading reading = opening;
        for (MatchEvent event : events) {
            int eventSeconds = secondsOf(event);
            takeSnapshotsReachedBy(eventSeconds, pendingMinutes, reading, atCheckpoints);
            List<MatchEvent> singleEvent = List.of(event);
            reading = matchReader.advance(reading, singleEvent);
        }
        int endOfMatchSeconds = Integer.MAX_VALUE;
        takeSnapshotsReachedBy(endOfMatchSeconds, pendingMinutes, reading, atCheckpoints);
        return new ReplayedMatch(atCheckpoints, reading);
    }

    private int secondsOf(MatchEvent event) {
        MatchTime time = event.time();
        PlayedTime playedTime = PlayedTime.at(time);
        return playedTime.seconds();
    }

    private void takeSnapshotsReachedBy(int seconds, Deque<Integer> pendingMinutes, MatchReading reading,
            Map<Integer, MatchReading> atCheckpoints) {
        while (isNextCheckpointReached(pendingMinutes, seconds)) {
            Integer minute = pendingMinutes.removeFirst();
            atCheckpoints.put(minute, reading);
        }
    }

    private boolean isNextCheckpointReached(Deque<Integer> pendingMinutes, int seconds) {
        if (pendingMinutes.isEmpty()) {
            return false;
        }
        int nextMinute = pendingMinutes.peekFirst();
        long checkpointSeconds = (long) nextMinute * MatchPeriod.SECONDS_PER_MINUTE;
        return checkpointSeconds <= seconds;
    }

    private TeamFatigue readTeam(MatchSide side, Team team, ReplayedMatch replayed, FatigueOnsets onsets,
            List<MatchEvent> events) {
        MatchReading atEnd = replayed.atEnd();
        LineupReading endLineup = atEnd.lineupOf(side);
        Map<Player, Double> tiredOnsets = onsets.firstTiredOf(side);
        Map<Player, Double> exhaustedOnsets = onsets.firstExhaustedOf(side);
        Map<Integer, BandCounts> countsAtCheckpoints = countAtCheckpoints(side, replayed);
        List<PitchPlayerState> playersAtEnd = outfieldPlayersOn(side, atEnd);
        MinuteSample firstTired = sampleOf(tiredOnsets);
        List<Player> fullMatchPlayers = outfieldStartersStillOnPitch(team, endLineup);
        MinuteSample fullMatchFirstTired = sampleOfPlayers(tiredOnsets, fullMatchPlayers);
        int neverTired = fullMatchPlayers.size() - fullMatchFirstTired.size();
        MinuteSample firstExhausted = sampleOf(exhaustedOnsets);
        int substitutions = countSubstitutions(side, events);
        List<PlayerFatigueHistory> playedHistories = historiesOfOutfieldPlayersWhoPlayed(side, team, events,
                tiredOnsets, exhaustedOnsets);
        return new TeamFatigue(countsAtCheckpoints, playersAtEnd, firstTired, fullMatchFirstTired, neverTired,
                firstExhausted, substitutions, playedHistories);
    }

    private List<PlayerFatigueHistory> historiesOfOutfieldPlayersWhoPlayed(MatchSide side, Team team,
            List<MatchEvent> events, Map<Player, Double> tiredOnsets, Map<Player, Double> exhaustedOnsets) {
        List<Player> starters = team.starters();
        List<Player> substitutes = substitutesWhoCameOn(side, events);
        Stream<Player> startingPlayers = starters.stream();
        Stream<Player> enteringPlayers = substitutes.stream();
        return Stream.concat(startingPlayers, enteringPlayers)
                .filter(player -> player.role() != Role.GOALKEEPER)
                .map(player -> historyOf(player, tiredOnsets, exhaustedOnsets))
                .toList();
    }

    private List<Player> substitutesWhoCameOn(MatchSide side, List<MatchEvent> events) {
        return events.stream()
                .filter(event -> isSubstitutionBy(side, event))
                .map(this::enteringPlayerOf)
                .toList();
    }

    private Player enteringPlayerOf(MatchEvent event) {
        return event.participants().secondary()
                .orElseThrow(() -> new IllegalStateException("substitution event without an entering player"));
    }

    private PlayerFatigueHistory historyOf(Player player, Map<Player, Double> tiredOnsets,
            Map<Player, Double> exhaustedOnsets) {
        boolean wasTired = tiredOnsets.containsKey(player);
        boolean wasExhausted = exhaustedOnsets.containsKey(player);
        int stamina = player.attributes().stamina();
        return new PlayerFatigueHistory(player.role(), stamina, wasTired, wasExhausted);
    }

    private Map<Integer, BandCounts> countAtCheckpoints(MatchSide side, ReplayedMatch replayed) {
        Map<Integer, BandCounts> counts = new LinkedHashMap<>();
        for (Map.Entry<Integer, MatchReading> checkpoint : replayed.atCheckpoints().entrySet()) {
            Integer minute = checkpoint.getKey();
            MatchReading reading = checkpoint.getValue();
            List<PitchPlayerState> players = outfieldPlayersOn(side, reading);
            List<FatigueBand> bands = players.stream()
                    .map(PitchPlayerState::band)
                    .toList();
            BandCounts bandCounts = BandCounts.of(bands);
            counts.put(minute, bandCounts);
        }
        return counts;
    }

    private List<PitchPlayerState> outfieldPlayersOn(MatchSide side, MatchReading reading) {
        LineupReading lineup = reading.lineupOf(side);
        FatigueReading fatigue = reading.fatigueOf(side);
        return lineup.sectors().entrySet().stream()
                .filter(placement -> placement.getValue() != Role.GOALKEEPER)
                .map(placement -> stateOf(placement, fatigue))
                .toList();
    }

    private PitchPlayerState stateOf(Map.Entry<Player, Role> placement, FatigueReading fatigue) {
        Player player = placement.getKey();
        Role sector = placement.getValue();
        FatigueBand band = fatigue.bandOf(player);
        int stamina = player.attributes().stamina();
        return new PitchPlayerState(sector, stamina, band);
    }

    private List<Player> outfieldStartersStillOnPitch(Team team, LineupReading endLineup) {
        return team.starters().stream()
                .filter(starter -> endLineup.sectors().containsKey(starter))
                .filter(starter -> endLineup.sectorOf(starter) != Role.GOALKEEPER)
                .toList();
    }

    private MinuteSample sampleOf(Map<Player, Double> onsets) {
        Collection<Double> onsetMinutes = onsets.values();
        List<Double> minutes = List.copyOf(onsetMinutes);
        return new MinuteSample(minutes);
    }

    private MinuteSample sampleOfPlayers(Map<Player, Double> onsets, List<Player> players) {
        List<Double> minutes = players.stream()
                .filter(onsets::containsKey)
                .map(onsets::get)
                .toList();
        return new MinuteSample(minutes);
    }

    private int countSubstitutions(MatchSide side, List<MatchEvent> events) {
        return (int) events.stream()
                .filter(event -> isSubstitutionBy(side, event))
                .count();
    }

    private boolean isSubstitutionBy(MatchSide side, MatchEvent event) {
        return event.type() == EventType.SUBSTITUTION && event.side() == side;
    }

    private record ReplayedMatch(Map<Integer, MatchReading> atCheckpoints, MatchReading atEnd) {
    }
}

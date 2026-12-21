package org.tasktelemetry.matchsimulator.summary.analysis;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.tasktelemetry.matchsimulator.coach.reading.LineupReader;
import org.tasktelemetry.matchsimulator.coach.reading.LineupReading;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

final class SectorTimeline {

    static final List<Role> SECTORS = List.of(Role.DEFENDER, Role.MIDFIELDER, Role.FORWARD);

    private final LineupReading startingReading;
    private final LineupReading finalReading;
    private final List<Stretch> stretches;

    private SectorTimeline(LineupReading startingReading, LineupReading finalReading, List<Stretch> stretches) {
        this.startingReading = startingReading;
        this.finalReading = finalReading;
        this.stretches = List.copyOf(stretches);
    }

    static SectorTimeline read(LineupReader reader, MatchSide side, Team team, List<MatchEvent> playedEvents) {
        return read(reader, side, team, playedEvents, 0);
    }

    static SectorTimeline read(LineupReader reader, MatchSide side, Team team, List<MatchEvent> playedEvents,
            int firstIncludedIndex) {
        LineupReading readingAtWindowStart = advanceThrough(reader, side, team, playedEvents, firstIncludedIndex);
        List<MatchEvent> includedEvents = playedEvents.subList(firstIncludedIndex, playedEvents.size());
        LineupReading reading = readingAtWindowStart;
        List<Stretch> stretches = new ArrayList<>();
        for (MatchEvent event : includedEvents) {
            Stretch stretch = new Stretch(event.durationSeconds(), reading);
            stretches.add(stretch);
            reading = readingAfter(reader, reading, side, event);
        }
        return new SectorTimeline(readingAtWindowStart, reading, stretches);
    }

    private static LineupReading advanceThrough(LineupReader reader, MatchSide side, Team team,
            List<MatchEvent> playedEvents, int eventCount) {
        LineupReading reading = reader.start(team);
        for (MatchEvent event : playedEvents.subList(0, eventCount)) {
            reading = readingAfter(reader, reading, side, event);
        }
        return reading;
    }

    SideLineup lineup() {
        FieldSetup start = setupOf(startingReading);
        FieldSetup end = setupOf(finalReading);
        return new SideLineup(start, end);
    }

    double averageMen(Role sector) {
        double menSeconds = stretches.stream()
                .mapToDouble(stretch -> stretch.seconds() * stretch.menIn(sector))
                .sum();
        double totalSeconds = secondsOf(stretches);
        return divideOrZero(menSeconds, totalSeconds);
    }

    double averageQuality(Role sector) {
        List<Stretch> withPlayers = stretches.stream()
                .filter(stretch -> stretch.menIn(sector) > 0)
                .toList();
        double qualitySeconds = withPlayers.stream()
                .mapToDouble(stretch -> stretch.seconds() * stretch.qualityIn(sector))
                .sum();
        double secondsWithPlayers = secondsOf(withPlayers);
        return divideOrZero(qualitySeconds, secondsWithPlayers);
    }

    PlayStyle dominantStyle() {
        Map<PlayStyle, Integer> secondsByStyle = secondsByStyle();
        PlayStyle dominant = startingReading.style();
        int longest = 0;
        for (PlayStyle style : PlayStyle.values()) {
            int seconds = secondsByStyle.getOrDefault(style, 0);
            if (seconds > longest) {
                dominant = style;
                longest = seconds;
            }
        }
        return dominant;
    }

    private static FieldSetup setupOf(LineupReading reading) {
        int defenders = reading.countIn(Role.DEFENDER);
        int midfielders = reading.countIn(Role.MIDFIELDER);
        int forwards = reading.countIn(Role.FORWARD);
        Deployment deployment = new Deployment(defenders, midfielders, forwards);
        return new FieldSetup(deployment, reading.style());
    }

    private Map<PlayStyle, Integer> secondsByStyle() {
        Map<PlayStyle, Integer> secondsByStyle = new EnumMap<>(PlayStyle.class);
        for (Stretch stretch : stretches) {
            PlayStyle style = stretch.lineup().style();
            secondsByStyle.merge(style, stretch.seconds(), Integer::sum);
        }
        return secondsByStyle;
    }

    private static LineupReading readingAfter(LineupReader reader, LineupReading reading, MatchSide side,
            MatchEvent event) {
        boolean isOfThisSide = event.side() == side;
        if (isOfThisSide) {
            return reader.advance(reading, event);
        }
        return reading;
    }

    private static double secondsOf(List<Stretch> some) {
        return some.stream()
                .mapToDouble(Stretch::seconds)
                .sum();
    }

    private static double divideOrZero(double dividend, double divisor) {
        if (divisor == 0.0) {
            return 0.0;
        }
        return dividend / divisor;
    }

    private record Stretch(int seconds, LineupReading lineup) {

        int menIn(Role sector) {
            return lineup.countIn(sector);
        }

        double qualityIn(Role sector) {
            return lineup.playersIn(sector).stream()
                    .mapToDouble(player -> player.attributes().movementAverage())
                    .average()
                    .orElse(0.0);
        }
    }
}

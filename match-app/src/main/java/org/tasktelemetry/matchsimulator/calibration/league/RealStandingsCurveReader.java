package org.tasktelemetry.matchsimulator.calibration.league;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.calibration.Band;

public final class RealStandingsCurveReader {

    private static final String MATCHES_FILE = "big5-matches.csv";
    private static final String FIRST_DIVISION_LEAGUE = "it";
    private static final String SEPARATOR = ",";
    private static final int LEAGUE_COLUMN = 0;
    private static final int SEASON_COLUMN = 1;
    private static final int HOME_COLUMN = 3;
    private static final int AWAY_COLUMN = 4;
    private static final int HOME_GOALS_COLUMN = 7;
    private static final int AWAY_GOALS_COLUMN = 8;
    private static final int COLUMN_COUNT = 9;
    private static final int WIN_POINTS = 3;
    private static final int DRAW_POINTS = 1;

    public RealStandingsCurve read(Path directory) {
        Objects.requireNonNull(directory, "calibration directory must not be null");
        List<RealMatch> matches = readMatches(directory).stream()
                .filter(match -> match.league().equals(FIRST_DIVISION_LEAGUE))
                .toList();
        Map<String, List<RealMatch>> matchesBySeason = groupBySeason(matches);
        List<List<Integer>> pointsBySeason = matchesBySeason.values().stream()
                .map(this::sortedPointsOf)
                .toList();
        requireSameTeamsEverySeason(matchesBySeason, pointsBySeason);
        return buildCurve(pointsBySeason);
    }

    public List<String> readClubNames(Path directory) {
        Objects.requireNonNull(directory, "calibration directory must not be null");
        return readMatches(directory).stream()
                .flatMap(match -> match.clubs().stream())
                .distinct()
                .toList();
    }

    private List<RealMatch> readMatches(Path directory) {
        Path file = directory.resolve(MATCHES_FILE);
        if (!Files.isRegularFile(file)) {
            throw new IllegalArgumentException("calibration file not found: " + file);
        }
        try {
            List<String> lines = Files.readAllLines(file);
            return lines.stream()
                    .skip(1)
                    .filter(line -> !line.isBlank())
                    .map(line -> parse(line, file))
                    .toList();
        } catch (IOException exception) {
            throw new IllegalArgumentException("calibration file cannot be read: " + file, exception);
        }
    }

    private RealMatch parse(String line, Path file) {
        String[] columns = line.split(SEPARATOR, -1);
        if (columns.length != COLUMN_COUNT) {
            throw new IllegalArgumentException("row of " + file + " must have " + COLUMN_COUNT
                    + " columns, has " + columns.length + ": " + line);
        }
        try {
            int homeGoals = Integer.parseInt(columns[HOME_GOALS_COLUMN]);
            int awayGoals = Integer.parseInt(columns[AWAY_GOALS_COLUMN]);
            return new RealMatch(columns[LEAGUE_COLUMN], columns[SEASON_COLUMN], columns[HOME_COLUMN],
                    columns[AWAY_COLUMN], homeGoals, awayGoals);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("goals of a row of " + file + " are not numbers: " + line, exception);
        }
    }

    private Map<String, List<RealMatch>> groupBySeason(List<RealMatch> matches) {
        Map<String, List<RealMatch>> matchesBySeason = new LinkedHashMap<>();
        for (RealMatch match : matches) {
            matchesBySeason.computeIfAbsent(match.season(), season -> new ArrayList<>()).add(match);
        }
        return matchesBySeason;
    }

    private List<Integer> sortedPointsOf(List<RealMatch> matches) {
        Map<String, Integer> pointsByClub = new LinkedHashMap<>();
        for (RealMatch match : matches) {
            int homePoints = match.homePoints();
            int awayPoints = match.awayPoints();
            pointsByClub.merge(match.home(), homePoints, Integer::sum);
            pointsByClub.merge(match.away(), awayPoints, Integer::sum);
        }
        List<Integer> points = new ArrayList<>(pointsByClub.values());
        Comparator<Integer> descending = Comparator.reverseOrder();
        points.sort(descending);
        return points;
    }

    private void requireSameTeamsEverySeason(
            Map<String, List<RealMatch>> matchesBySeason, List<List<Integer>> pointsBySeason) {
        if (pointsBySeason.isEmpty()) {
            throw new IllegalArgumentException("no match of league " + FIRST_DIVISION_LEAGUE + " found");
        }
        int expected = pointsBySeason.get(0).size();
        List<String> seasons = new ArrayList<>(matchesBySeason.keySet());
        for (int index = 0; index < pointsBySeason.size(); index++) {
            int actual = pointsBySeason.get(index).size();
            if (actual != expected) {
                throw new IllegalArgumentException("season " + seasons.get(index) + " has " + actual
                        + " teams, expected " + expected);
            }
        }
    }

    private RealStandingsCurve buildCurve(List<List<Integer>> pointsBySeason) {
        int seasonCount = pointsBySeason.size();
        int positionCount = pointsBySeason.get(0).size();
        List<List<Integer>> pointsByPosition = IntStream.range(0, positionCount)
                .mapToObj(index -> pointsAtPosition(pointsBySeason, index))
                .toList();
        List<Double> averages = pointsByPosition.stream()
                .map(this::average)
                .toList();
        List<Band> ranges = pointsByPosition.stream()
                .map(this::rangeOf)
                .toList();
        return new RealStandingsCurve(seasonCount, averages, ranges);
    }

    private List<Integer> pointsAtPosition(List<List<Integer>> pointsBySeason, int index) {
        return pointsBySeason.stream()
                .map(points -> points.get(index))
                .toList();
    }

    private double average(List<Integer> points) {
        return points.stream()
                .mapToInt(Integer::intValue)
                .average()
                .orElseThrow();
    }

    private Band rangeOf(List<Integer> points) {
        int lowest = Collections.min(points);
        int highest = Collections.max(points);
        return new Band(lowest, highest);
    }

    private record RealMatch(
            String league, String season, String home, String away, int homeGoals, int awayGoals) {

        List<String> clubs() {
            return List.of(home, away);
        }

        int homePoints() {
            return pointsOf(homeGoals, awayGoals);
        }

        int awayPoints() {
            return pointsOf(awayGoals, homeGoals);
        }

        private static int pointsOf(int scored, int conceded) {
            if (scored > conceded) {
                return WIN_POINTS;
            }
            return scored == conceded ? DRAW_POINTS : 0;
        }
    }
}

package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.calibration.Band;

public record RealStandingsCurve(int seasonCount, List<Double> averagePoints, List<Band> observedRanges) {

    private static final String HEADER = "pos  reale(media)  forbice reale     simulata  scarto dalla forbice%n";
    private static final String ROW = "%3d  %12.2f  %6.1f - %5.1f  %11.2f  %+8.2f%n";

    public RealStandingsCurve {
        Objects.requireNonNull(averagePoints, "average points must not be null");
        Objects.requireNonNull(observedRanges, "observed ranges must not be null");
        averagePoints = List.copyOf(averagePoints);
        observedRanges = List.copyOf(observedRanges);
        requireAtLeastOneSeason(seasonCount);
        requireOneRangePerAverage(averagePoints, observedRanges);
    }

    public int positionCount() {
        return averagePoints.size();
    }

    public double averageOf(int position) {
        return averagePoints.get(position - 1);
    }

    public Band rangeOf(int position) {
        return observedRanges.get(position - 1);
    }

    public double deviationFromRange(int position, double value) {
        Band range = rangeOf(position);
        if (value > range.high()) {
            return value - range.high();
        }
        if (value < range.low()) {
            return value - range.low();
        }
        return 0.0;
    }

    public List<Integer> positionsBeyondTolerance(List<Double> simulatedAverages, double tolerance) {
        requireSamePositions(simulatedAverages);
        return IntStream.rangeClosed(1, positionCount())
                .filter(position -> isBeyondTolerance(position, simulatedAverages, tolerance))
                .boxed()
                .toList();
    }

    public String comparisonWith(List<Double> simulatedAverages) {
        requireSamePositions(simulatedAverages);
        String header = String.format(HEADER);
        StringBuilder table = new StringBuilder(header);
        for (int position = 1; position <= positionCount(); position++) {
            double simulated = simulatedAverages.get(position - 1);
            String row = renderRow(position, simulated);
            table.append(row);
        }
        return table.toString();
    }

    private boolean isBeyondTolerance(int position, List<Double> simulatedAverages, double tolerance) {
        double simulated = simulatedAverages.get(position - 1);
        double deviation = deviationFromRange(position, simulated);
        return Math.abs(deviation) > tolerance;
    }

    private String renderRow(int position, double simulated) {
        Band range = rangeOf(position);
        double real = averageOf(position);
        double deviation = deviationFromRange(position, simulated);
        return String.format(ROW, position, real, range.low(), range.high(), simulated, deviation);
    }

    private void requireSamePositions(List<Double> simulatedAverages) {
        Objects.requireNonNull(simulatedAverages, "simulated averages must not be null");
        if (simulatedAverages.size() != positionCount()) {
            throw new IllegalArgumentException("simulated curve has " + simulatedAverages.size()
                    + " positions, the real one has " + positionCount());
        }
    }

    private static void requireAtLeastOneSeason(int seasonCount) {
        if (seasonCount < 1) {
            throw new IllegalArgumentException("a real curve needs at least one season, was " + seasonCount);
        }
    }

    private static void requireOneRangePerAverage(List<Double> averagePoints, List<Band> observedRanges) {
        if (averagePoints.isEmpty()) {
            throw new IllegalArgumentException("a real curve needs at least one position");
        }
        if (averagePoints.size() != observedRanges.size()) {
            throw new IllegalArgumentException("a real curve needs one observed range per position: "
                    + averagePoints.size() + " averages, " + observedRanges.size() + " ranges");
        }
    }
}

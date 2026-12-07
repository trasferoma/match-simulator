package org.tasktelemetry.matchsimulator.calibration.league;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.calibration.league.StandingsCurveSimulator.SimulatedCurves;
import org.tasktelemetry.matchsimulator.calibration.league.StandingsCurveSimulator.SimulatedSeason;

@Tag("calibration")
class LeagueShapeAcceptanceTest {

    private static final int MINIMUM_SEASONS = 8;
    private static final double TOLERANCE_POINTS = 3.0;

    @Test
    void theSimulatedFirstDivisionCurveFallsInsideTheRealRangeWithinTheTolerance() {
        Path directory = calibrationDirectory();
        RealStandingsCurve real = new RealStandingsCurveReader().read(directory);
        StandingsCurveSimulator simulator = StandingsCurveSimulator.standard();

        SimulatedCurves simulated = simulator.simulate(LeagueShapeBench.DEFAULT_BASE_SEED, MINIMUM_SEASONS);

        List<Double> averages = simulated.averagePoints();
        List<Integer> beyond = real.positionsBeyondTolerance(averages, TOLERANCE_POINTS);
        String comparison = real.comparisonWith(averages);
        assertThat(real.seasonCount()).isGreaterThanOrEqualTo(MINIMUM_SEASONS);
        assertThat(beyond)
                .as("positions beyond the real range plus %.0f points, full comparison:%n%s",
                        TOLERANCE_POINTS, comparison)
                .isEmpty();
    }

    @Test
    void theSimulatedSeasonsUseDistinctLeaguesAndDifferentCurves() {
        StandingsCurveSimulator simulator = StandingsCurveSimulator.standard();

        SimulatedCurves simulated = simulator.simulate(LeagueShapeBench.DEFAULT_BASE_SEED, MINIMUM_SEASONS);

        List<Long> seeds = simulated.leagueSeeds();
        List<List<Integer>> curves = simulated.seasons().stream()
                .map(SimulatedSeason::pointsByPosition)
                .toList();
        assertThat(seeds).hasSizeGreaterThanOrEqualTo(MINIMUM_SEASONS);
        assertThat(seeds).doesNotHaveDuplicates();
        assertThat(curves.stream().distinct().count()).isGreaterThan(1L);
    }

    private static Path calibrationDirectory() {
        String value = System.getProperty("calibration.dir");
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("system property calibration.dir is not set: Surefire of match-app"
                    + " sets it");
        }
        return Path.of(value);
    }
}

package org.tasktelemetry.matchsimulator.calibration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.calibration.agents.EngineChoice;

class CalibrationReportTest {

    private final Map<BandedMetric, Double> values = new EnumMap<>(BandedMetric.class);
    private final Map<BandedMetric, Band> bands = new EnumMap<>(BandedMetric.class);
    private final Map<String, Double> orientation = new LinkedHashMap<>();

    @Test
    void everyMetricWithABandIsPrintedWithValueBandAndVerdict() {
        CalibrationReport report = reportWithGoalsAboveTheBand();

        String text = report.render();

        assertThat(report.results()).hasSize(13);
        assertThat(lineOf(text, "gol a partita")).contains("4,50").contains("2,00").contains("3,00")
                .contains("letta").endsWith("FUORI");
        assertThat(lineOf(text, "gol in casa")).contains("1,50").endsWith("DENTRO");
    }

    @Test
    void thePossessionRowsShowAComputedBand() {
        CalibrationReport report = reportWithGoalsAboveTheBand();

        String text = report.render();

        assertThat(lineOf(text, "possesso, 10 percentile")).contains("calcolata").contains("34,00")
                .contains("32,00").contains("38,00").contains("DENTRO").contains("orientamento");
        assertThat(lineOf(text, "possesso, 90 percentile")).contains("calcolata").contains("FUORI")
                .contains("orientamento");
    }

    @Test
    void theMetricsWithoutABandArePrintedAsOrientation() {
        CalibrationReport report = reportWithGoalsAboveTheBand();

        String text = report.render();

        assertThat(text).contains("Orientamento");
        assertThat(lineOf(text, "angoli a partita")).contains("9,25");
    }

    @Test
    void theCoachOrientationIsPrintedWithoutABand() {
        orientation.put("cambi volontari per squadra", 1.75);
        orientation.put("di cui cambi di stile", 0.5);
        orientation.put("gol nel finale (%)", 19.5);
        CalibrationReport report = reportWithGoalsAboveTheBand();

        String text = report.render();

        assertThat(lineOf(text, "cambi volontari per squadra")).contains("1,75");
        assertThat(lineOf(text, "di cui cambi di stile")).contains("0,50");
        assertThat(lineOf(text, "gol nel finale (%)")).contains("19,50");
        assertThat(report.results()).extracting(BandedResult::label)
                .doesNotContain("cambi volontari per squadra", "gol nel finale (%)");
    }

    @Test
    void theStatsBombAttributionIsPrinted() {
        CalibrationReport report = reportWithGoalsAboveTheBand();

        assertThat(report.render()).contains("Data: StatsBomb");
    }

    @Test
    void theCriterionResultsOutsideTheBandAreListedWithoutTheGuidanceOnes() {
        CalibrationReport report = reportWithGoalsAboveTheBand();

        assertThat(report.criterionResultsOutsideTheBand())
                .extracting(BandedResult::label)
                .containsExactly("gol a partita");
    }

    @Test
    void thePossessionOutsideItsBandDoesNotBreakTheCriterion() {
        CalibrationReport report = reportWithEveryMetricInsideAndPossessionOutside();

        assertThat(report.render()).contains("FUORI");
        assertThat(report.criterionResultsOutsideTheBand()).isEmpty();
    }

    @Test
    void thePassingBandsAreACriterionForTheAgentEngineOnly() {
        for (BandedMetric metric : BandedMetric.values()) {
            values.put(metric, 1.5);
            bands.put(metric, new Band(1.0, 2.0));
        }
        MeasuredLeague league = new MeasuredLeague(values, 34.0, 65.0, 57.0, 900.0, orientation);
        CalibrationTargets targets = targets();

        CalibrationReport agents = CalibrationReport.compare(league, targets, EngineChoice.AGENTS);
        CalibrationReport current = CalibrationReport.compare(league, targets, EngineChoice.CURRENT);

        assertThat(agents.criterionResultsOutsideTheBand())
                .extracting(BandedResult::label)
                .containsExactly("passaggi riusciti (%)", "passaggi tentati, mediana");
        assertThat(current.criterionResultsOutsideTheBand()).isEmpty();
    }

    private CalibrationTargets targets() {
        Band possessionLow = new Band(32.0, 38.0);
        Band possessionHigh = new Band(62.0, 68.0);
        Band passCompletion = new Band(70.0, 83.0);
        Band passesPerTeam = new Band(348.0, 637.0);
        return new CalibrationTargets(bands, possessionLow, possessionHigh, passCompletion, passesPerTeam);
    }

    private CalibrationReport reportWithGoalsAboveTheBand() {
        for (BandedMetric metric : BandedMetric.values()) {
            values.put(metric, 1.5);
            bands.put(metric, new Band(1.0, 2.0));
        }
        values.put(BandedMetric.GOALS_PER_GAME, 4.5);
        bands.put(BandedMetric.GOALS_PER_GAME, new Band(2.0, 3.0));
        orientation.put("angoli a partita", 9.25);
        MeasuredLeague league = new MeasuredLeague(values, 34.0, 55.0, 76.0, 480.0, orientation);
        CalibrationTargets targets = targets();
        return CalibrationReport.compare(league, targets);
    }

    private CalibrationReport reportWithEveryMetricInsideAndPossessionOutside() {
        for (BandedMetric metric : BandedMetric.values()) {
            values.put(metric, 1.5);
            bands.put(metric, new Band(1.0, 2.0));
        }
        MeasuredLeague league = new MeasuredLeague(values, 45.0, 55.0, 76.0, 480.0, orientation);
        CalibrationTargets targets = targets();
        return CalibrationReport.compare(league, targets);
    }

    private String lineOf(String text, String label) {
        return text.lines()
                .filter(line -> line.startsWith(label))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no line starting with '" + label + "' in:\n" + text));
    }
}

package org.tasktelemetry.matchsimulator.calibration.analysis;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.StringJoiner;
import java.util.function.ToDoubleBiFunction;

import org.tasktelemetry.matchsimulator.calibration.analysis.AnalysisBenchConfig.SeverityPercentiles;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.summary.analysis.CauseKind;
import org.tasktelemetry.matchsimulator.summary.analysis.IndicatorGap;

final class AnalysisReport {

    private static final String UNDEFINED = "n/d";
    private static final double MATRIX_COPY_SCALE = 1000.0;
    private static final double THRESHOLD_COPY_SCALE = 10000.0;
    private static final String MATRIX_TITLE_FORMAT = "Misura stile contro stile: %d campioni appaiati per coppia, "
            + "forza %d, seme %d";
    private static final String MATRIX_NOTE = "Squadre di pari forza, allenatori fermi, formazione scelta "
            + "dall'allenatore automatico. Per ogni coppia (A, B) si gioca A contro B e B contro A sulle stesse "
            + "squadre, con lo stesso seme e lo stesso campo, e si prende metà della differenza fra le due "
            + "differenze reti: la qualità delle squadre si elide. Le 25 celle vengono da 10 coppie misurate: la "
            + "diagonale vale 0 e la tabella è antisimmetrica per costruzione.";
    private static final String MATRIX_LABEL_FORMAT = "  %-16s";
    private static final String MATRIX_CELL_FORMAT = "%16s";
    private static final String NOISE_MARGIN_FORMAT = "Margine di rumore proposto: %.1f volte l'errore standard "
            + "massimo (%s) = %s";
    private static final String DISTRIBUTION_TITLE_FORMAT = "Misura dei divari: %d stagioni, %d partite, %d analisi "
            + "(una per lato), seme %d";
    private static final String DISTRIBUTION_NOTE = "Valori assoluti dei divari, percentili per rango più vicino. "
            + "Un campione per lato per ogni indicatore; per gli EFFECT_* un campione per evento misurato (di "
            + "entrambi i lati). STYLE_ADVANTAGE usa la tabella degli stili dei default di AnalysisConfig.";
    private static final String ROW_FORMAT = "  %-22s %9s %9s %9s %9s %9s %9s %9s";
    private static final String CAUSE_COUNT_FORMAT = "  analisi con %d cause: %s%%";
    private static final String CAUSE_KIND_FORMAT = "  %-18s %s%%";

    private final AnalysisBenchConfig config;

    AnalysisReport(AnalysisBenchConfig config) {
        this.config = Objects.requireNonNull(config, "config must not be null");
    }

    String renderStyleMatrix(StyleMatrixMeasurement measurement) {
        Objects.requireNonNull(measurement, "measurement must not be null");
        StringBuilder text = new StringBuilder();
        appendMatrixHeader(text);
        appendLine(text, "");
        appendMatrixTable(text, "Differenza reti media per partita (riga contro colonna, positivo = vince la riga)",
                measurement::advantageOf);
        appendLine(text, "");
        appendMatrixTable(text, "Errore standard della differenza reti media", measurement::standardErrorOf);
        appendLine(text, "");
        appendNoiseMargin(text, measurement);
        appendLine(text, "");
        appendCopyableTable(text, measurement);
        return text.toString();
    }

    String renderDistributions(AnalysisStatistics statistics) {
        Objects.requireNonNull(statistics, "statistics must not be null");
        Map<IndicatorGap, IndicatorDistribution> distributions = distributionsOf(statistics);
        StringBuilder text = new StringBuilder();
        appendDistributionHeader(text, statistics);
        appendLine(text, "");
        appendDistributionTable(text, distributions);
        appendLine(text, "");
        appendProposedThresholds(text, distributions);
        appendLine(text, "");
        appendCauseFrequencies(text, statistics);
        return text.toString();
    }

    private void appendMatrixHeader(StringBuilder text) {
        int samples = config.matrixSamples();
        int strength = config.matrixStrength();
        long baseSeed = config.baseSeed();
        String title = String.format(Locale.ITALY, MATRIX_TITLE_FORMAT, samples, strength, baseSeed);
        appendLine(text, title);
        appendLine(text, MATRIX_NOTE);
    }

    private void appendMatrixTable(StringBuilder text, String title,
            ToDoubleBiFunction<PlayStyle, PlayStyle> valueOf) {
        appendLine(text, title);
        String header = matrixHeader();
        appendLine(text, header);
        for (PlayStyle first : PlayStyle.values()) {
            String row = matrixRow(first, valueOf);
            appendLine(text, row);
        }
    }

    private String matrixHeader() {
        String emptyLabel = String.format(MATRIX_LABEL_FORMAT, "");
        StringBuilder header = new StringBuilder(emptyLabel);
        for (PlayStyle style : PlayStyle.values()) {
            String cell = String.format(MATRIX_CELL_FORMAT, style);
            header.append(cell);
        }
        return header.toString();
    }

    private String matrixRow(PlayStyle first, ToDoubleBiFunction<PlayStyle, PlayStyle> valueOf) {
        String label = String.format(MATRIX_LABEL_FORMAT, first);
        StringBuilder row = new StringBuilder(label);
        for (PlayStyle against : PlayStyle.values()) {
            double value = valueOf.applyAsDouble(first, against);
            double rounded = roundedForCopy(value, MATRIX_COPY_SCALE);
            String formatted = number(rounded);
            String cell = String.format(MATRIX_CELL_FORMAT, formatted);
            row.append(cell);
        }
        return row.toString();
    }

    private void appendNoiseMargin(StringBuilder text, StyleMatrixMeasurement measurement) {
        double standardErrors = StyleMatrixMeasurement.noiseMarginInStandardErrors();
        double largestStandardError = measurement.largestStandardError();
        double margin = measurement.proposedNoiseMargin();
        String largestError = number(largestStandardError);
        String marginText = number(margin);
        String line = String.format(Locale.ITALY, NOISE_MARGIN_FORMAT, standardErrors, largestError, marginText);
        appendLine(text, line);
        double roundedMargin = roundedForCopy(margin, MATRIX_COPY_SCALE);
        appendLine(text, "Valore per styleAdvantageNoiseMargin: " + roundedMargin);
    }

    private void appendCopyableTable(StringBuilder text, StyleMatrixMeasurement measurement) {
        appendLine(text, "Tabella pronta da copiare in AnalysisConfig (valori in differenza reti per partita):");
        appendLine(text, "Map.of(");
        PlayStyle[] styles = PlayStyle.values();
        for (int index = 0; index < styles.length; index++) {
            String row = copyableRow(styles[index], measurement);
            String separator = index < styles.length - 1 ? "," : "";
            appendLine(text, "    " + row + separator);
        }
        appendLine(text, ")");
    }

    private String copyableRow(PlayStyle first, StyleMatrixMeasurement measurement) {
        StringJoiner cells = new StringJoiner(", ", "Map.of(", ")");
        for (PlayStyle against : PlayStyle.values()) {
            double advantage = measurement.advantageOf(first, against);
            double rounded = roundedForCopy(advantage, MATRIX_COPY_SCALE);
            cells.add("PlayStyle." + against + ", " + rounded);
        }
        return "PlayStyle." + first + ", " + cells;
    }

    private Map<IndicatorGap, IndicatorDistribution> distributionsOf(AnalysisStatistics statistics) {
        Map<IndicatorGap, IndicatorDistribution> distributions = new LinkedHashMap<>();
        for (IndicatorGap indicator : IndicatorGap.values()) {
            IndicatorDistribution distribution = statistics.distributionOf(indicator);
            distributions.put(indicator, distribution);
        }
        return distributions;
    }

    private void appendDistributionHeader(StringBuilder text, AnalysisStatistics statistics) {
        int seasons = config.seasons();
        int matches = statistics.matchCount();
        int analyses = statistics.analysisCount();
        long baseSeed = config.baseSeed();
        String title = String.format(Locale.ITALY, DISTRIBUTION_TITLE_FORMAT, seasons, matches, analyses, baseSeed);
        appendLine(text, title);
        appendLine(text, DISTRIBUTION_NOTE);
    }

    private void appendDistributionTable(StringBuilder text,
            Map<IndicatorGap, IndicatorDistribution> distributions) {
        SeverityPercentiles percentiles = config.percentiles();
        String moderateLabel = percentileLabel(percentiles.moderate());
        String strongLabel = percentileLabel(percentiles.strong());
        String extremeLabel = percentileLabel(percentiles.extreme());
        String header = String.format(ROW_FORMAT, "indicatore", "campioni", "zeri %", "media", moderateLabel,
                strongLabel, extremeLabel, "massimo");
        appendLine(text, header);
        for (Map.Entry<IndicatorGap, IndicatorDistribution> entry : distributions.entrySet()) {
            String row = distributionRow(entry.getKey(), entry.getValue());
            appendLine(text, row);
        }
    }

    private String distributionRow(IndicatorGap indicator, IndicatorDistribution distribution) {
        SeverityPercentiles percentiles = config.percentiles();
        int sampleCount = distribution.size();
        double zeroShare = distribution.shareOfZeros();
        double meanValue = distribution.mean();
        double moderateValue = distribution.percentile(percentiles.moderate());
        double strongValue = distribution.percentile(percentiles.strong());
        double extremeValue = distribution.percentile(percentiles.extreme());
        double maximumValue = distribution.maximum();
        String zeros = number(zeroShare * 100);
        String mean = number(meanValue);
        String moderate = number(moderateValue);
        String strong = number(strongValue);
        String extreme = number(extremeValue);
        String maximum = number(maximumValue);
        return String.format(ROW_FORMAT, indicator, sampleCount, zeros, mean, moderate, strong, extreme, maximum);
    }

    private void appendProposedThresholds(StringBuilder text,
            Map<IndicatorGap, IndicatorDistribution> distributions) {
        appendLine(text, "Soglie proposte (ai percentili chiesti, arrotondate a 4 decimali); \"a gradino\" quando "
                + "non sono positive e strettamente crescenti: la soglia si decide allora sul valore reale");
        for (Map.Entry<IndicatorGap, IndicatorDistribution> entry : distributions.entrySet()) {
            String line = proposedThresholdLine(entry.getKey(), entry.getValue());
            appendLine(text, line);
        }
    }

    private String proposedThresholdLine(IndicatorGap indicator, IndicatorDistribution distribution) {
        if (distribution.size() == 0) {
            return "  " + indicator + ": nessun campione";
        }
        SeverityPercentiles percentiles = config.percentiles();
        double moderateValue = distribution.percentile(percentiles.moderate());
        double strongValue = distribution.percentile(percentiles.strong());
        double extremeValue = distribution.percentile(percentiles.extreme());
        double moderate = roundedForCopy(moderateValue, THRESHOLD_COPY_SCALE);
        double strong = roundedForCopy(strongValue, THRESHOLD_COPY_SCALE);
        double extreme = roundedForCopy(extremeValue, THRESHOLD_COPY_SCALE);
        if (isPositiveAndIncreasing(moderate, strong, extreme)) {
            return "  " + indicator + ": new SeverityThresholds(" + moderate + ", " + strong + ", " + extreme + ")";
        }
        return "  " + indicator + ": a gradino, valori " + moderate + ", " + strong + ", " + extreme;
    }

    private boolean isPositiveAndIncreasing(double moderate, double strong, double extreme) {
        return moderate > 0.0 && moderate < strong && strong < extreme;
    }

    private void appendCauseFrequencies(StringBuilder text, AnalysisStatistics statistics) {
        appendLine(text, "Cause scelte dal selezionatore reale (una analisi per lato)");
        int maximumCauseCount = statistics.maximumCauseCount();
        for (int causeCount = 0; causeCount <= maximumCauseCount; causeCount++) {
            double share = statistics.shareOfAnalysesWithCauseCount(causeCount);
            String percent = number(share * 100);
            String line = String.format(Locale.ITALY, CAUSE_COUNT_FORMAT, causeCount, percent);
            appendLine(text, line);
        }
        appendLine(text, "");
        appendLine(text, "Quota di analisi in cui compare ogni tipo di causa");
        for (CauseKind kind : CauseKind.values()) {
            double share = statistics.shareOfAnalysesWithCauseKind(kind);
            String percent = number(share * 100);
            String line = String.format(Locale.ITALY, CAUSE_KIND_FORMAT, kind, percent);
            appendLine(text, line);
        }
    }

    private String percentileLabel(double percent) {
        if (percent == Math.rint(percent)) {
            return "p" + (long) percent;
        }
        return "p" + percent;
    }

    private double roundedForCopy(double value, double scale) {
        double scaledMagnitude = Math.abs(value) * scale;
        long roundedScaled = Math.round(scaledMagnitude);
        double magnitude = roundedScaled / scale;
        boolean isNegative = value < 0.0 && magnitude > 0.0;
        if (isNegative) {
            return -magnitude;
        }
        return magnitude;
    }

    private String number(double value) {
        if (Double.isNaN(value)) {
            return UNDEFINED;
        }
        return String.format(Locale.ITALY, "%.3f", value);
    }

    private void appendLine(StringBuilder text, String line) {
        String separator = System.lineSeparator();
        text.append(line).append(separator);
    }
}

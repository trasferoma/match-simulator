package org.tasktelemetry.matchsimulator.calibration.moment;

import java.util.Locale;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.calibration.analysis.IndicatorDistribution;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentKind;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.ReadingScope;

final class MomentReport {

    private static final String UNDEFINED = "n/d";
    private static final double THRESHOLD_COPY_SCALE = 10000.0;
    private static final double PERCENT = 100.0;
    private static final String DISTRIBUTION_TITLE_FORMAT = "Misura del momento: %d stagioni, seme %d, finestra "
            + "di %d minuti, percentili %s e %s";
    private static final String DISTRIBUTION_NOTE = "Valore assoluto del tipo di rilievo (0 quando i due "
            + "indicatori sono discordi o la zona non ha eventi), un campione per lato. FIRST_HALF: una lettura "
            + "per lato e partita al termine del primo tempo; RECENT: una lettura per lato a ogni controllo "
            + "dell'osservatore. Percentili per rango più vicino, con le letture a zero comprese.";
    private static final String ROW_FORMAT = "  %-10s %9s %9s %9s %9s %9s %9s";
    private static final String SIGNAL_TITLE_FORMAT = "Frequenza dei segnali: %d stagioni, %d partite, %d "
            + "partite-squadra, seme %d, finestra di %d minuti";
    private static final String SIGNAL_NOTE = "L'osservatore vero (MomentWatcher) con soglie, attese e leve dei "
            + "default di MomentReadingConfig, alimentato con gli stessi lotti di eventi della partita. La "
            + "panchina non si apre mai: conta ogni segnale che il cancello accende. Un lato è una "
            + "partita-squadra.";
    private static final String SIGNAL_COUNT_FORMAT = "  partite-squadra con %d segnali: %s%%";
    private static final String SIGNAL_KIND_FORMAT = "  %-10s %9s %9s %9s";

    private final MomentBenchConfig config;

    MomentReport(MomentBenchConfig config) {
        this.config = Objects.requireNonNull(config, "config must not be null");
    }

    String renderDistributions(MomentDistributionMeasurer measurer) {
        Objects.requireNonNull(measurer, "measurer must not be null");
        StringBuilder text = new StringBuilder();
        appendDistributionHeader(text);
        for (ReadingScope scope : ReadingScope.values()) {
            appendLine(text, "");
            appendScopeTable(text, measurer, scope);
        }
        appendLine(text, "");
        appendProposedThresholds(text, measurer);
        return text.toString();
    }

    String renderSignals(SignalFrequencyMeasurer measurer) {
        Objects.requireNonNull(measurer, "measurer must not be null");
        StringBuilder text = new StringBuilder();
        appendSignalHeader(text, measurer);
        appendLine(text, "");
        appendSignalCounts(text, measurer);
        appendLine(text, "");
        appendSignalKinds(text, measurer);
        return text.toString();
    }

    private void appendDistributionHeader(StringBuilder text) {
        int seasons = config.seasons();
        long baseSeed = config.baseSeed();
        int window = config.recentWindowMinutes();
        String notice = percentileLabel(config.noticePercentile());
        String critical = percentileLabel(config.criticalPercentile());
        String title = String.format(Locale.ITALY, DISTRIBUTION_TITLE_FORMAT, seasons, baseSeed, window, notice,
                critical);
        appendLine(text, title);
        appendLine(text, DISTRIBUTION_NOTE);
    }

    private void appendScopeTable(StringBuilder text, MomentDistributionMeasurer measurer, ReadingScope scope) {
        appendLine(text, "Ambito " + scope);
        String notice = percentileLabel(config.noticePercentile());
        String critical = percentileLabel(config.criticalPercentile());
        String header = String.format(ROW_FORMAT, "tipo", "campioni", "zeri %", "media", notice, critical,
                "massimo");
        appendLine(text, header);
        for (MomentKind kind : MomentKind.values()) {
            IndicatorDistribution distribution = measurer.distributionOf(scope, kind);
            String row = distributionRow(kind, distribution);
            appendLine(text, row);
        }
    }

    private String distributionRow(MomentKind kind, IndicatorDistribution distribution) {
        int sampleCount = distribution.size();
        double zeroShare = distribution.shareOfZeros();
        double meanValue = distribution.mean();
        double noticeValue = distribution.percentile(config.noticePercentile());
        double criticalValue = distribution.percentile(config.criticalPercentile());
        double maximumValue = distribution.maximum();
        String zeros = number(zeroShare * PERCENT);
        String mean = number(meanValue);
        String notice = number(noticeValue);
        String critical = number(criticalValue);
        String maximum = number(maximumValue);
        return String.format(ROW_FORMAT, kind, sampleCount, zeros, mean, notice, critical, maximum);
    }

    private void appendProposedThresholds(StringBuilder text, MomentDistributionMeasurer measurer) {
        appendLine(text, "Soglie proposte (ai percentili chiesti, arrotondate a 4 decimali); \"a gradino\" "
                + "quando non sono positive e strettamente crescenti: la soglia si decide allora sul valore reale");
        for (ReadingScope scope : ReadingScope.values()) {
            for (MomentKind kind : MomentKind.values()) {
                IndicatorDistribution distribution = measurer.distributionOf(scope, kind);
                String line = proposedThresholdLine(scope, kind, distribution);
                appendLine(text, line);
            }
        }
    }

    private String proposedThresholdLine(ReadingScope scope, MomentKind kind, IndicatorDistribution distribution) {
        String label = "  " + scope + " " + kind + ": ";
        if (distribution.size() == 0) {
            return label + "nessun campione";
        }
        double noticeValue = distribution.percentile(config.noticePercentile());
        double criticalValue = distribution.percentile(config.criticalPercentile());
        double notice = roundedForCopy(noticeValue);
        double critical = roundedForCopy(criticalValue);
        if (isPositiveAndIncreasing(notice, critical)) {
            return label + "new MomentThresholds(" + notice + ", " + critical + ")";
        }
        return label + "a gradino, valori " + notice + ", " + critical;
    }

    private boolean isPositiveAndIncreasing(double notice, double critical) {
        return notice > 0.0 && notice < critical;
    }

    private void appendSignalHeader(StringBuilder text, SignalFrequencyMeasurer measurer) {
        int seasons = config.seasons();
        int teamMatches = measurer.teamMatchCount();
        int matches = teamMatches / 2;
        long baseSeed = config.baseSeed();
        int window = config.recentWindowMinutes();
        String title = String.format(Locale.ITALY, SIGNAL_TITLE_FORMAT, seasons, matches, teamMatches, baseSeed,
                window);
        appendLine(text, title);
        appendLine(text, SIGNAL_NOTE);
    }

    private void appendSignalCounts(StringBuilder text, SignalFrequencyMeasurer measurer) {
        double perTeamMatch = measurer.signalsPerTeamMatch();
        String perTeamMatchText = number(perTeamMatch);
        appendLine(text, "Segnali per partita-squadra: " + perTeamMatchText);
        int maximumCount = measurer.maximumSignalCount();
        for (int signalCount = 0; signalCount <= maximumCount; signalCount++) {
            double share = measurer.shareOfTeamMatchesWithSignalCount(signalCount);
            String percent = number(share * PERCENT);
            String line = String.format(Locale.ITALY, SIGNAL_COUNT_FORMAT, signalCount, percent);
            appendLine(text, line);
        }
    }

    private void appendSignalKinds(StringBuilder text, SignalFrequencyMeasurer measurer) {
        String header = String.format(SIGNAL_KIND_FORMAT, "tipo", "segnali", "per p-s", "minuto medio");
        appendLine(text, header);
        for (MomentKind kind : MomentKind.values()) {
            int count = measurer.signalCountOfKind(kind);
            double perTeamMatchValue = measurer.signalsPerTeamMatchOfKind(kind);
            double averageMinuteValue = measurer.averageRaisedMinuteOfKind(kind);
            String perTeamMatch = number(perTeamMatchValue);
            String averageMinute = number(averageMinuteValue);
            String row = String.format(SIGNAL_KIND_FORMAT, kind, count, perTeamMatch, averageMinute);
            appendLine(text, row);
        }
    }

    private String percentileLabel(double percent) {
        if (percent == Math.rint(percent)) {
            return "p" + (long) percent;
        }
        return "p" + percent;
    }

    private double roundedForCopy(double value) {
        double scaled = value * THRESHOLD_COPY_SCALE;
        long rounded = Math.round(scaled);
        return rounded / THRESHOLD_COPY_SCALE;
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

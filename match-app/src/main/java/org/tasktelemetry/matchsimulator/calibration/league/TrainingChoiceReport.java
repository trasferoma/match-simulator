package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.calibration.league.MoraleReport.StrengthThird;
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingChoice;

public record TrainingChoiceReport(ManagementBenchConfig config, double threshold, List<PolicyOutcome> outcomes) {

    public static final double DEFAULT_THRESHOLD = 0.03;

    private static final String SETUP = "stagioni per catena: %d; semi: %s; soglia %.3f punti a partita%n";
    private static final String LIMIT = "limite: il banco misura solo le giornate di campionato senza un turno di"
            + " coppa dell'utente in attesa; la scelta è sempre consumata dalla partita di campionato e i turni di coppa"
            + " dell'utente contano solo per la pausa; nel gioco reale la coppa può invece consumare la scelta%n";
    private static final String HEAD = "%n== punti a partita dell'utente per politica e fascia di forza (stessi semi,"
            + " stesse squadre) ==%n";
    private static final String LINE = "%-14s %-12s partite %5d; punti a partita %.3f; differenza contro mai %+.3f%n";
    private static final String VERDICT = "%-14s sempre conveniente (differenza oltre %.3f in tutte le fasce): %s%n";
    private static final String YES = "sì";
    private static final String NO = "no";

    public TrainingChoiceReport {
        Objects.requireNonNull(config, "config must not be null");
        Objects.requireNonNull(outcomes, "outcomes must not be null");
        requireUsableThreshold(threshold);
        outcomes = List.copyOf(outcomes);
        requireBaselineAmong(outcomes);
    }

    public String render() {
        StringBuilder text = new StringBuilder();
        String setupText = renderSetup();
        text.append(setupText);
        String limitText = String.format(Locale.ROOT, LIMIT);
        text.append(limitText);
        String headText = String.format(Locale.ROOT, HEAD);
        text.append(headText);
        for (PolicyOutcome outcome : outcomes) {
            String outcomeText = renderOutcome(outcome);
            text.append(outcomeText);
        }
        return text.toString();
    }

    private String renderSetup() {
        int seasonsPerChain = config.seasonsPerChain();
        List<Long> seeds = config.seeds();
        return String.format(Locale.ROOT, SETUP, seasonsPerChain, seeds, threshold);
    }

    private String renderOutcome(PolicyOutcome outcome) {
        StringBuilder text = new StringBuilder();
        for (StrengthThird third : StrengthThird.values()) {
            String line = renderThird(outcome, third);
            text.append(line);
        }
        if (outcome.policy() != TrainingPolicy.NEVER) {
            String verdictLine = renderVerdict(outcome);
            text.append(verdictLine);
        }
        return text.toString();
    }

    private String renderThird(PolicyOutcome outcome, StrengthThird third) {
        String policyLabel = outcome.policy().label();
        String thirdLabel = third.label();
        ThirdPoints points = outcome.of(third);
        double difference = differenceIn(outcome, third);
        return String.format(Locale.ROOT, LINE, policyLabel, thirdLabel, points.matches(), points.pointsPerMatch(),
                difference);
    }

    private String renderVerdict(PolicyOutcome outcome) {
        String policyLabel = outcome.policy().label();
        boolean convenient = isAlwaysConvenient(outcome);
        String verdict = convenient ? YES : NO;
        return String.format(Locale.ROOT, VERDICT, policyLabel, threshold, verdict);
    }

    private boolean isAlwaysConvenient(PolicyOutcome outcome) {
        StrengthThird[] thirds = StrengthThird.values();
        return Arrays.stream(thirds)
                .allMatch(third -> differenceIn(outcome, third) > threshold);
    }

    private double differenceIn(PolicyOutcome outcome, StrengthThird third) {
        PolicyOutcome baseline = baseline();
        ThirdPoints baselinePoints = baseline.of(third);
        ThirdPoints points = outcome.of(third);
        return points.pointsPerMatch() - baselinePoints.pointsPerMatch();
    }

    private PolicyOutcome baseline() {
        return outcomes.stream()
                .filter(outcome -> outcome.policy() == TrainingPolicy.NEVER)
                .findFirst()
                .orElseThrow();
    }

    private static void requireUsableThreshold(double threshold) {
        if (Double.isNaN(threshold) || threshold < 0) {
            throw new IllegalArgumentException("threshold must be a number of at least 0, was " + threshold);
        }
    }

    private static void requireBaselineAmong(List<PolicyOutcome> outcomes) {
        boolean hasBaseline = outcomes.stream()
                .anyMatch(outcome -> outcome.policy() == TrainingPolicy.NEVER);
        if (!hasBaseline) {
            throw new IllegalArgumentException("the outcomes must include the policy " + TrainingPolicy.NEVER);
        }
    }

    public enum TrainingPolicy {
        NEVER("mai"),
        ALWAYS_REST("sempre Riposo"),
        ALWAYS_EXTRA("sempre Extra");

        private final String label;

        TrainingPolicy(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        public Optional<TrainingChoice> choice() {
            return switch (this) {
                case NEVER -> Optional.empty();
                case ALWAYS_REST -> Optional.of(TrainingChoice.REST);
                case ALWAYS_EXTRA -> Optional.of(TrainingChoice.EXTRA_TRAINING);
            };
        }
    }

    public record ThirdPoints(StrengthThird third, int matches, int points) {

        public ThirdPoints {
            Objects.requireNonNull(third, "third must not be null");
        }

        public double pointsPerMatch() {
            if (matches == 0) {
                return 0.0;
            }
            return (double) points / matches;
        }
    }

    public record PolicyOutcome(TrainingPolicy policy, List<ThirdPoints> thirds) {

        public PolicyOutcome {
            Objects.requireNonNull(policy, "policy must not be null");
            Objects.requireNonNull(thirds, "thirds must not be null");
            thirds = List.copyOf(thirds);
        }

        public ThirdPoints of(StrengthThird third) {
            return thirds.stream()
                    .filter(points -> points.third() == third)
                    .findFirst()
                    .orElseThrow();
        }
    }
}

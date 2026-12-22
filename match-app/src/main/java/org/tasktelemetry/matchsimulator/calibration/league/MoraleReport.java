package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

import org.tasktelemetry.matchsimulator.league.management.morale.MoraleBand;
import org.tasktelemetry.matchsimulator.league.management.morale.MoraleProfile;

public record MoraleReport(MoraleProfile profile, ManagementBenchConfig config, List<BandEffect> bandEffects,
        List<VariantOutcome> outcomes) {

    public static final int SATURATION_ROUNDS_PERCENT = 30;

    private static final String TABLE = "tabella dei fattori (fasce da 1 a 15): %s%n";
    private static final String SETUP = "stagioni per catena: %d; semi: %s%n";
    private static final String EFFECT_HEAD = "%n== effetto di una fascia contro il neutro (stessa partita, stesso"
            + " seme; primo girone di ogni lega) ==%n";
    private static final String BAND_LINE = "fascia %2d %-24s fattore %.3f; osservazioni %5d; punti a partita %+.3f;"
            + " differenza reti a partita %+.3f%n";
    private static final String MAXIMUM_EFFECT = "effetto massimo della tabella: %.1f%% (soglia %.1f%%): %s%n";
    private static final String LEAGUE_HEAD = "%n== campionato con il morale e senza (tutti i gironi della lega) ==%n";
    private static final String VARIANT_LINE = "%-13s gironi-stagione %d; la squadra più forte vince %.0f%%; punti a"
            + " partita: terzo forte %.3f, terzo debole %.3f, divario %.3f%n";
    private static final String GAP_LINE = "divario aggiunto dal morale: %+.3f punti a partita (con il morale meno"
            + " senza)%n";
    private static final String OCCUPANCY_HEAD = "%n== occupazione delle fasce a fine di ogni giornata ==%n";
    private static final String THIRD_LINE = "%-13s %-12s squadre-stagione %4d; giornate nelle fasce estreme (1-2,"
            + " 14-15) %.1f%%; morale medio %.0f decimi; squadre oltre il %d%% delle giornate nelle estreme %.1f%%%n";
    private static final String SATURATION = "%-13s totale: squadre oltre il %d%% delle giornate nelle fasce estreme"
            + " %.1f%% (soglia %.0f%%): %s%n";
    private static final String WITHIN = "ok";
    private static final String OUTSIDE = "fuori";
    private static final double MAXIMUM_EFFECT_THRESHOLD = 0.03;
    private static final double MAXIMUM_SATURATED_QUOTA = 0.10;
    private static final double TOLERANCE = 1e-9;
    private static final double NEUTRAL_FACTOR = 1.0;
    private static final double PERCENT = 100.0;

    public MoraleReport {
        Objects.requireNonNull(profile, "profile must not be null");
        Objects.requireNonNull(config, "config must not be null");
        Objects.requireNonNull(bandEffects, "band effects must not be null");
        Objects.requireNonNull(outcomes, "outcomes must not be null");
        bandEffects = List.copyOf(bandEffects);
        outcomes = List.copyOf(outcomes);
    }

    public String render() {
        StringBuilder text = new StringBuilder();
        String setupText = renderSetup();
        text.append(setupText);
        String effectsText = renderBandEffects();
        text.append(effectsText);
        String leagueText = renderLeagueComparison();
        text.append(leagueText);
        String occupancyText = renderOccupancy();
        text.append(occupancyText);
        return text.toString();
    }

    private String renderSetup() {
        String factorsText = factorsText();
        String tableLine = String.format(Locale.ROOT, TABLE, factorsText);
        int seasonsPerChain = config.seasonsPerChain();
        List<Long> seeds = config.seeds();
        String setupLine = String.format(Locale.ROOT, SETUP, seasonsPerChain, seeds);
        return tableLine + setupLine;
    }

    private String factorsText() {
        return profile.bandFactors().stream()
                .map(this::factorText)
                .collect(Collectors.joining(" "));
    }

    private String factorText(double factor) {
        return String.format(Locale.ROOT, "%.3f", factor);
    }

    private String renderBandEffects() {
        StringBuilder text = new StringBuilder();
        String head = String.format(Locale.ROOT, EFFECT_HEAD);
        text.append(head);
        for (BandEffect effect : bandEffects) {
            String line = renderBandEffect(effect);
            text.append(line);
        }
        String maximumLine = renderMaximumEffect();
        text.append(maximumLine);
        return text.toString();
    }

    private String renderBandEffect(BandEffect effect) {
        MoraleBand band = effect.band();
        int bandNumber = band.ordinal() + 1;
        double pointsPerMatch = effect.pointsGainPerMatch();
        double goalDifferencePerMatch = effect.goalDifferenceGainPerMatch();
        return String.format(Locale.ROOT, BAND_LINE, bandNumber, band, effect.factor(), effect.observations(),
                pointsPerMatch, goalDifferencePerMatch);
    }

    private String renderMaximumEffect() {
        double maximum = maximumEffect();
        double maximumPercent = maximum * PERCENT;
        double thresholdPercent = MAXIMUM_EFFECT_THRESHOLD * PERCENT;
        String verdict = verdictOf(maximum <= MAXIMUM_EFFECT_THRESHOLD + TOLERANCE);
        return String.format(Locale.ROOT, MAXIMUM_EFFECT, maximumPercent, thresholdPercent, verdict);
    }

    private double maximumEffect() {
        return profile.bandFactors().stream()
                .mapToDouble(factor -> Math.abs(factor - NEUTRAL_FACTOR))
                .max()
                .orElse(0.0);
    }

    private String renderLeagueComparison() {
        StringBuilder text = new StringBuilder();
        String head = String.format(Locale.ROOT, LEAGUE_HEAD);
        text.append(head);
        for (VariantOutcome outcome : outcomes) {
            String line = renderVariant(outcome);
            text.append(line);
        }
        String gapLine = renderGapAddedByMorale();
        text.append(gapLine);
        return text.toString();
    }

    private String renderVariant(VariantOutcome outcome) {
        ThirdOutcome strongest = outcome.of(StrengthThird.STRONGEST);
        ThirdOutcome weakest = outcome.of(StrengthThird.WEAKEST);
        String variantLabel = outcome.variant().label();
        double winPercent = outcome.strongestWinQuota() * PERCENT;
        double strongestPoints = strongest.pointsPerMatch();
        double weakestPoints = weakest.pointsPerMatch();
        double gap = outcome.pointsGapPerMatch();
        return String.format(Locale.ROOT, VARIANT_LINE, variantLabel, outcome.groupSeasons(), winPercent,
                strongestPoints, weakestPoints, gap);
    }

    private String renderGapAddedByMorale() {
        Optional<VariantOutcome> withMorale = outcomeOf(MoraleVariant.WITH_MORALE);
        Optional<VariantOutcome> withoutMorale = outcomeOf(MoraleVariant.WITHOUT_MORALE);
        if (withMorale.isEmpty() || withoutMorale.isEmpty()) {
            return "";
        }
        double gapWithMorale = withMorale.get().pointsGapPerMatch();
        double gapWithoutMorale = withoutMorale.get().pointsGapPerMatch();
        double addedGap = gapWithMorale - gapWithoutMorale;
        return String.format(Locale.ROOT, GAP_LINE, addedGap);
    }

    private Optional<VariantOutcome> outcomeOf(MoraleVariant variant) {
        return outcomes.stream()
                .filter(outcome -> outcome.variant() == variant)
                .findFirst();
    }

    private String renderOccupancy() {
        StringBuilder text = new StringBuilder();
        String head = String.format(Locale.ROOT, OCCUPANCY_HEAD);
        text.append(head);
        for (VariantOutcome outcome : outcomes) {
            String variantText = renderVariantOccupancy(outcome);
            text.append(variantText);
        }
        return text.toString();
    }

    private String renderVariantOccupancy(VariantOutcome outcome) {
        StringBuilder text = new StringBuilder();
        String variantLabel = outcome.variant().label();
        for (ThirdOutcome third : outcome.thirds()) {
            String line = renderThirdOccupancy(variantLabel, third);
            text.append(line);
        }
        String totalLine = renderSaturationTotal(variantLabel, outcome);
        text.append(totalLine);
        return text.toString();
    }

    private String renderThirdOccupancy(String variantLabel, ThirdOutcome third) {
        String thirdLabel = third.third().label();
        double extremePercent = third.extremeShare() * PERCENT;
        double saturatedPercent = third.saturatedQuota() * PERCENT;
        double meanTenths = third.meanTenths();
        return String.format(Locale.ROOT, THIRD_LINE, variantLabel, thirdLabel, third.teamSeasons(), extremePercent,
                meanTenths, SATURATION_ROUNDS_PERCENT, saturatedPercent);
    }

    private String renderSaturationTotal(String variantLabel, VariantOutcome outcome) {
        double quota = outcome.saturatedQuota();
        double quotaPercent = quota * PERCENT;
        double thresholdPercent = MAXIMUM_SATURATED_QUOTA * PERCENT;
        String verdict = verdictOf(quota <= MAXIMUM_SATURATED_QUOTA);
        return String.format(Locale.ROOT, SATURATION, variantLabel, SATURATION_ROUNDS_PERCENT, quotaPercent,
                thresholdPercent, verdict);
    }

    private String verdictOf(boolean withinThreshold) {
        return withinThreshold ? WITHIN : OUTSIDE;
    }

    private static double share(long part, long whole) {
        if (whole == 0) {
            return 0.0;
        }
        return (double) part / whole;
    }

    public enum MoraleVariant {
        WITH_MORALE("con morale"),
        WITHOUT_MORALE("senza morale");

        private final String label;

        MoraleVariant(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public enum StrengthThird {
        STRONGEST("terzo forte"),
        MIDDLE("terzo medio"),
        WEAKEST("terzo debole");

        private final String label;

        StrengthThird(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public record BandEffect(MoraleBand band, double factor, int observations, int pointsGain,
            int goalDifferenceGain) {

        public BandEffect {
            Objects.requireNonNull(band, "band must not be null");
        }

        public BandEffect plus(BandEffect other) {
            if (other.band != band) {
                throw new IllegalArgumentException("effects of different bands cannot be added: " + band + " and "
                        + other.band);
            }
            int totalObservations = observations + other.observations;
            int totalPointsGain = pointsGain + other.pointsGain;
            int totalGoalDifferenceGain = goalDifferenceGain + other.goalDifferenceGain;
            return new BandEffect(band, factor, totalObservations, totalPointsGain, totalGoalDifferenceGain);
        }

        public double pointsGainPerMatch() {
            return share(pointsGain, observations);
        }

        public double goalDifferenceGainPerMatch() {
            return share(goalDifferenceGain, observations);
        }
    }

    public record ThirdOutcome(StrengthThird third, int teamSeasons, int matches, int points,
            int saturatedTeamSeasons, int observations, int extremeObservations, long tenthsSum) {

        public ThirdOutcome {
            Objects.requireNonNull(third, "third must not be null");
        }

        public double pointsPerMatch() {
            return share(points, matches);
        }

        public double extremeShare() {
            return share(extremeObservations, observations);
        }

        public double meanTenths() {
            return share(tenthsSum, observations);
        }

        public double saturatedQuota() {
            return share(saturatedTeamSeasons, teamSeasons);
        }
    }

    public record VariantOutcome(MoraleVariant variant, int groupSeasons, int strongestWins,
            List<ThirdOutcome> thirds) {

        public VariantOutcome {
            Objects.requireNonNull(variant, "variant must not be null");
            Objects.requireNonNull(thirds, "thirds must not be null");
            thirds = List.copyOf(thirds);
        }

        public ThirdOutcome of(StrengthThird third) {
            return thirds.stream()
                    .filter(outcome -> outcome.third() == third)
                    .findFirst()
                    .orElseThrow();
        }

        public double strongestWinQuota() {
            return share(strongestWins, groupSeasons);
        }

        public double pointsGapPerMatch() {
            ThirdOutcome strongest = of(StrengthThird.STRONGEST);
            ThirdOutcome weakest = of(StrengthThird.WEAKEST);
            return strongest.pointsPerMatch() - weakest.pointsPerMatch();
        }

        public double saturatedQuota() {
            long saturated = thirds.stream()
                    .mapToLong(ThirdOutcome::saturatedTeamSeasons)
                    .sum();
            long teamSeasons = thirds.stream()
                    .mapToLong(ThirdOutcome::teamSeasons)
                    .sum();
            return share(saturated, teamSeasons);
        }
    }
}

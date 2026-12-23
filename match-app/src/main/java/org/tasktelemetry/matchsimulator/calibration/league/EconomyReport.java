package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public record EconomyReport(List<ClubSeasonFigures> figures, EconomyThresholds thresholds, int measuredSeason,
        int driftSeasons) {

    private static final int FIRST_SEASON = 1;
    private static final String STEADY_TITLE = "== Conti dei club, dalla stagione 2 (con la quota della serie) ==%n";
    private static final String THRESHOLD_TITLE = "== Soglia: ultima stagione (la %d) di ogni seme, per serie e dimensione"
            + " (senza incassi di coppa, vendite e acquisti) ==%n";
    private static final String REPLACEMENT_TITLE = "== Sostituti di chi esce (tutte le stagioni) ==%n";
    private static final String OPENING_TITLE = "== Avvio (stagione 1) ==%n";
    private static final String OVERALL = "tutti i club";
    private static final String ALL_WITHIN = "Esito: tutti i gruppi entro la soglia%n";
    private static final String SOME_OUTSIDE = "Esito: ci sono gruppi fuori soglia (righe AVVISO)%n";
    private static final String NO_REPLACEMENTS = "nessuna sostituzione%n";

    public EconomyReport {
        Objects.requireNonNull(figures, "figures must not be null");
        Objects.requireNonNull(thresholds, "thresholds must not be null");
        figures = List.copyOf(figures);
    }

    public List<GroupFigures> steadyGroups() {
        return groupsOf(this::isSteadySeason);
    }

    public List<GroupFigures> openingGroups() {
        return groupsOf(this::isOpeningSeason);
    }

    public List<ThresholdOutcome> thresholdOutcomes() {
        return groupsOf(this::isMeasuredSeason).stream()
                .map(measured -> new ThresholdOutcome(measured, thresholds))
                .toList();
    }

    public ReplacementFigures overallReplacements() {
        List<Replacement> samples = figures.stream()
                .flatMap(row -> row.turnover().replacements().stream())
                .toList();
        return new ReplacementFigures(OVERALL, samples);
    }

    public boolean isWithinThresholds() {
        boolean everyGroupWithin = thresholdOutcomes().stream()
                .allMatch(ThresholdOutcome::isWithin);
        ReplacementFigures replacements = overallReplacements();
        boolean replacementsWithin = replacements.isEmpty() || replacements.isWithin(thresholds);
        return everyGroupWithin && replacementsWithin;
    }

    public String render() {
        String steady = renderSteady();
        String thresholdSection = renderThresholds();
        String replacements = renderReplacements();
        String opening = renderOpening();
        return steady + thresholdSection + replacements + opening;
    }

    private String renderSteady() {
        BalanceDriftMeter meter = new BalanceDriftMeter(driftSeasons);
        Map<ClubGroup, DriftCount> drifts = meter.measure(figures);
        StringBuilder text = titled(STEADY_TITLE);
        DriftCount noDrift = DriftCount.none();
        int highPayrollPercent = thresholds.maxPayrollPercent();
        for (GroupFigures group : steadyGroups()) {
            DriftCount drift = drifts.getOrDefault(group.group(), noDrift);
            String groupText = group.renderSteady(drift, driftSeasons, highPayrollPercent);
            text.append(groupText);
        }
        return text.toString();
    }

    private String renderThresholds() {
        StringBuilder text = titled(THRESHOLD_TITLE, measuredSeason);
        for (ThresholdOutcome outcome : thresholdOutcomes()) {
            String outcomeText = outcome.render();
            text.append(outcomeText);
        }
        String verdict = isWithinThresholds() ? ALL_WITHIN : SOME_OUTSIDE;
        String verdictText = String.format(Locale.ROOT, verdict);
        text.append(verdictText);
        return text.toString();
    }

    private String renderReplacements() {
        StringBuilder text = titled(REPLACEMENT_TITLE);
        ReplacementFigures overall = overallReplacements();
        if (overall.isEmpty()) {
            String noReplacements = String.format(Locale.ROOT, NO_REPLACEMENTS);
            text.append(noReplacements);
            return text.toString();
        }
        String overallText = overall.render(thresholds, true);
        text.append(overallText);
        for (GroupFigures group : groupsOf(row -> true)) {
            String label = group.group().label();
            List<Replacement> replacements = group.replacements();
            ReplacementFigures groupFigures = new ReplacementFigures(label, replacements);
            if (!groupFigures.isEmpty()) {
                String groupText = groupFigures.render(thresholds, false);
                text.append(groupText);
            }
        }
        return text.toString();
    }

    private String renderOpening() {
        StringBuilder text = titled(OPENING_TITLE);
        for (GroupFigures group : openingGroups()) {
            String groupText = group.renderOpening();
            text.append(groupText);
        }
        return text.toString();
    }

    private StringBuilder titled(String title, Object... arguments) {
        String titleText = String.format(Locale.ROOT, title, arguments);
        return new StringBuilder(titleText);
    }

    private List<GroupFigures> groupsOf(Predicate<ClubSeasonFigures> selection) {
        Map<ClubGroup, List<ClubSeasonFigures>> byGroup = figures.stream()
                .filter(selection)
                .collect(Collectors.groupingBy(ClubSeasonFigures::group, TreeMap::new, Collectors.toList()));
        return byGroup.entrySet().stream()
                .map(entry -> new GroupFigures(entry.getKey(), entry.getValue()))
                .toList();
    }

    private boolean isSteadySeason(ClubSeasonFigures row) {
        return row.seasonNumber() > FIRST_SEASON;
    }

    private boolean isOpeningSeason(ClubSeasonFigures row) {
        return row.seasonNumber() == FIRST_SEASON;
    }

    private boolean isMeasuredSeason(ClubSeasonFigures row) {
        return row.seasonNumber() == measuredSeason;
    }
}

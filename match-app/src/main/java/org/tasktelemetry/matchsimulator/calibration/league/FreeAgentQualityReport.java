package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

import org.tasktelemetry.matchsimulator.calibration.league.FreeAgentQualityObserver.Observation;
import org.tasktelemetry.matchsimulator.calibration.league.FreeAgentQualityObserver.Round;
import org.tasktelemetry.matchsimulator.calibration.league.FreeAgentQualityObserver.SeriesRole;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public final class FreeAgentQualityReport {

    public static final int FIRST_MEASURED_ROUND = 13;
    public static final int LAST_MEASURED_ROUND = 25;

    private static final int FIRST_MEASURED_INDEX = FIRST_MEASURED_ROUND - 1;
    private static final int FIRST_SERIES = 1;
    private static final int FIRST_SEASON = 1;
    private static final double NOTHING_MEASURED = 0.0;
    private static final String LEVEL_TITLE = "== Livello del miglior svincolato per reparto (0 = nessuno"
            + " svincolato, 1 = livello da cinque stelle). Righe «tutte»: il miglior svincolato in assoluto del"
            + " mercato, senza serie. Righe numerate: il miglior svincolato di quella serie, dove la serie di uno"
            + " svincolato è quella il cui livello medio di rosa gli è più vicino (stima). Per ogni ramo: media"
            + " delle giornate %d-%d (colonna col nome del ramo) e minimo lungo la stagione (colonna min, media dei"
            + " minimi di ogni stagione) ==%n";
    private static final String POOL_TITLE = "== Svincolati a inizio stagione, per serie di livello (media per"
            + " stagione). Mercato iniziale: stagione 1, senza giro di apertura del computer. Dopo lotto e giro di"
            + " apertura: stagioni dalla 2, dopo il lotto di inizio stagione e il primo giro del computer. La serie"
            + " è quella del livello medio di rosa più vicino, non quella di generazione ==%n";
    private static final String TRANSFERS_TITLE = "== Acquisti del computer per giornata (media) ==%n";
    private static final String BRANCH_LINE = "%s: %s%n";
    private static final String LEVEL_HEADER = "serie  reparto       ";
    private static final String LEVEL_COLUMNS = "  %6s %6s";
    private static final String LEVEL_ROW = "  %-5s %-12s";
    private static final String LEVEL_FIGURES = "  %6.3f %6.3f";
    private static final String POOL_FIGURE = "  %s mercato iniziale: %6.1f, dopo lotto e giro di apertura: %6.1f;";
    private static final String MINIMUM_LABEL = "min";
    private static final String ALL_SERIES_LABEL = "tutte";
    private static final String NEW_LINE = System.lineSeparator();
    private static final String POOL_ROW = "  %d     ";
    private static final String TRANSFERS_ROW = "  %s: %.2f%n";

    private final Map<FreeAgentQualityBranch, List<Observation>> observations;
    private final int seriesCount;

    public FreeAgentQualityReport(Map<FreeAgentQualityBranch, List<Observation>> observations) {
        Objects.requireNonNull(observations, "observations must not be null");
        requireEveryBranchObserved(observations);
        this.observations = Map.copyOf(observations);
        this.seriesCount = seriesCountOf(observations);
    }

    public double meanLevelOfTheBest(FreeAgentQualityBranch branch, int series, Role role) {
        SeriesRole key = new SeriesRole(series, role);
        ToDoubleFunction<Round> level = levelOf(key);
        return meanOverSeasons(branch, season -> meanInTheWindow(season, level));
    }

    public double meanSeasonMinimum(FreeAgentQualityBranch branch, int series, Role role) {
        SeriesRole key = new SeriesRole(series, role);
        ToDoubleFunction<Round> level = levelOf(key);
        return meanOverSeasons(branch, season -> minimumAlongTheSeason(season, level));
    }

    public double meanOverallLevelOfTheBest(FreeAgentQualityBranch branch, Role role) {
        ToDoubleFunction<Round> level = overallLevelOf(role);
        return meanOverSeasons(branch, season -> meanInTheWindow(season, level));
    }

    public double meanOverallSeasonMinimum(FreeAgentQualityBranch branch, Role role) {
        ToDoubleFunction<Round> level = overallLevelOf(role);
        return meanOverSeasons(branch, season -> minimumAlongTheSeason(season, level));
    }

    public double meanPoolAtFirstSeason(FreeAgentQualityBranch branch, int series) {
        ToDoubleFunction<Observation> pool = poolOf(series);
        return meanOverSeasons(branch, FreeAgentQualityReport::isFirstSeason, pool);
    }

    public double meanPoolAtLaterSeasons(FreeAgentQualityBranch branch, int series) {
        Predicate<Observation> isLaterSeason = season -> !isFirstSeason(season);
        ToDoubleFunction<Observation> pool = poolOf(series);
        return meanOverSeasons(branch, isLaterSeason, pool);
    }

    public double transfersPerRound(FreeAgentQualityBranch branch) {
        List<Observation> seasons = observations.get(branch);
        return seasons.stream()
                .flatMap(season -> season.rounds().stream())
                .mapToInt(Round::transfers)
                .average()
                .orElse(NOTHING_MEASURED);
    }

    public String render() {
        StringBuilder text = new StringBuilder();
        String levels = renderLevels();
        String pools = renderPools();
        String transfers = renderTransfers();
        text.append(levels);
        text.append(pools);
        text.append(transfers);
        return text.toString();
    }

    private String renderLevels() {
        StringBuilder text = new StringBuilder();
        String title = String.format(Locale.ROOT, LEVEL_TITLE, FIRST_MEASURED_ROUND, LAST_MEASURED_ROUND);
        text.append(title);
        for (FreeAgentQualityBranch branch : FreeAgentQualityBranch.values()) {
            String legend = String.format(Locale.ROOT, BRANCH_LINE, branch.name(), branch.label());
            text.append(legend);
        }
        String header = levelHeader();
        text.append(header);
        for (Role role : Role.values()) {
            String row = overallLevelRow(role);
            text.append(row);
        }
        for (int series = FIRST_SERIES; series <= seriesCount; series++) {
            for (Role role : Role.values()) {
                String row = levelRow(series, role);
                text.append(row);
            }
        }
        return text.toString();
    }

    private String levelHeader() {
        StringBuilder header = new StringBuilder(LEVEL_HEADER);
        for (FreeAgentQualityBranch branch : FreeAgentQualityBranch.values()) {
            String columns = String.format(Locale.ROOT, LEVEL_COLUMNS, branch.name(), MINIMUM_LABEL);
            header.append(columns);
        }
        header.append(NEW_LINE);
        return header.toString();
    }

    private String overallLevelRow(Role role) {
        String start = String.format(Locale.ROOT, LEVEL_ROW, ALL_SERIES_LABEL, role.name());
        StringBuilder row = new StringBuilder(start);
        for (FreeAgentQualityBranch branch : FreeAgentQualityBranch.values()) {
            double mean = meanOverallLevelOfTheBest(branch, role);
            double minimum = meanOverallSeasonMinimum(branch, role);
            String figures = String.format(Locale.ROOT, LEVEL_FIGURES, mean, minimum);
            row.append(figures);
        }
        row.append(NEW_LINE);
        return row.toString();
    }

    private String levelRow(int series, Role role) {
        String seriesLabel = String.valueOf(series);
        String start = String.format(Locale.ROOT, LEVEL_ROW, seriesLabel, role.name());
        StringBuilder row = new StringBuilder(start);
        for (FreeAgentQualityBranch branch : FreeAgentQualityBranch.values()) {
            double mean = meanLevelOfTheBest(branch, series, role);
            double minimum = meanSeasonMinimum(branch, series, role);
            String figures = String.format(Locale.ROOT, LEVEL_FIGURES, mean, minimum);
            row.append(figures);
        }
        row.append(NEW_LINE);
        return row.toString();
    }

    private String renderPools() {
        StringBuilder text = new StringBuilder();
        String title = String.format(Locale.ROOT, POOL_TITLE);
        text.append(title);
        for (int series = FIRST_SERIES; series <= seriesCount; series++) {
            String row = poolRow(series);
            text.append(row);
        }
        return text.toString();
    }

    private String poolRow(int series) {
        String start = String.format(Locale.ROOT, POOL_ROW, series);
        StringBuilder row = new StringBuilder(start);
        for (FreeAgentQualityBranch branch : FreeAgentQualityBranch.values()) {
            double firstSeasonPool = meanPoolAtFirstSeason(branch, series);
            double laterSeasonsPool = meanPoolAtLaterSeasons(branch, series);
            String figure = String.format(Locale.ROOT, POOL_FIGURE, branch.name(), firstSeasonPool,
                    laterSeasonsPool);
            row.append(figure);
        }
        row.append(NEW_LINE);
        return row.toString();
    }

    private String renderTransfers() {
        StringBuilder text = new StringBuilder();
        String title = String.format(Locale.ROOT, TRANSFERS_TITLE);
        text.append(title);
        for (FreeAgentQualityBranch branch : FreeAgentQualityBranch.values()) {
            double transfers = transfersPerRound(branch);
            String row = String.format(Locale.ROOT, TRANSFERS_ROW, branch.name(), transfers);
            text.append(row);
        }
        return text.toString();
    }

    private double meanOverSeasons(FreeAgentQualityBranch branch, ToDoubleFunction<Observation> figure) {
        return meanOverSeasons(branch, season -> true, figure);
    }

    private double meanOverSeasons(FreeAgentQualityBranch branch, Predicate<Observation> selection,
            ToDoubleFunction<Observation> figure) {
        List<Observation> seasons = observations.get(branch);
        return seasons.stream()
                .filter(selection)
                .mapToDouble(figure)
                .average()
                .orElse(NOTHING_MEASURED);
    }

    private double meanInTheWindow(Observation season, ToDoubleFunction<Round> level) {
        List<Round> rounds = season.rounds();
        int size = rounds.size();
        int from = Math.min(FIRST_MEASURED_INDEX, size);
        int to = Math.min(LAST_MEASURED_ROUND, size);
        List<Round> window = rounds.subList(from, to);
        return window.stream()
                .mapToDouble(level)
                .average()
                .orElse(NOTHING_MEASURED);
    }

    private double minimumAlongTheSeason(Observation season, ToDoubleFunction<Round> level) {
        return season.rounds().stream()
                .mapToDouble(level)
                .min()
                .orElse(NOTHING_MEASURED);
    }

    private static ToDoubleFunction<Round> levelOf(SeriesRole key) {
        return round -> round.bestLevels().get(key);
    }

    private static ToDoubleFunction<Round> overallLevelOf(Role role) {
        return round -> round.bestOverall().get(role);
    }

    private static ToDoubleFunction<Observation> poolOf(int series) {
        return season -> season.poolAtStartBySeries().get(series);
    }

    private static boolean isFirstSeason(Observation season) {
        return season.seasonNumber() == FIRST_SEASON;
    }

    private static int seriesCountOf(Map<FreeAgentQualityBranch, List<Observation>> observations) {
        List<Observation> seasons = observations.values().iterator().next();
        return seasons.get(0).poolAtStartBySeries().size();
    }

    private static void requireEveryBranchObserved(Map<FreeAgentQualityBranch, List<Observation>> observations) {
        for (FreeAgentQualityBranch branch : FreeAgentQualityBranch.values()) {
            List<Observation> seasons = observations.get(branch);
            if (seasons == null || seasons.isEmpty()) {
                throw new IllegalArgumentException("branch " + branch + " has no observed season");
            }
        }
    }
}

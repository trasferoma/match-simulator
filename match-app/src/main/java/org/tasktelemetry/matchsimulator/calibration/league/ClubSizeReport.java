package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.league.economy.ClubFinanceProfile;
import org.tasktelemetry.matchsimulator.league.economy.ClubSize;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeChangeReason;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeProfile;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeStepThresholds;

public record ClubSizeReport(ClubSizeProfile profile, ManagementBenchConfig config, int threads,
        ClubFinanceProfile finance, List<ClubSizeChain> chains) {

    private static final String THREADS = "thread usati: %d%n";
    private static final String PROFILE = "soglie in uso: margine di promozione inaspettata %d posizioni; piccolo-medio"
            + " crescita %d, discesa %d posizioni; medio-grande crescita %d, discesa %d posizioni; stagioni sotto le"
            + " attese per scendere %d; stagioni da grande nella serie più bassa per scendere %d%n";
    private static final String SETUP = "stagioni per catena: %d; semi: %s; club-stagione simulati: %d%n";
    private static final String DRIFT_TITLE = "club per dimensione a inizio stagione (media sui semi; l'ultima riga"
            + " è dopo l'ultima revisione):%n";
    private static final String DRIFT_SEASON = "  stagione %d:";
    private static final String DRIFT_SERIES = " serie %s piccoli %.1f medi %.1f grandi %.1f;";
    private static final String DRIFT_LARGE = " grandi in tutto %.1f (per seme: %s)%n";
    private static final String LARGE_SUMMARY = "grandi: %.1f all'inizio, %.1f dopo l'ultima revisione; criterio di"
            + " orientamento: fra %d e %d dopo 30 stagioni%n";
    private static final String DECADE_TITLE = "cambi di dimensione per decennio (somma sui semi):%n";
    private static final String DECADE_LINE = "  stagioni %d-%d: cambi %d (crescite %d, discese %d); per motivo:%s%n";
    private static final String REASON_COUNT = " %s %d;";
    private static final String SERIES_RATE = "cambi per stagione nella serie %s: %.2f (media sui semi; criterio di"
            + " orientamento: da %d a %d)%n";
    private static final String SPIRALS = "club scesi due volte entro tre stagioni: %d su %d con almeno una discesa"
            + " (criterio di orientamento: nessuno)%n";
    private static final String DESCENT_IMPOSSIBLE = "club-stagione previsti oltre il limite che rende impossibile"
            + " la discesa per rendimento: %d su %d (%.1f%%)%n";
    private static final String STEP_TITLE = "valore in denaro di un gradino di dimensione, quota della serie"
            + " (migliaia):%n";
    private static final String STEP_LINE = "  serie %s: piccolo -> medio %+d, medio -> grande %+d%n";
    private static final String NO_STOP = "nessuna soglia di arresto: i numeri servono alla scelta delle soglie%n";
    private static final String SEPARATOR = ", ";
    private static final int SEASONS_BETWEEN_SNAPSHOTS = 5;
    private static final int SEASONS_PER_DECADE = 10;
    private static final int LARGE_CLUBS_MINIMUM = 9;
    private static final int LARGE_CLUBS_MAXIMUM = 15;
    private static final int CHANGES_PER_SEASON_MINIMUM = 1;
    private static final int CHANGES_PER_SEASON_MAXIMUM = 3;
    private static final int MAXIMUM_SEASONS_BETWEEN_CLOSE_DESCENTS = 2;
    private static final double PERCENT = 100.0;

    public ClubSizeReport {
        Objects.requireNonNull(profile, "club size profile must not be null");
        Objects.requireNonNull(config, "config must not be null");
        Objects.requireNonNull(finance, "club finance profile must not be null");
        Objects.requireNonNull(chains, "chains must not be null");
        chains = List.copyOf(chains);
    }

    public String render() {
        StringBuilder text = new StringBuilder();
        String threadsText = String.format(Locale.ROOT, THREADS, threads);
        text.append(threadsText);
        String profileText = renderProfile();
        text.append(profileText);
        String setupText = renderSetup();
        text.append(setupText);
        String driftText = renderDrift();
        text.append(driftText);
        String changesText = renderChanges();
        text.append(changesText);
        String spiralsText = renderSpirals();
        text.append(spiralsText);
        String impossibleText = renderDescentImpossible();
        text.append(impossibleText);
        String stepText = renderStepValues();
        text.append(stepText);
        String noStopText = String.format(Locale.ROOT, NO_STOP);
        text.append(noStopText);
        return text.toString();
    }

    private String renderProfile() {
        ClubSizeStepThresholds smallMedium = profile.smallMedium();
        ClubSizeStepThresholds mediumLarge = profile.mediumLarge();
        return String.format(Locale.ROOT, PROFILE, profile.unexpectedPromotionMarginPositions(),
                smallMedium.growthPositions(), smallMedium.descentPositions(), mediumLarge.growthPositions(),
                mediumLarge.descentPositions(), profile.belowSeasonsForDescent(),
                profile.lowestSeriesSeasonsForLargeDescent());
    }

    private String renderSetup() {
        List<Long> seeds = config.seeds();
        int clubSeasons = teamSeasons().size();
        return String.format(Locale.ROOT, SETUP, config.seasonsPerChain(), seeds, clubSeasons);
    }

    private String renderDrift() {
        StringBuilder text = new StringBuilder();
        String title = String.format(Locale.ROOT, DRIFT_TITLE);
        text.append(title);
        for (int seasonNumber : snapshotSeasons()) {
            String line = renderDriftSeason(seasonNumber);
            text.append(line);
        }
        String summary = renderLargeSummary();
        text.append(summary);
        return text.toString();
    }

    private String renderDriftSeason(int seasonNumber) {
        StringBuilder text = new StringBuilder();
        String head = String.format(Locale.ROOT, DRIFT_SEASON, seasonNumber);
        text.append(head);
        for (String division : divisions()) {
            String series = renderDriftSeries(seasonNumber, division);
            text.append(series);
        }
        double largeAverage = averageLargeOf(seasonNumber);
        String largeBySeed = largeBySeedText(seasonNumber);
        String largeText = String.format(Locale.ROOT, DRIFT_LARGE, largeAverage, largeBySeed);
        text.append(largeText);
        return text.toString();
    }

    private String renderDriftSeries(int seasonNumber, String division) {
        double small = averageOf(seasonNumber, division, ClubSize.SMALL);
        double medium = averageOf(seasonNumber, division, ClubSize.MEDIUM);
        double large = averageOf(seasonNumber, division, ClubSize.LARGE);
        return String.format(Locale.ROOT, DRIFT_SERIES, division, small, medium, large);
    }

    private String renderLargeSummary() {
        int lastSnapshot = config.seasonsPerChain() + 1;
        double initial = averageLargeOf(1);
        double last = averageLargeOf(lastSnapshot);
        return String.format(Locale.ROOT, LARGE_SUMMARY, initial, last, LARGE_CLUBS_MINIMUM, LARGE_CLUBS_MAXIMUM);
    }

    private String largeBySeedText(int seasonNumber) {
        List<String> counts = new ArrayList<>();
        for (long seed : config.seeds()) {
            long large = teamSeasons().stream()
                    .filter(teamSeason -> teamSeason.seed() == seed)
                    .filter(teamSeason -> teamSeason.seasonNumber() == seasonNumber)
                    .filter(teamSeason -> teamSeason.size() == ClubSize.LARGE)
                    .count();
            String largeText = Long.toString(large);
            counts.add(largeText);
        }
        return String.join(SEPARATOR, counts);
    }

    private double averageOf(int seasonNumber, String division, ClubSize size) {
        long total = teamSeasons().stream()
                .filter(teamSeason -> teamSeason.seasonNumber() == seasonNumber)
                .filter(teamSeason -> teamSeason.division().equals(division))
                .filter(teamSeason -> teamSeason.size() == size)
                .count();
        return (double) total / config.seeds().size();
    }

    private double averageLargeOf(int seasonNumber) {
        long total = teamSeasons().stream()
                .filter(teamSeason -> teamSeason.seasonNumber() == seasonNumber)
                .filter(teamSeason -> teamSeason.size() == ClubSize.LARGE)
                .count();
        return (double) total / config.seeds().size();
    }

    private List<Integer> snapshotSeasons() {
        int lastSnapshot = config.seasonsPerChain() + 1;
        return IntStream.rangeClosed(1, lastSnapshot)
                .filter(seasonNumber -> isSnapshot(seasonNumber, lastSnapshot))
                .boxed()
                .toList();
    }

    private boolean isSnapshot(int seasonNumber, int lastSnapshot) {
        boolean everyFewSeasons = (seasonNumber - 1) % SEASONS_BETWEEN_SNAPSHOTS == 0;
        return everyFewSeasons || seasonNumber == lastSnapshot;
    }

    private String renderChanges() {
        StringBuilder text = new StringBuilder();
        String title = String.format(Locale.ROOT, DECADE_TITLE);
        text.append(title);
        int decades = (config.seasonsPerChain() + SEASONS_PER_DECADE - 1) / SEASONS_PER_DECADE;
        for (int decade = 0; decade < decades; decade++) {
            String line = renderDecade(decade);
            text.append(line);
        }
        for (String division : divisions()) {
            String rate = renderSeriesRate(division);
            text.append(rate);
        }
        return text.toString();
    }

    private String renderDecade(int decade) {
        int firstSeason = decade * SEASONS_PER_DECADE + 1;
        int lastSeason = Math.min(config.seasonsPerChain(), firstSeason + SEASONS_PER_DECADE - 1);
        List<ClubSizeChange> inDecade = changes().stream()
                .filter(change -> change.seasonNumber() >= firstSeason && change.seasonNumber() <= lastSeason)
                .toList();
        long growths = inDecade.stream()
                .filter(ClubSizeChange::isGrowth)
                .count();
        long descents = inDecade.size() - growths;
        String reasons = renderReasons(inDecade);
        int changeCount = inDecade.size();
        return String.format(Locale.ROOT, DECADE_LINE, firstSeason, lastSeason, changeCount, growths, descents,
                reasons);
    }

    private String renderReasons(List<ClubSizeChange> inDecade) {
        StringBuilder text = new StringBuilder();
        for (ClubSizeChangeReason reason : ClubSizeChangeReason.values()) {
            if (reason == ClubSizeChangeReason.UNCHANGED) {
                continue;
            }
            long count = inDecade.stream()
                    .filter(change -> change.reason() == reason)
                    .count();
            String reasonName = reasonName(reason);
            String reasonText = String.format(Locale.ROOT, REASON_COUNT, reasonName, count);
            text.append(reasonText);
        }
        return text.toString();
    }

    private String reasonName(ClubSizeChangeReason reason) {
        return switch (reason) {
            case UNEXPECTED_PROMOTION -> "promozione inaspettata";
            case FAR_ABOVE_EXPECTATIONS -> "molto sopra le attese";
            case FAR_BELOW_EXPECTATIONS -> "molto sotto le attese";
            case LONG_STAY_IN_LOWEST_SERIES -> "troppo a lungo nella serie più bassa";
            case UNCHANGED -> "nessun cambio";
        };
    }

    private String renderSeriesRate(String division) {
        long inSeries = changes().stream()
                .filter(change -> change.division().equals(division))
                .count();
        int seedCount = config.seeds().size();
        double perSeason = (double) inSeries / (seedCount * config.seasonsPerChain());
        return String.format(Locale.ROOT, SERIES_RATE, division, perSeason, CHANGES_PER_SEASON_MINIMUM,
                CHANGES_PER_SEASON_MAXIMUM);
    }

    private String renderSpirals() {
        Map<String, List<Integer>> descentSeasonsByClub = descentSeasonsByClub();
        long spirals = descentSeasonsByClub.values().stream()
                .filter(this::hasCloseDescents)
                .count();
        return String.format(Locale.ROOT, SPIRALS, spirals, descentSeasonsByClub.size());
    }

    private Map<String, List<Integer>> descentSeasonsByClub() {
        Map<String, List<Integer>> descentSeasonsByClub = new LinkedHashMap<>();
        for (ClubSizeChange change : changes()) {
            if (!change.isGrowth()) {
                String clubKey = change.clubKey();
                List<Integer> seasons = descentSeasonsByClub.computeIfAbsent(clubKey, key -> new ArrayList<>());
                seasons.add(change.seasonNumber());
            }
        }
        return descentSeasonsByClub;
    }

    private boolean hasCloseDescents(List<Integer> descentSeasons) {
        for (int index = 1; index < descentSeasons.size(); index++) {
            int gap = descentSeasons.get(index) - descentSeasons.get(index - 1);
            if (gap <= MAXIMUM_SEASONS_BETWEEN_CLOSE_DESCENTS) {
                return true;
            }
        }
        return false;
    }

    private String renderDescentImpossible() {
        long impossible = teamSeasons().stream()
                .filter(ClubSizeTeamSeason::descentByResultsImpossible)
                .count();
        int total = teamSeasons().size();
        double sharePercent = total == 0 ? 0 : (double) impossible / total * PERCENT;
        return String.format(Locale.ROOT, DESCENT_IMPOSSIBLE, impossible, total, sharePercent);
    }

    private String renderStepValues() {
        StringBuilder text = new StringBuilder();
        String title = String.format(Locale.ROOT, STEP_TITLE);
        text.append(title);
        List<String> divisions = divisions();
        for (int index = 0; index < divisions.size(); index++) {
            int seriesRank = index + 1;
            int smallToMedium = stepValue(seriesRank, ClubSize.SMALL, ClubSize.MEDIUM);
            int mediumToLarge = stepValue(seriesRank, ClubSize.MEDIUM, ClubSize.LARGE);
            String division = divisions.get(index);
            String line = String.format(Locale.ROOT, STEP_LINE, division, smallToMedium, mediumToLarge);
            text.append(line);
        }
        return text.toString();
    }

    private int stepValue(int seriesRank, ClubSize from, ClubSize to) {
        int incomeBefore = finance.seriesIncomeOf(seriesRank, from);
        int incomeAfter = finance.seriesIncomeOf(seriesRank, to);
        return incomeAfter - incomeBefore;
    }

    private List<String> divisions() {
        return teamSeasons().stream()
                .map(ClubSizeTeamSeason::division)
                .distinct()
                .toList();
    }

    private List<ClubSizeTeamSeason> teamSeasons() {
        return chains.stream()
                .flatMap(chain -> chain.teamSeasons().stream())
                .toList();
    }

    private List<ClubSizeChange> changes() {
        return chains.stream()
                .flatMap(chain -> chain.changes().stream())
                .toList();
    }

    public record ClubSizeChain(List<ClubSizeTeamSeason> teamSeasons, List<ClubSizeChange> changes) {

        public ClubSizeChain {
            Objects.requireNonNull(teamSeasons, "team seasons must not be null");
            Objects.requireNonNull(changes, "changes must not be null");
            teamSeasons = List.copyOf(teamSeasons);
            changes = List.copyOf(changes);
        }
    }

    public record ClubSizeTeamSeason(long seed, int seasonNumber, String division, ClubSize size,
            boolean descentByResultsImpossible) {

        public ClubSizeTeamSeason {
            Objects.requireNonNull(division, "division must not be null");
            Objects.requireNonNull(size, "club size must not be null");
        }
    }

    public record ClubSizeChange(long seed, int seasonNumber, String teamName, String division,
            ClubSize previousSize, ClubSize size, ClubSizeChangeReason reason) {

        public ClubSizeChange {
            Objects.requireNonNull(teamName, "team name must not be null");
            Objects.requireNonNull(division, "division must not be null");
            Objects.requireNonNull(previousSize, "previous size must not be null");
            Objects.requireNonNull(size, "club size must not be null");
            Objects.requireNonNull(reason, "reason must not be null");
        }

        public boolean isGrowth() {
            return size.ordinal() > previousSize.ordinal();
        }

        public String clubKey() {
            return seed + ":" + teamName;
        }
    }
}

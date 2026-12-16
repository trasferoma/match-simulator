package org.tasktelemetry.matchsimulator.calibration.fatigue;

import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Predicate;

import org.tasktelemetry.matchsimulator.engine.event.FatigueBand;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public final class FatigueReport {

    private static final List<Role> OUTFIELD_SECTORS = List.of(Role.DEFENDER, Role.MIDFIELDER, Role.FORWARD);
    private static final String UNDEFINED = "n/d";
    private static final String TITLE_FORMAT = "Misura della stanchezza: %d stagioni, %d partite, %d squadre-partita, "
            + "seme %d";
    private static final String SCOPE_NOTE = "Giocatori di movimento in campo, portieri esclusi; la banda si ricava "
            + "solo dagli eventi; lo stato al minuto M precede il primo evento da M:00 in poi";
    private static final String BAND_HEADER = "  %-8s %9s %9s %9s";
    private static final String BAND_ROW = "  %-8d %8.1f%% %8.1f%% %8.1f%%";
    private static final String GROUP_HEADER = "  %-24s %10s %9s %9s";
    private static final String GROUP_ROW = "  %-24s %10d %8.1f%% %8.1f%%";
    private static final String MATCHES_WITH_EXHAUSTED_FORMAT = "  partite con almeno uno sfinito: %.1f%%";
    private static final String COUNT_PER_TEAM_FORMAT = "  %s: media %.2f, massimo %d";
    private static final String FIRST_EXHAUSTED_FORMAT = "  minuto del primo sfinito (%d squadre): media %s, minimo %s";
    private static final String EARLY_EXHAUSTIONS_FORMAT = "  sfinimenti prima del %d': %.1f%%";
    private static final String MEDIAN_TIRED_FORMAT =
            "  minuto in cui si diventa stanchi la prima volta (%d giocatori): mediana %s";
    private static final String SPREAD_FORMAT =
            "  dispersione per chi gioca tutta la partita (%d stanchi, %d mai stanchi): dev. std. %s minuti";
    private static final String SUBSTITUTIONS_FORMAT = "Cambi per squadra: media %.2f";

    private final FatigueBenchConfig config;
    private final FatigueMeterConfig meterConfig;
    private final FatigueStatistics statistics;

    public FatigueReport(FatigueBenchConfig config, FatigueMeterConfig meterConfig, FatigueStatistics statistics) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.meterConfig = Objects.requireNonNull(meterConfig, "meter configuration must not be null");
        this.statistics = Objects.requireNonNull(statistics, "statistics must not be null");
    }

    public String render() {
        StringBuilder text = new StringBuilder();
        appendHeader(text);
        appendBandShares(text);
        appendExhaustion(text);
        appendTiredness(text);
        appendEndOfMatchGroups(text);
        appendExposureGroups(text);
        appendSubstitutions(text);
        return text.toString();
    }

    private void appendHeader(StringBuilder text) {
        int seasons = config.seasons();
        int matches = statistics.matchCount();
        int teamMatches = statistics.teamMatchCount();
        long baseSeed = config.baseSeed();
        String title = String.format(Locale.ITALY, TITLE_FORMAT, seasons, matches, teamMatches, baseSeed);
        appendLine(text, title);
        appendLine(text, SCOPE_NOTE);
    }

    private void appendBandShares(StringBuilder text) {
        appendLine(text, "");
        appendLine(text, "Giocatori in campo per banda, media su tutte le squadre");
        String header = String.format(Locale.ITALY, BAND_HEADER, "minuto", "freschi", "stanchi", "sfiniti");
        appendLine(text, header);
        for (int minute : meterConfig.checkpointMinutes()) {
            String row = renderBandRow(minute);
            appendLine(text, row);
        }
    }

    private String renderBandRow(int minute) {
        BandCounts counts = statistics.countsAt(minute);
        double fresh = percentOf(counts, FatigueBand.FRESH);
        double tired = percentOf(counts, FatigueBand.TIRED);
        double exhausted = percentOf(counts, FatigueBand.EXHAUSTED);
        return String.format(Locale.ITALY, BAND_ROW, minute, fresh, tired, exhausted);
    }

    private void appendExhaustion(StringBuilder text) {
        appendLine(text, "");
        appendLine(text, "Sfiniti");
        String matchesLine = renderMatchesWithExhaustedPlayers();
        appendLine(text, matchesLine);
        IntSummaryStatistics ever = statistics.exhaustedPlayersPerTeam();
        String everLine = renderCountPerTeam("sfiniti per squadra, in qualunque momento", ever);
        appendLine(text, everLine);
        IntSummaryStatistics atEnd = statistics.exhaustedPlayersAtEndPerTeam();
        String atEndLine = renderCountPerTeam("sfiniti per squadra, in campo a fine partita", atEnd);
        appendLine(text, atEndLine);
        String firstLine = renderFirstExhaustedMinute();
        appendLine(text, firstLine);
        String earlyLine = renderEarlyExhaustions();
        appendLine(text, earlyLine);
    }

    private String renderMatchesWithExhaustedPlayers() {
        double share = statistics.shareOfMatchesWithExhaustedPlayers();
        double percent = percentOf(share);
        return String.format(Locale.ITALY, MATCHES_WITH_EXHAUSTED_FORMAT, percent);
    }

    private String renderCountPerTeam(String label, IntSummaryStatistics counts) {
        double average = counts.getAverage();
        int maximum = counts.getMax();
        return String.format(Locale.ITALY, COUNT_PER_TEAM_FORMAT, label, average, maximum);
    }

    private String renderFirstExhaustedMinute() {
        MinuteSample minutes = statistics.firstExhaustedMinutePerTeam();
        int teams = minutes.size();
        double meanMinute = minutes.mean();
        double earliestMinute = minutes.min();
        String mean = number(meanMinute);
        String earliest = number(earliestMinute);
        return String.format(Locale.ITALY, FIRST_EXHAUSTED_FORMAT, teams, mean, earliest);
    }

    private String renderEarlyExhaustions() {
        int lateMinute = meterConfig.lateExhaustionMinute();
        double share = statistics.shareOfExhaustionsBeforeLateMinute();
        double percent = percentOf(share);
        return String.format(Locale.ITALY, EARLY_EXHAUSTIONS_FORMAT, lateMinute, percent);
    }

    private void appendTiredness(StringBuilder text) {
        appendLine(text, "");
        appendLine(text, "Stanchi");
        String medianLine = renderMedianTiredMinute();
        appendLine(text, medianLine);
        String spreadLine = renderTiredMinuteSpread();
        appendLine(text, spreadLine);
    }

    private String renderMedianTiredMinute() {
        MinuteSample firstTired = statistics.firstTiredMinutes();
        int players = firstTired.size();
        double medianMinute = firstTired.median();
        String median = number(medianMinute);
        return String.format(Locale.ITALY, MEDIAN_TIRED_FORMAT, players, median);
    }

    private String renderTiredMinuteSpread() {
        MinuteSample fullMatch = statistics.fullMatchFirstTiredMinutes();
        int tiredPlayers = fullMatch.size();
        int neverTired = statistics.fullMatchPlayersNeverTired();
        double deviationMinutes = fullMatch.standardDeviation();
        String deviation = number(deviationMinutes);
        return String.format(Locale.ITALY, SPREAD_FORMAT, tiredPlayers, neverTired, deviation);
    }

    private void appendEndOfMatchGroups(StringBuilder text) {
        appendLine(text, "");
        appendLine(text, "Stato a fine partita dei giocatori in campo");
        String header = String.format(Locale.ITALY, GROUP_HEADER, "gruppo", "giocatori", "stanchi", "sfiniti");
        appendLine(text, header);
        for (StaminaTier tier : StaminaTier.values()) {
            appendTierGroup(text, tier);
        }
        for (Role sector : OUTFIELD_SECTORS) {
            appendSectorGroup(text, sector);
        }
    }

    private void appendExposureGroups(StringBuilder text) {
        appendLine(text, "");
        appendLine(text, "Giocatori che hanno giocato: stanchi o sfiniti almeno una volta (settore = ruolo naturale)");
        String header = String.format(Locale.ITALY, GROUP_HEADER, "gruppo", "giocatori", "stanchi", "sfiniti");
        appendLine(text, header);
        for (StaminaTier tier : StaminaTier.values()) {
            String label = tierLabel(tier);
            Predicate<PlayerFatigueHistory> group = history -> isOfTier(history.stamina(), tier);
            appendExposureRow(text, label, group);
        }
        for (Role sector : OUTFIELD_SECTORS) {
            String label = sectorLabel(sector);
            Predicate<PlayerFatigueHistory> group = history -> history.sector() == sector;
            appendExposureRow(text, label, group);
        }
    }

    private void appendExposureRow(StringBuilder text, String label, Predicate<PlayerFatigueHistory> group) {
        FatigueExposure exposure = statistics.exposureOf(group);
        double tiredShare = exposure.tiredShare();
        double tired = percentOf(tiredShare);
        double exhaustedShare = exposure.exhaustedShare();
        double exhausted = percentOf(exhaustedShare);
        String row = String.format(Locale.ITALY, GROUP_ROW, label, exposure.players(), tired, exhausted);
        appendLine(text, row);
    }

    private void appendTierGroup(StringBuilder text, StaminaTier tier) {
        String label = tierLabel(tier);
        Predicate<PitchPlayerState> group = player -> isOfTier(player, tier);
        appendGroup(text, label, group);
    }

    private boolean isOfTier(PitchPlayerState player, StaminaTier tier) {
        return isOfTier(player.stamina(), tier);
    }

    private boolean isOfTier(int stamina, StaminaTier tier) {
        return StaminaTier.of(stamina, meterConfig) == tier;
    }

    private void appendSectorGroup(StringBuilder text, Role sector) {
        String label = sectorLabel(sector);
        Predicate<PitchPlayerState> group = player -> player.sector() == sector;
        appendGroup(text, label, group);
    }

    private void appendGroup(StringBuilder text, String label, Predicate<PitchPlayerState> group) {
        BandCounts counts = statistics.endCountsOf(group);
        int players = counts.total();
        double tired = percentOf(counts, FatigueBand.TIRED);
        double exhausted = percentOf(counts, FatigueBand.EXHAUSTED);
        String row = String.format(Locale.ITALY, GROUP_ROW, label, players, tired, exhausted);
        appendLine(text, row);
    }

    private void appendSubstitutions(StringBuilder text) {
        appendLine(text, "");
        double average = statistics.substitutionsPerTeam();
        String line = String.format(Locale.ITALY, SUBSTITUTIONS_FORMAT, average);
        appendLine(text, line);
    }

    private String tierLabel(StaminaTier tier) {
        return switch (tier) {
            case LOW -> "stamina bassa (< " + meterConfig.lowStaminaBelow() + ")";
            case MEDIUM -> "stamina media";
            case HIGH -> "stamina alta (>= " + meterConfig.highStaminaFrom() + ")";
        };
    }

    private String sectorLabel(Role sector) {
        return switch (sector) {
            case GOALKEEPER -> "portiere";
            case DEFENDER -> "difesa";
            case MIDFIELDER -> "centrocampo";
            case FORWARD -> "attacco";
        };
    }

    private double percentOf(BandCounts counts, FatigueBand band) {
        double share = counts.shareOf(band);
        return percentOf(share);
    }

    private double percentOf(double share) {
        return share * 100;
    }

    private String number(double value) {
        if (Double.isNaN(value)) {
            return UNDEFINED;
        }
        return String.format(Locale.ITALY, "%.1f", value);
    }

    private void appendLine(StringBuilder text, String line) {
        String separator = System.lineSeparator();
        text.append(line).append(separator);
    }
}

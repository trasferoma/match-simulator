package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

public record MarketReport(List<MarketSeasonFigures> withMarket, List<MarketSeasonFigures> withoutMarket,
        EconomyThresholds thresholds, int measuredSeason, int wealthGroupPercent) {

    private static final int PERCENT = 100;
    private static final int MINIMUM_WEALTH_GROUP_SIZE = 1;
    private static final String PROMOTION_TITLE = "== Promosse che retrocedono la stagione dopo (per serie di arrivo"
            + " e dimensione) ==%n";
    private static final String ACCOUNTS_TITLE = "== Conti: ultima stagione misurata (la %d) di ogni seme, per serie e"
            + " dimensione (senza i prezzi di vendite e acquisti del mercato né gli stipendi residui pagati sugli"
            + " acquisti in stagione) ==%n";
    private static final String WEALTH_TITLE = "== Club più ricchi e più poveri (primi e ultimi %d%% per saldo a fine"
            + " stagione, tutti i semi insieme) ==%n";
    private static final String MARKET_TITLE = "== Mercato per stagione (media per seme) ==%n";
    private static final String TRANSFER_TITLE = "== Acquisti per tipo (media per seme e stagione) ==%n";
    private static final String ROSTER_TITLE = "== Rose per serie e dimensione ==%n";
    private static final String SIZE_TITLE = "== Dimensione delle rose (rilevazioni a inizio stagione e a ogni"
            + " giornata) ==%n";
    private static final String SUBSTITUTE_TITLE = "== Sostituti per stagione (tutti i semi insieme) ==%n";
    private static final String BRANCH_HEADER = "-- %s --%n";
    private static final String ALL_WITHIN = "  Esito: tutti i gruppi entro la soglia%n";
    private static final String SOME_OUTSIDE = "  Esito: ci sono gruppi fuori soglia (righe AVVISO)%n";
    private static final String SUBSTITUTE_LINE = "  stagione %d: %d sostituti (%.2f per club)%n";
    private static final String SIZE_LINE = "  %d giocatori: %.1f%%%n";
    private static final Comparator<ClubMarketRow> RICHEST_FIRST = Comparator
            .comparingInt((ClubMarketRow row) -> row.accounts().closingBalanceThousands())
            .reversed()
            .thenComparingLong(ClubMarketRow::seed)
            .thenComparing(ClubMarketRow::teamName);

    public MarketReport {
        Objects.requireNonNull(withMarket, "figures with market must not be null");
        Objects.requireNonNull(withoutMarket, "figures without market must not be null");
        Objects.requireNonNull(thresholds, "thresholds must not be null");
        withMarket = List.copyOf(withMarket);
        withoutMarket = List.copyOf(withoutMarket);
    }

    public List<ClubMarketRow> rowsOf(MarketBranch branch) {
        List<MarketSeasonFigures> figures = branch == MarketBranch.WITH_MARKET ? withMarket : withoutMarket;
        return figures.stream()
                .flatMap(season -> season.clubs().stream())
                .toList();
    }

    public List<PromotionFigures> promotionsOf(MarketBranch branch) {
        List<ClubMarketRow> promoted = rowsOf(branch).stream()
                .filter(ClubMarketRow::promotedIntoSeason)
                .toList();
        return rowsByGroup(promoted).entrySet().stream()
                .map(entry -> new PromotionFigures(entry.getKey(), entry.getValue()))
                .toList();
    }

    public List<ThresholdOutcome> thresholdOutcomesOf(MarketBranch branch) {
        List<ClubMarketRow> measured = rowsOf(branch).stream()
                .filter(row -> row.seasonNumber() == measuredSeason)
                .toList();
        return rowsByGroup(measured).entrySet().stream()
                .map(entry -> outcomeOf(entry.getKey(), entry.getValue()))
                .toList();
    }

    public List<WealthFigures> wealthOf(MarketBranch branch) {
        List<ClubMarketRow> rows = rowsOf(branch);
        return rowsBySeason(rows).entrySet().stream()
                .map(entry -> wealthOfSeason(entry.getKey(), entry.getValue()))
                .toList();
    }

    public List<RosterShapeFigures> rosterShapesOf(MarketBranch branch) {
        List<ClubMarketRow> rows = rowsOf(branch);
        return rowsByGroup(rows).entrySet().stream()
                .map(entry -> new RosterShapeFigures(entry.getKey(), entry.getValue()))
                .toList();
    }

    public List<MarketMovementFigures> movementsBySeason() {
        Map<Integer, List<MarketFlow>> bySeason = withMarket.stream()
                .collect(Collectors.groupingBy(MarketSeasonFigures::seasonNumber, TreeMap::new,
                        Collectors.mapping(MarketSeasonFigures::flow, Collectors.toList())));
        return bySeason.entrySet().stream()
                .map(entry -> new MarketMovementFigures(entry.getKey(), entry.getValue()))
                .toList();
    }

    public TransferTypeFigures transferTypes() {
        List<MarketFlow> flows = withMarket.stream()
                .map(MarketSeasonFigures::flow)
                .toList();
        return new TransferTypeFigures(flows);
    }

    public String render() {
        String promotions = renderPromotions();
        String accounts = renderAccounts();
        String wealth = renderWealth();
        String market = renderMarket();
        String rosters = renderRosters();
        String sizes = renderSizes();
        String substitutes = renderSubstitutes();
        return promotions + accounts + wealth + market + rosters + sizes + substitutes;
    }

    private String renderPromotions() {
        String title = titled(PROMOTION_TITLE);
        return renderPerBranch(title, this::promotionsText);
    }

    private String renderAccounts() {
        String title = titled(ACCOUNTS_TITLE, measuredSeason);
        return renderPerBranch(title, this::accountsText);
    }

    private String renderWealth() {
        String title = titled(WEALTH_TITLE, wealthGroupPercent);
        return renderPerBranch(title, this::wealthText);
    }

    private String renderRosters() {
        String title = titled(ROSTER_TITLE);
        return renderPerBranch(title, this::rosterShapesText);
    }

    private String renderSizes() {
        String title = titled(SIZE_TITLE);
        return renderPerBranch(title, this::sizesText);
    }

    private String renderSubstitutes() {
        String title = titled(SUBSTITUTE_TITLE);
        return renderPerBranch(title, this::substitutesText);
    }

    private String renderPerBranch(String title, Function<MarketBranch, String> section) {
        StringBuilder text = new StringBuilder(title);
        for (MarketBranch branch : MarketBranch.values()) {
            String header = titled(BRANCH_HEADER, branch.label());
            String body = section.apply(branch);
            text.append(header).append(body);
        }
        return text.toString();
    }

    private String renderMarket() {
        String marketTitle = titled(MARKET_TITLE);
        StringBuilder text = new StringBuilder(marketTitle);
        for (MarketMovementFigures season : movementsBySeason()) {
            String line = season.render();
            text.append(line);
        }
        String transferTitle = titled(TRANSFER_TITLE);
        String transferLines = transferTypes().render();
        text.append(transferTitle).append(transferLines);
        return text.toString();
    }

    private String promotionsText(MarketBranch branch) {
        StringBuilder text = new StringBuilder();
        for (PromotionFigures figures : promotionsOf(branch)) {
            String line = figures.render();
            text.append(line);
        }
        return text.toString();
    }

    private String accountsText(MarketBranch branch) {
        List<ThresholdOutcome> outcomes = thresholdOutcomesOf(branch);
        StringBuilder text = new StringBuilder();
        for (ThresholdOutcome outcome : outcomes) {
            String line = outcome.render();
            text.append(line);
        }
        boolean everyGroupWithin = outcomes.stream()
                .allMatch(ThresholdOutcome::isWithin);
        String verdict = everyGroupWithin ? ALL_WITHIN : SOME_OUTSIDE;
        String verdictText = titled(verdict);
        text.append(verdictText);
        return text.toString();
    }

    private String wealthText(MarketBranch branch) {
        StringBuilder text = new StringBuilder();
        for (WealthFigures figures : wealthOf(branch)) {
            String line = figures.render();
            text.append(line);
        }
        return text.toString();
    }

    private String rosterShapesText(MarketBranch branch) {
        StringBuilder text = new StringBuilder();
        for (RosterShapeFigures figures : rosterShapesOf(branch)) {
            String line = figures.render();
            text.append(line);
        }
        return text.toString();
    }

    private String sizesText(MarketBranch branch) {
        List<Integer> sizes = rowsOf(branch).stream()
                .flatMap(row -> row.roster().sizes().stream())
                .toList();
        Map<Integer, Long> countBySize = sizes.stream()
                .collect(Collectors.groupingBy(Function.identity(), TreeMap::new, Collectors.counting()));
        StringBuilder text = new StringBuilder();
        for (Map.Entry<Integer, Long> entry : countBySize.entrySet()) {
            double percent = (double) entry.getValue() / sizes.size() * PERCENT;
            String line = String.format(Locale.ROOT, SIZE_LINE, entry.getKey(), percent);
            text.append(line);
        }
        return text.toString();
    }

    private String substitutesText(MarketBranch branch) {
        List<ClubMarketRow> rows = rowsOf(branch);
        StringBuilder text = new StringBuilder();
        for (Map.Entry<Integer, List<ClubMarketRow>> entry : rowsBySeason(rows).entrySet()) {
            int substitutes = entry.getValue().stream()
                    .mapToInt(ClubMarketRow::substitutes)
                    .sum();
            double perClub = (double) substitutes / entry.getValue().size();
            String line = String.format(Locale.ROOT, SUBSTITUTE_LINE, entry.getKey(), substitutes, perClub);
            text.append(line);
        }
        return text.toString();
    }

    private ThresholdOutcome outcomeOf(ClubGroup group, List<ClubMarketRow> rows) {
        List<ClubSeasonFigures> accounts = rows.stream()
                .map(ClubMarketRow::accounts)
                .toList();
        GroupFigures measured = new GroupFigures(group, accounts);
        return new ThresholdOutcome(measured, thresholds);
    }

    private WealthFigures wealthOfSeason(int seasonNumber, List<ClubMarketRow> seasonRows) {
        List<ClubMarketRow> ordered = seasonRows.stream()
                .sorted(RICHEST_FIRST)
                .toList();
        int proportionalSize = ordered.size() * wealthGroupPercent / PERCENT;
        int groupSize = Math.max(MINIMUM_WEALTH_GROUP_SIZE, proportionalSize);
        int firstPoorest = ordered.size() - groupSize;
        List<ClubMarketRow> richest = ordered.subList(0, groupSize);
        List<ClubMarketRow> poorest = ordered.subList(firstPoorest, ordered.size());
        return new WealthFigures(seasonNumber, richest, poorest);
    }

    private Map<ClubGroup, List<ClubMarketRow>> rowsByGroup(List<ClubMarketRow> rows) {
        return rows.stream()
                .collect(Collectors.groupingBy(ClubMarketRow::group, TreeMap::new, Collectors.toList()));
    }

    private Map<Integer, List<ClubMarketRow>> rowsBySeason(List<ClubMarketRow> rows) {
        return rows.stream()
                .collect(Collectors.groupingBy(ClubMarketRow::seasonNumber, TreeMap::new, Collectors.toList()));
    }

    private String titled(String template, Object... arguments) {
        return String.format(Locale.ROOT, template, arguments);
    }
}

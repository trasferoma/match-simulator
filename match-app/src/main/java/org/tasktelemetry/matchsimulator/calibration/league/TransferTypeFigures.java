package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.market.TransferReason;

public record TransferTypeFigures(List<MarketFlow> flows) {

    private static final String LINE = "  %s: %.2f a stagione (da svincolati %.2f, da inserzioni %.2f; in stagione"
            + " %.2f, all'apertura %.2f)%n";
    private static final String BARGAIN_SHARE = "  quota di affari sugli acquisti: %.1f%%%n";
    private static final double PERCENT = 100.0;

    public TransferTypeFigures {
        Objects.requireNonNull(flows, "flows must not be null");
        flows = List.copyOf(flows);
    }

    public String render() {
        StringBuilder text = new StringBuilder();
        for (TransferReason reason : TransferReason.values()) {
            String line = renderReason(reason);
            text.append(line);
        }
        double bargainPercent = bargainShare() * PERCENT;
        String bargainLine = String.format(Locale.ROOT, BARGAIN_SHARE, bargainPercent);
        text.append(bargainLine);
        return text.toString();
    }

    public double bargainShare() {
        long all = count(MarketFlow::transfers, transfer -> true);
        long bargains = count(MarketFlow::transfers, this::isBargain);
        return all == 0 ? 0 : (double) bargains / all;
    }

    private String renderReason(TransferReason reason) {
        Predicate<Transfer> ofTheReason = transfer -> transfer.reason() == reason;
        Predicate<Transfer> freeAgentsOfTheReason = ofTheReason.and(this::isFromFreeAgent);
        long allCount = count(MarketFlow::transfers, ofTheReason);
        long freeAgentCount = count(MarketFlow::transfers, freeAgentsOfTheReason);
        long inSeasonCount = count(MarketFlow::inSeasonTransfers, ofTheReason);
        long openingCount = count(MarketFlow::openingTransfers, ofTheReason);
        double all = perSeedSeason(allCount);
        double fromFreeAgents = perSeedSeason(freeAgentCount);
        double fromListings = all - fromFreeAgents;
        double inSeason = perSeedSeason(inSeasonCount);
        double atOpening = perSeedSeason(openingCount);
        return String.format(Locale.ROOT, LINE, reason.name(), all, fromFreeAgents, fromListings, inSeason,
                atOpening);
    }

    private boolean isBargain(Transfer transfer) {
        TransferReason reason = transfer.reason();
        return reason == TransferReason.BARGAIN || reason == TransferReason.OUT_OF_TURN_BARGAIN;
    }

    private boolean isFromFreeAgent(Transfer transfer) {
        return transfer.sellerTeam().isEmpty();
    }

    private long count(Function<MarketFlow, List<Transfer>> source, Predicate<Transfer> selection) {
        return flows.stream()
                .flatMap(flow -> source.apply(flow).stream())
                .filter(selection)
                .count();
    }

    private double perSeedSeason(long total) {
        return (double) total / flows.size();
    }
}

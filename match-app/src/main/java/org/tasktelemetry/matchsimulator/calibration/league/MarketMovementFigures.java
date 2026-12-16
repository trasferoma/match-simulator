package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.ToIntFunction;

public record MarketMovementFigures(int seasonNumber, List<MarketFlow> flows) {

    private static final String LINE = "  stagione %d: a inizio %.1f svincolati e %.1f inserzioni; entrate: generati"
            + " %.1f, svincolati usciti dalle rose %.1f, nuove inserzioni %.1f; uscite dal mercato %.1f; acquisti"
            + " %.1f (in stagione %.1f, all'apertura %.1f); a fine stagione %.1f inserzioni aperte, anzianità"
            + " media %.1f giornate, massima %d; inizio della stagione dopo %.1f; entrate e uscite quadrano: %s%n";
    private static final String YES = "sì";
    private static final String NO = "NO";

    public MarketMovementFigures {
        Objects.requireNonNull(flows, "flows must not be null");
        flows = List.copyOf(flows);
    }

    public String render() {
        double startFreeAgents = meanOf(MarketFlow::startFreeAgents);
        double startListings = meanOf(MarketFlow::startListings);
        double generated = meanOf(MarketFlow::generated);
        double released = meanOf(MarketFlow::releasedEntered);
        double newListings = meanOf(MarketFlow::newListings);
        double exits = meanOf(MarketFlow::exits);
        double purchases = meanOf(MarketFlow::purchases);
        double inSeason = meanOf(flow -> flow.inSeasonTransfers().size());
        double opening = meanOf(flow -> flow.openingTransfers().size());
        double openListings = meanOf(MarketFlow::endListings);
        double nextStart = meanOf(MarketFlow::nextStartSize);
        List<Integer> ages = listingAges();
        double meanAge = ages.stream()
                .mapToInt(Integer::intValue)
                .average()
                .orElse(0);
        int maximumAge = ages.stream()
                .mapToInt(Integer::intValue)
                .max()
                .orElse(0);
        boolean isBalanced = flows.stream()
                .allMatch(MarketFlow::isBalanced);
        String balanced = isBalanced ? YES : NO;
        return String.format(Locale.ROOT, LINE, seasonNumber, startFreeAgents, startListings, generated,
                released, newListings, exits, purchases, inSeason, opening, openListings, meanAge, maximumAge,
                nextStart, balanced);
    }

    private List<Integer> listingAges() {
        return flows.stream()
                .flatMap(flow -> flow.openListingAges().stream())
                .toList();
    }

    private double meanOf(ToIntFunction<MarketFlow> value) {
        return flows.stream()
                .mapToInt(value)
                .average()
                .orElse(0);
    }
}

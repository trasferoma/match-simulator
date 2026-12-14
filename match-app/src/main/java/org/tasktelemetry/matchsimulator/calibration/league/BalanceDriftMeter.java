package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

public final class BalanceDriftMeter {

    private final int driftSeasons;

    public BalanceDriftMeter(int driftSeasons) {
        if (driftSeasons < 1) {
            throw new IllegalArgumentException("drift seasons must be at least 1, was " + driftSeasons);
        }
        this.driftSeasons = driftSeasons;
    }

    public Map<ClubGroup, DriftCount> measure(List<ClubSeasonFigures> figures) {
        Comparator<ClubSeasonFigures> bySeason = Comparator.comparingInt(ClubSeasonFigures::seasonNumber);
        Map<ChainKey, List<ClubSeasonFigures>> chains = figures.stream()
                .sorted(bySeason)
                .collect(Collectors.groupingBy(this::chainKeyOf, LinkedHashMap::new, Collectors.toList()));
        Map<ClubGroup, DriftCount> counts = new TreeMap<>();
        for (List<ClubSeasonFigures> chain : chains.values()) {
            addDriftOf(chain, counts);
        }
        return counts;
    }

    private void addDriftOf(List<ClubSeasonFigures> chain, Map<ClubGroup, DriftCount> counts) {
        int requiredSeasons = driftSeasons + 1;
        if (chain.size() < requiredSeasons) {
            return;
        }
        int firstRecent = chain.size() - requiredSeasons;
        List<ClubSeasonFigures> recent = chain.subList(firstRecent, chain.size());
        List<Integer> closingBalances = recent.stream()
                .map(ClubSeasonFigures::closingBalanceThousands)
                .toList();
        int lastBalance = closingBalances.getLast();
        ClubGroup lastGroup = recent.getLast().group();
        DriftCount noDrift = DriftCount.none();
        DriftCount previous = counts.getOrDefault(lastGroup, noDrift);
        boolean redDrift = isStrictlyFalling(closingBalances) && lastBalance < 0;
        boolean surplusGrowth = isStrictlyRising(closingBalances) && lastBalance > 0;
        int redDriftClubs = previous.redDriftClubs() + (redDrift ? 1 : 0);
        int surplusGrowthClubs = previous.surplusGrowthClubs() + (surplusGrowth ? 1 : 0);
        DriftCount updated = new DriftCount(redDriftClubs, surplusGrowthClubs);
        counts.put(lastGroup, updated);
    }

    private boolean isStrictlyRising(List<Integer> balances) {
        for (int index = 1; index < balances.size(); index++) {
            if (balances.get(index) <= balances.get(index - 1)) {
                return false;
            }
        }
        return true;
    }

    private boolean isStrictlyFalling(List<Integer> balances) {
        for (int index = 1; index < balances.size(); index++) {
            if (balances.get(index) >= balances.get(index - 1)) {
                return false;
            }
        }
        return true;
    }

    private ChainKey chainKeyOf(ClubSeasonFigures figures) {
        return new ChainKey(figures.seed(), figures.teamName());
    }

    private record ChainKey(long seed, String teamName) {
    }
}

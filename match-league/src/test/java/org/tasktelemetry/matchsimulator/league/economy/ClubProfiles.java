package org.tasktelemetry.matchsimulator.league.economy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.tasktelemetry.matchsimulator.league.model.TeamTier;

final class ClubProfiles {

    private ClubProfiles() {
    }

    static ClubFinanceProfile specification() {
        Map<TeamTier, ClubSize> sizeByTier = new LinkedHashMap<>();
        sizeByTier.put(TeamTier.STRONG, ClubSize.LARGE);
        sizeByTier.put(TeamTier.MEDIUM, ClubSize.MEDIUM);
        sizeByTier.put(TeamTier.WEAK, ClubSize.SMALL);
        Map<ClubSize, Integer> marginBySize = new LinkedHashMap<>();
        marginBySize.put(ClubSize.SMALL, 10);
        marginBySize.put(ClubSize.MEDIUM, 25);
        marginBySize.put(ClubSize.LARGE, 50);
        Map<ClubSize, Double> multiplierBySize = new LinkedHashMap<>();
        multiplierBySize.put(ClubSize.SMALL, 0.5);
        multiplierBySize.put(ClubSize.MEDIUM, 1.0);
        multiplierBySize.put(ClubSize.LARGE, 1.9);
        List<Integer> seriesShares = List.of(19000, 7500, 3700);
        return new ClubFinanceProfile(sizeByTier, marginBySize, seriesShares, List.of(multiplierBySize), 30, 25);
    }
}

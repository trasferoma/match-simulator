package org.tasktelemetry.matchsimulator.league.economy;

import java.util.List;

import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;

public final class SeriesLadder {

    private static final int TOP_RANK = 1;

    private final List<LeagueGroup> groups;
    private final List<String> divisions;

    private SeriesLadder(List<LeagueGroup> groups, List<String> divisions) {
        this.groups = groups;
        this.divisions = divisions;
    }

    public static SeriesLadder of(League league) {
        List<LeagueGroup> groups = league.groups();
        List<String> divisions = groups.stream()
                .map(LeagueGroup::division)
                .distinct()
                .toList();
        return new SeriesLadder(groups, divisions);
    }

    public LeagueGroup groupOf(String teamName) {
        return groups.stream()
                .filter(group -> group.teamNames().contains(teamName))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("unknown team: " + teamName));
    }

    int rankOf(LeagueGroup group) {
        String division = group.division();
        int index = divisions.indexOf(division);
        return index + 1;
    }

    public boolean isTopSeries(LeagueGroup group) {
        int rank = rankOf(group);
        return rank == TOP_RANK;
    }

    boolean hasPromotion(LeagueGroup group) {
        int rank = rankOf(group);
        return rank > TOP_RANK;
    }

    boolean hasRelegation(LeagueGroup group) {
        int rank = rankOf(group);
        int lowestRank = divisions.size();
        return rank < lowestRank;
    }
}

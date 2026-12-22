package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.tasktelemetry.matchsimulator.calibration.league.MoraleReport.StrengthThird;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.league.management.SquadStrengthMeter;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;

public record LeagueStrengthThirds(Map<String, StrengthThird> thirds, Set<String> groupStrongest) {

    private static final int THIRDS = 3;

    public static LeagueStrengthThirds of(League league, SquadStrengthMeter strengthMeter) {
        Map<String, StrengthThird> thirds = new LinkedHashMap<>();
        Set<String> groupStrongest = new LinkedHashSet<>();
        for (LeagueGroup group : league.groups()) {
            List<Squad> strongestFirst = squadsStrongestFirst(group, strengthMeter);
            Squad strongest = strongestFirst.get(0);
            groupStrongest.add(strongest.name());
            for (int index = 0; index < strongestFirst.size(); index++) {
                StrengthThird third = thirdAt(index, strongestFirst.size());
                Squad squad = strongestFirst.get(index);
                thirds.put(squad.name(), third);
            }
        }
        return new LeagueStrengthThirds(thirds, groupStrongest);
    }

    public String firstTeamIn(StrengthThird third) {
        return thirds.entrySet().stream()
                .filter(entry -> entry.getValue() == third)
                .map(Map.Entry::getKey)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("no team is in the " + third));
    }

    private static List<Squad> squadsStrongestFirst(LeagueGroup group, SquadStrengthMeter strengthMeter) {
        List<Squad> squads = group.teams().stream()
                .map(LeagueTeam::squad)
                .toList();
        return strengthMeter.strongestFirst(squads);
    }

    private static StrengthThird thirdAt(int index, int groupSize) {
        int thirdSize = Math.max(1, groupSize / THIRDS);
        if (index < thirdSize) {
            return StrengthThird.STRONGEST;
        }
        if (index >= groupSize - thirdSize) {
            return StrengthThird.WEAKEST;
        }
        return StrengthThird.MIDDLE;
    }
}

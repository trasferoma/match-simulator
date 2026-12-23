package org.tasktelemetry.matchsimulator.league.management;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;

public final class ExpectedPositionRanker {

    private final SquadStrengthMeter strengthMeter;

    public ExpectedPositionRanker(SquadStrengthMeter strengthMeter) {
        this.strengthMeter = Objects.requireNonNull(strengthMeter, "strength meter must not be null");
    }

    public static ExpectedPositionRanker standard() {
        SquadStrengthMeter strengthMeter = new SquadStrengthMeter();
        return new ExpectedPositionRanker(strengthMeter);
    }

    public int expectedPositionOf(League league, String teamName) {
        Objects.requireNonNull(league, "league must not be null");
        Objects.requireNonNull(teamName, "team name must not be null");
        LeagueGroup group = groupOf(league, teamName);
        List<Squad> squads = squadsOf(group);
        List<Squad> strongestFirst = sortStrongestFirst(squads);
        return positionIn(strongestFirst, teamName);
    }

    public ExpectedPositions expectedPositionsOf(League league) {
        Objects.requireNonNull(league, "league must not be null");
        Map<String, Integer> positionByTeam = new LinkedHashMap<>();
        for (LeagueGroup group : league.groups()) {
            for (String teamName : group.teamNames()) {
                int position = expectedPositionOf(league, teamName);
                positionByTeam.put(teamName, position);
            }
        }
        return new ExpectedPositions(positionByTeam);
    }

    private List<Squad> sortStrongestFirst(List<Squad> squads) {
        return strengthMeter.strongestFirst(squads);
    }

    private LeagueGroup groupOf(League league, String teamName) {
        return league.groups().stream()
                .filter(group -> group.teamNames().contains(teamName))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("unknown team: " + teamName));
    }

    private List<Squad> squadsOf(LeagueGroup group) {
        return group.teams().stream()
                .map(LeagueTeam::squad)
                .toList();
    }

    private int positionIn(List<Squad> strongestFirst, String teamName) {
        List<String> names = strongestFirst.stream()
                .map(Squad::name)
                .toList();
        return names.indexOf(teamName) + 1;
    }
}

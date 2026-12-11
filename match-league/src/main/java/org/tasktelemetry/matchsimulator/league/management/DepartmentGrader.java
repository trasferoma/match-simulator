package org.tasktelemetry.matchsimulator.league.management;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;

import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;

public final class DepartmentGrader {

    public static final int LOWEST_GRADE = 1;
    public static final int HIGHEST_GRADE = 10;
    private static final int UNIFORM_GRADE = 5;
    private static final double NEGLIGIBLE_SPREAD = 1e-9;

    private final StarRater starRater;

    public DepartmentGrader(StarRater starRater) {
        this.starRater = Objects.requireNonNull(starRater, "star rater must not be null");
    }

    public Map<Role, Integer> gradesOf(League league, String teamName) {
        Objects.requireNonNull(league, "league must not be null");
        Objects.requireNonNull(teamName, "team name must not be null");
        LeagueTeam team = league.teamNamed(teamName);
        List<LeagueTeam> divisionTeams = teamsOfDivisionOf(league, teamName);
        Map<Role, Integer> grades = new EnumMap<>(Role.class);
        for (Role role : Role.values()) {
            OptionalDouble teamAverage = averageStrengthOf(team, role);
            if (teamAverage.isPresent()) {
                List<Double> divisionAverages = averagesOf(divisionTeams, role);
                int grade = gradeOf(teamAverage.getAsDouble(), divisionAverages);
                grades.put(role, grade);
            }
        }
        return grades;
    }

    private List<LeagueTeam> teamsOfDivisionOf(League league, String teamName) {
        String division = divisionOf(league, teamName);
        return league.groups().stream()
                .filter(group -> group.division().equals(division))
                .flatMap(group -> group.teams().stream())
                .toList();
    }

    private String divisionOf(League league, String teamName) {
        return league.groups().stream()
                .filter(group -> group.teamNames().contains(teamName))
                .map(LeagueGroup::division)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("unknown team: " + teamName));
    }

    private List<Double> averagesOf(List<LeagueTeam> teams, Role role) {
        return teams.stream()
                .map(team -> averageStrengthOf(team, role))
                .filter(OptionalDouble::isPresent)
                .map(OptionalDouble::getAsDouble)
                .toList();
    }

    private OptionalDouble averageStrengthOf(LeagueTeam team, Role role) {
        List<Player> players = team.squad().players();
        return players.stream()
                .filter(player -> player.role() == role)
                .mapToDouble(starRater::ratingOf)
                .average();
    }

    private int gradeOf(double teamAverage, List<Double> divisionAverages) {
        double weakest = divisionAverages.stream()
                .mapToDouble(Double::doubleValue)
                .min()
                .orElseThrow();
        double strongest = divisionAverages.stream()
                .mapToDouble(Double::doubleValue)
                .max()
                .orElseThrow();
        double spread = strongest - weakest;
        if (spread < NEGLIGIBLE_SPREAD) {
            return UNIFORM_GRADE;
        }
        double position = (teamAverage - weakest) / spread;
        long steps = Math.round((HIGHEST_GRADE - LOWEST_GRADE) * position);
        return LOWEST_GRADE + (int) steps;
    }
}

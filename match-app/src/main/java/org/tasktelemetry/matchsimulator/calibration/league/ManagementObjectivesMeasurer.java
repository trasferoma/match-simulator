package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.management.CupObjective;
import org.tasktelemetry.matchsimulator.league.management.CupObjectiveRule;
import org.tasktelemetry.matchsimulator.league.management.SeasonObjective;
import org.tasktelemetry.matchsimulator.league.management.SeasonObjectiveRule;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.standings.Standings;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.standings.StandingsRow;

public final class ManagementObjectivesMeasurer {

    private final SeasonObjectiveRule seasonObjectiveRule;
    private final CupObjectiveRule cupObjectiveRule;
    private final StandingsCalculator standingsCalculator;

    public ManagementObjectivesMeasurer(SeasonObjectiveRule seasonObjectiveRule, CupObjectiveRule cupObjectiveRule,
            StandingsCalculator standingsCalculator) {
        this.seasonObjectiveRule = Objects.requireNonNull(seasonObjectiveRule,
                "season objective rule must not be null");
        this.cupObjectiveRule = Objects.requireNonNull(cupObjectiveRule, "cup objective rule must not be null");
        this.standingsCalculator = Objects.requireNonNull(standingsCalculator,
                "standings calculator must not be null");
    }

    public static ManagementObjectivesMeasurer standard() {
        SeasonObjectiveRule seasonObjectiveRule = SeasonObjectiveRule.standard();
        CupObjectiveRule cupObjectiveRule = CupObjectiveRule.standard();
        StandingsCalculator standingsCalculator = new StandingsCalculator();
        return new ManagementObjectivesMeasurer(seasonObjectiveRule, cupObjectiveRule, standingsCalculator);
    }

    public SeasonObjectivesOutcome outcomeOf(Season finished, String userTeam) {
        League league = finished.league();
        Cup cup = finished.cup();
        TeamObjectives objectives = objectivesOf(league, cup, userTeam);
        int finalPosition = finalPositionOf(finished, userTeam);
        int reachedCupTurn = reachedCupTurnOf(cup, userTeam);
        return new SeasonObjectivesOutcome(objectives, finalPosition, reachedCupTurn);
    }

    public List<GroupObjectives> objectivesOfEveryTeam(long seed, League league) {
        Season started = Season.started(league);
        Cup cup = started.cup();
        List<GroupObjectives> groups = new ArrayList<>();
        for (LeagueGroup group : league.groups()) {
            GroupObjectives objectives = objectivesOfGroup(seed, league, cup, group);
            groups.add(objectives);
        }
        return groups;
    }

    private GroupObjectives objectivesOfGroup(long seed, League league, Cup cup, LeagueGroup group) {
        List<TeamObjectives> teams = new ArrayList<>();
        for (String teamName : group.teamNames()) {
            TeamObjectives objectives = objectivesOf(league, cup, teamName);
            teams.add(objectives);
        }
        String groupId = group.groupId();
        return new GroupObjectives(seed, groupId, teams);
    }

    private TeamObjectives objectivesOf(League league, Cup cup, String teamName) {
        SeasonObjective standings = seasonObjectiveRule.objectiveOf(league, teamName);
        Optional<CupObjective> cupObjective = cupObjectiveRule.computedObjectiveOf(league, cup, teamName);
        CupObjective cupTarget = cupObjective.orElseThrow(
                () -> new IllegalStateException("the cup of a bench season is always scheduled"));
        return new TeamObjectives(teamName, standings, cupTarget);
    }

    private int finalPositionOf(Season season, String userTeam) {
        League league = season.league();
        LeagueGroup group = groupOf(league, userTeam);
        Standings standings = standingsCalculator.calculate(season, group);
        return standings.rows().stream()
                .filter(row -> row.teamName().equals(userTeam))
                .mapToInt(StandingsRow::position)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("unknown team: " + userTeam));
    }

    private LeagueGroup groupOf(League league, String teamName) {
        return league.groups().stream()
                .filter(group -> group.teamNames().contains(teamName))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("unknown team: " + teamName));
    }

    private int reachedCupTurnOf(Cup cup, String userTeam) {
        return cupObjectiveRule.reachedTurnOf(cup, userTeam)
                .orElseThrow(() -> new IllegalStateException("the cup of a finished bench season has no result for "
                        + userTeam));
    }
}

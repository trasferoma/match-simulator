package org.tasktelemetry.matchsimulator.league.transition;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.calendar.CalendarBuilder;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.seed.SeedMixer;

public final class NextSeasonStarter {

    private static final String NEXT_SEASON_STREAM = "next season";
    private static final String CALENDAR_STREAM = "calendar";

    private final MovementPlanner movementPlanner;
    private final CalendarBuilder calendarBuilder;

    public NextSeasonStarter(MovementPlanner movementPlanner, CalendarBuilder calendarBuilder) {
        this.movementPlanner = Objects.requireNonNull(movementPlanner, "movement planner must not be null");
        this.calendarBuilder = Objects.requireNonNull(calendarBuilder, "calendar builder must not be null");
    }

    public static NextSeasonStarter standard() {
        MovementPlanner movementPlanner = new MovementPlanner();
        CalendarBuilder calendarBuilder = new CalendarBuilder();
        return new NextSeasonStarter(movementPlanner, calendarBuilder);
    }

    public Season startNextSeason(Season finished) {
        Objects.requireNonNull(finished, "finished season must not be null");
        League previous = finished.league();
        NewGroupsPlan plan = movementPlanner.planGroups(finished);
        long seed = deriveSeed(previous.seed());
        List<LeagueGroup> groups = composeGroups(previous, plan, seed);
        League next = new League(seed, groups, previous.userTeamName());
        return Season.started(next);
    }

    private long deriveSeed(long previousSeed) {
        return streamSeed(previousSeed, NEXT_SEASON_STREAM);
    }

    private List<LeagueGroup> composeGroups(League previous, NewGroupsPlan plan, long seed) {
        List<LeagueGroup> groups = new ArrayList<>();
        for (LeagueGroup previousGroup : previous.groups()) {
            PlannedGroup planned = plan.groupOf(previousGroup.division());
            LeagueGroup group = composeGroup(previous, previousGroup, planned, seed);
            groups.add(group);
        }
        return groups;
    }

    private LeagueGroup composeGroup(League previous, LeagueGroup previousGroup, PlannedGroup planned, long seed) {
        List<LeagueTeam> teams = composeTeams(previous, planned);
        List<String> teamNames = planned.teams().stream()
                .map(PlannedTeam::teamName)
                .toList();
        SeasonCalendar calendar = buildCalendar(previousGroup, teamNames, seed);
        return new LeagueGroup(previousGroup.division(), previousGroup.index(), teams, calendar);
    }

    private List<LeagueTeam> composeTeams(League previous, PlannedGroup planned) {
        List<LeagueTeam> teams = new ArrayList<>();
        for (PlannedTeam plannedTeam : planned.teams()) {
            LeagueTeam previousTeam = previous.teamNamed(plannedTeam.teamName());
            LeagueTeam team = new LeagueTeam(previousTeam.squad(), plannedTeam.tier());
            teams.add(team);
        }
        return teams;
    }

    private SeasonCalendar buildCalendar(LeagueGroup group, List<String> teamNames, long seed) {
        String calendarStream = CALENDAR_STREAM + " " + group.groupId();
        long calendarSeed = streamSeed(seed, calendarStream);
        return calendarBuilder.build(teamNames, calendarSeed);
    }

    private static long streamSeed(long seed, String stream) {
        long streamId = SeedMixer.ofText(stream);
        return SeedMixer.mix(seed, streamId);
    }
}

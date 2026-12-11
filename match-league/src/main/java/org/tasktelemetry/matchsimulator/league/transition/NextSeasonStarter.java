package org.tasktelemetry.matchsimulator.league.transition;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.calendar.CalendarBuilder;
import org.tasktelemetry.matchsimulator.league.evolution.EvolutionProfile;
import org.tasktelemetry.matchsimulator.league.evolution.PlayerEvolver;
import org.tasktelemetry.matchsimulator.league.evolution.RetirementRule;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolution;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolver;
import org.tasktelemetry.matchsimulator.league.evolution.SeasonEvolution;
import org.tasktelemetry.matchsimulator.league.generation.ReplacementPlayerGenerator;
import org.tasktelemetry.matchsimulator.league.history.SeasonHistory;
import org.tasktelemetry.matchsimulator.league.history.SeasonRecord;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.seed.SeedMixer;

public final class NextSeasonStarter {

    private static final String NEXT_SEASON_STREAM = "next season";
    private static final String CALENDAR_STREAM = "calendar";

    private final ManagementProfile managementProfile = ManagementProfile.defaults();
    private final MovementPlanner movementPlanner;
    private final CalendarBuilder calendarBuilder;
    private final RosterEvolver rosterEvolver;
    private final SeasonArchiver seasonArchiver;

    public NextSeasonStarter(
            MovementPlanner movementPlanner, CalendarBuilder calendarBuilder, RosterEvolver rosterEvolver) {
        this(movementPlanner, calendarBuilder, rosterEvolver, SeasonArchiver.standard());
    }

    public NextSeasonStarter(MovementPlanner movementPlanner, CalendarBuilder calendarBuilder,
            RosterEvolver rosterEvolver, SeasonArchiver seasonArchiver) {
        this.movementPlanner = Objects.requireNonNull(movementPlanner, "movement planner must not be null");
        this.calendarBuilder = Objects.requireNonNull(calendarBuilder, "calendar builder must not be null");
        this.rosterEvolver = Objects.requireNonNull(rosterEvolver, "roster evolver must not be null");
        this.seasonArchiver = Objects.requireNonNull(seasonArchiver, "season archiver must not be null");
    }

    public static NextSeasonStarter standard() {
        MovementPlanner movementPlanner = new MovementPlanner();
        CalendarBuilder calendarBuilder = new CalendarBuilder();
        RosterEvolver rosterEvolver = standardRosterEvolver();
        return new NextSeasonStarter(movementPlanner, calendarBuilder, rosterEvolver);
    }

    private static RosterEvolver standardRosterEvolver() {
        EvolutionProfile profile = EvolutionProfile.defaults();
        PlayerEvolver playerEvolver = new PlayerEvolver(profile);
        RetirementRule retirementRule = new RetirementRule(profile);
        ReplacementPlayerGenerator replacementGenerator = ReplacementPlayerGenerator.standard();
        return new RosterEvolver(playerEvolver, retirementRule, replacementGenerator, profile);
    }

    public Season startNextSeason(Season finished) {
        SeasonEvolution evolution = startNextSeasonWithEvolution(finished);
        return evolution.season();
    }

    public SeasonEvolution startNextSeasonWithEvolution(Season finished) {
        Objects.requireNonNull(finished, "finished season must not be null");
        League previous = finished.league();
        NewGroupsPlan plan = movementPlanner.planGroups(finished);
        long seed = deriveSeed(previous.seed());
        Map<String, RosterEvolution> rosters = evolveRosters(previous, finished.ratings(), seed);
        List<LeagueGroup> groups = composeGroups(previous, plan, rosters, seed);
        League next = new League(seed, groups, previous.userTeamName());
        int nextSeasonNumber = finished.seasonNumber() + 1;
        ManagementApproval carriedApproval = finished.managementApproval().carriedToNextSeason(managementProfile);
        SeasonHistory history = historyWithTheFinishedSeason(finished);
        Season season = Season.started(next, nextSeasonNumber, carriedApproval, history);
        return evolutionOf(season, previous, rosters);
    }

    private SeasonHistory historyWithTheFinishedSeason(Season finished) {
        SeasonRecord finishedRecord = seasonArchiver.archive(finished);
        return finished.history().with(finishedRecord);
    }

    private Map<String, RosterEvolution> evolveRosters(League previous, RatingLedger ledger, long seed) {
        Map<String, RosterEvolution> rosters = new LinkedHashMap<>();
        for (LeagueGroup group : previous.groups()) {
            for (LeagueTeam team : group.teams()) {
                RosterEvolution roster = rosterEvolver.evolve(team.squad(), ledger, seed);
                rosters.put(team.name(), roster);
            }
        }
        return rosters;
    }

    private SeasonEvolution evolutionOf(Season season, League previous, Map<String, RosterEvolution> rosters) {
        Optional<String> userTeamName = previous.userTeam();
        if (userTeamName.isEmpty()) {
            return new SeasonEvolution(season);
        }
        String userTeam = userTeamName.get();
        RosterEvolution userRoster = rosters.get(userTeam);
        return new SeasonEvolution(season, userRoster);
    }

    private long deriveSeed(long previousSeed) {
        return streamSeed(previousSeed, NEXT_SEASON_STREAM);
    }

    private List<LeagueGroup> composeGroups(
            League previous, NewGroupsPlan plan, Map<String, RosterEvolution> rosters, long seed) {
        List<LeagueGroup> groups = new ArrayList<>();
        for (LeagueGroup previousGroup : previous.groups()) {
            PlannedGroup planned = plan.groupOf(previousGroup.division());
            LeagueGroup group = composeGroup(previousGroup, planned, rosters, seed);
            groups.add(group);
        }
        return groups;
    }

    private LeagueGroup composeGroup(
            LeagueGroup previousGroup, PlannedGroup planned, Map<String, RosterEvolution> rosters, long seed) {
        List<LeagueTeam> teams = composeTeams(planned, rosters);
        List<String> teamNames = planned.teams().stream()
                .map(PlannedTeam::teamName)
                .toList();
        SeasonCalendar calendar = buildCalendar(previousGroup, teamNames, seed);
        return new LeagueGroup(previousGroup.division(), previousGroup.index(), teams, calendar);
    }

    private List<LeagueTeam> composeTeams(PlannedGroup planned, Map<String, RosterEvolution> rosters) {
        List<LeagueTeam> teams = new ArrayList<>();
        for (PlannedTeam plannedTeam : planned.teams()) {
            String teamName = plannedTeam.teamName();
            RosterEvolution roster = rosters.get(teamName);
            LeagueTeam team = new LeagueTeam(roster.squad(), plannedTeam.tier());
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

package org.tasktelemetry.matchsimulator.league.transition;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.tasktelemetry.matchsimulator.league.calendar.CalendarBuilder;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.AttachmentBook;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.AttachmentMeter;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.NegotiationProfile;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.SeasonNegotiations;
import org.tasktelemetry.matchsimulator.league.evolution.EvolutionProfile;
import org.tasktelemetry.matchsimulator.league.evolution.PlayerEvolver;
import org.tasktelemetry.matchsimulator.league.evolution.RetirementRule;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolution;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolver;
import org.tasktelemetry.matchsimulator.league.evolution.SeasonEvolution;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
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
import org.tasktelemetry.matchsimulator.league.presentation.StarScaleDeriver;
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
    private final SeasonEconomyTransition economyTransition;
    private final AttachmentMeter attachmentMeter;

    public NextSeasonStarter(
            MovementPlanner movementPlanner, CalendarBuilder calendarBuilder, RosterEvolver rosterEvolver) {
        this(movementPlanner, calendarBuilder, rosterEvolver, SeasonArchiver.standard());
    }

    public NextSeasonStarter(MovementPlanner movementPlanner, CalendarBuilder calendarBuilder,
            RosterEvolver rosterEvolver, SeasonArchiver seasonArchiver) {
        this(movementPlanner, calendarBuilder, rosterEvolver, seasonArchiver, SeasonEconomyTransition.standard());
    }

    public NextSeasonStarter(MovementPlanner movementPlanner, CalendarBuilder calendarBuilder,
            RosterEvolver rosterEvolver, SeasonArchiver seasonArchiver, SeasonEconomyTransition economyTransition) {
        this(movementPlanner, calendarBuilder, rosterEvolver, seasonArchiver, economyTransition,
                standardAttachmentMeter());
    }

    public NextSeasonStarter(MovementPlanner movementPlanner, CalendarBuilder calendarBuilder,
            RosterEvolver rosterEvolver, SeasonArchiver seasonArchiver, SeasonEconomyTransition economyTransition,
            AttachmentMeter attachmentMeter) {
        this.movementPlanner = Objects.requireNonNull(movementPlanner, "movement planner must not be null");
        this.calendarBuilder = Objects.requireNonNull(calendarBuilder, "calendar builder must not be null");
        this.rosterEvolver = Objects.requireNonNull(rosterEvolver, "roster evolver must not be null");
        this.seasonArchiver = Objects.requireNonNull(seasonArchiver, "season archiver must not be null");
        this.economyTransition = Objects.requireNonNull(economyTransition, "economy transition must not be null");
        this.attachmentMeter = Objects.requireNonNull(attachmentMeter, "attachment meter must not be null");
    }

    public static NextSeasonStarter standard() {
        MovementPlanner movementPlanner = new MovementPlanner();
        CalendarBuilder calendarBuilder = new CalendarBuilder();
        RosterEvolver rosterEvolver = standardRosterEvolver();
        return new NextSeasonStarter(movementPlanner, calendarBuilder, rosterEvolver);
    }

    public static NextSeasonStarter standard(AttachmentMeter attachmentMeter) {
        MovementPlanner movementPlanner = new MovementPlanner();
        CalendarBuilder calendarBuilder = new CalendarBuilder();
        RosterEvolver rosterEvolver = standardRosterEvolver();
        SeasonArchiver seasonArchiver = SeasonArchiver.standard();
        SeasonEconomyTransition economyTransition = SeasonEconomyTransition.standard();
        return new NextSeasonStarter(movementPlanner, calendarBuilder, rosterEvolver, seasonArchiver,
                economyTransition, attachmentMeter);
    }

    private static AttachmentMeter standardAttachmentMeter() {
        EconomyProfile economyProfile = EconomyProfile.defaults();
        NegotiationProfile negotiationProfile = NegotiationProfile.defaults();
        StarScaleDeriver scaleDeriver = StarScaleDeriver.standard();
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        StarScale scale = scaleDeriver.derive(leagueProfile);
        PlayerValuer valuer = PlayerValuer.of(economyProfile.value(), scale);
        return AttachmentMeter.of(negotiationProfile.attachment(), valuer);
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
        Map<String, Integer> nextSeriesRankByTeam = nextSeriesRankByTeam(previous, plan);
        EvolvedRosters evolved = evolveRosters(finished, nextSeriesRankByTeam, seed);
        Map<String, RosterEvolution> rosters = evolved.rosters();
        List<LeagueGroup> groups = composeGroups(previous, plan, rosters, seed);
        League next = new League(seed, groups, previous.userTeamName());
        int nextSeasonNumber = finished.seasonNumber() + 1;
        ManagementApproval carriedApproval = finished.managementApproval().carriedToNextSeason(managementProfile);
        SeasonHistory history = historyWithTheFinishedSeason(finished);
        Season season = Season.started(next, nextSeasonNumber, carriedApproval, history);
        recordEconomyOfTheNextSeason(season, finished, evolved, nextSeriesRankByTeam, seed);
        recordAttachmentsOfTheNextSeason(season, finished, evolved);
        return evolutionOf(season, previous, rosters);
    }

    private void recordEconomyOfTheNextSeason(Season season, Season finished, EvolvedRosters evolved,
            Map<String, Integer> nextSeriesRankByTeam, long seed) {
        if (!finished.economy().isOpen()) {
            return;
        }
        LeagueEconomy economy = economyTransition.economyOfTheNextSeason(finished, evolved.economyWithRenewals(),
                evolved.rosters(), nextSeriesRankByTeam, seed);
        season.recordEconomy(economy);
    }

    private void recordAttachmentsOfTheNextSeason(Season season, Season finished, EvolvedRosters evolved) {
        Optional<String> userTeamName = finished.league().userTeam();
        if (!finished.economy().isOpen() || userTeamName.isEmpty()) {
            return;
        }
        String userTeam = userTeamName.get();
        RosterEvolution userEvolution = evolved.rosters().get(userTeam);
        List<Player> userRoster = userEvolution.squad().players();
        ContractBook nextContracts = season.economy().contracts();
        int closedRounds = finished.closedRoundCount();
        AttachmentBook attachments = attachmentMeter.measure(finished.ratings(), finished.missedRounds(),
                closedRounds, userTeam, userRoster, nextContracts);
        SeasonNegotiations negotiations = SeasonNegotiations.none().withAttachments(attachments);
        season.recordNegotiations(negotiations);
    }

    private Map<String, Integer> nextSeriesRankByTeam(League previous, NewGroupsPlan plan) {
        List<String> divisions = previous.groups().stream()
                .map(LeagueGroup::division)
                .distinct()
                .toList();
        Map<String, Integer> seriesRankByTeam = new LinkedHashMap<>();
        for (PlannedGroup planned : plan.groups()) {
            int seriesRank = divisions.indexOf(planned.division()) + 1;
            for (PlannedTeam team : planned.teams()) {
                seriesRankByTeam.put(team.teamName(), seriesRank);
            }
        }
        return seriesRankByTeam;
    }

    private SeasonHistory historyWithTheFinishedSeason(Season finished) {
        SeasonRecord finishedRecord = seasonArchiver.archive(finished);
        return finished.history().with(finishedRecord);
    }

    private EvolvedRosters evolveRosters(Season finished, Map<String, Integer> nextSeriesRankByTeam, long seed) {
        RatingLedger ledger = finished.ratings();
        LeagueEconomy economy = finished.economy();
        Map<String, RosterEvolution> rosters = new LinkedHashMap<>();
        for (LeagueGroup group : finished.league().groups()) {
            for (LeagueTeam team : group.teams()) {
                String teamName = team.name();
                Set<String> retiredNames = rosterEvolver.retirementsOf(team.squad(), ledger, seed);
                int nextSeriesRank = nextSeriesRankByTeam.get(teamName);
                economy = economyTransition.renewedByTheComputer(economy, finished, teamName, nextSeriesRank,
                        retiredNames);
                Set<String> releasedNames = economyTransition.releasedNamesOf(economy, teamName, retiredNames);
                RosterEvolution roster = rosterEvolver.evolve(team.squad(), ledger, seed, retiredNames,
                        releasedNames);
                rosters.put(teamName, roster);
            }
        }
        return new EvolvedRosters(rosters, economy);
    }

    private record EvolvedRosters(Map<String, RosterEvolution> rosters, LeagueEconomy economyWithRenewals) {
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

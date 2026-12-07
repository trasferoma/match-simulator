package org.tasktelemetry.matchsimulator.league.generation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.league.calendar.CalendarBuilder;
import org.tasktelemetry.matchsimulator.league.generation.TalentProfile.TalentRule;
import org.tasktelemetry.matchsimulator.league.generation.names.NameCatalog;
import org.tasktelemetry.matchsimulator.league.generation.names.NameCatalogReader;
import org.tasktelemetry.matchsimulator.league.generation.names.NameSelector;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.seed.SeedMixer;

public final class LeagueFactory {

    public static final long BUNDLED_SEED = 20261206L;

    private static final String NAMES_STREAM = "names";
    private static final String SQUADS_STREAM = "squads";
    private static final String CALENDAR_STREAM = "calendar";

    private final NameCatalog catalog;
    private final RoleProfiles roleProfiles;
    private final CalendarBuilder calendarBuilder;

    public LeagueFactory(NameCatalog catalog, RoleProfiles roleProfiles, CalendarBuilder calendarBuilder) {
        this.catalog = Objects.requireNonNull(catalog, "name catalog must not be null");
        this.roleProfiles = Objects.requireNonNull(roleProfiles, "role profiles must not be null");
        this.calendarBuilder = Objects.requireNonNull(calendarBuilder, "calendar builder must not be null");
    }

    public static LeagueFactory standard() {
        NameCatalog catalog = NameCatalogReader.standard().read();
        RoleProfiles roleProfiles = RoleProfiles.defaults();
        CalendarBuilder calendarBuilder = new CalendarBuilder();
        return new LeagueFactory(catalog, roleProfiles, calendarBuilder);
    }

    public League create(LeagueProfile profile, long seed) {
        Objects.requireNonNull(profile, "profile must not be null");
        Generation generation = startGeneration(profile, seed);
        return generation.generate();
    }

    public League generated(long seed) {
        LeagueProfile profile = LeagueProfile.defaults();
        return create(profile, seed);
    }

    public League bundled() {
        return generated(BUNDLED_SEED);
    }

    private Generation startGeneration(LeagueProfile profile, long seed) {
        long namesSeed = streamSeed(seed, NAMES_STREAM);
        MatchRandom namesRandom = new MatchRandom(namesSeed);
        NameSelector names = new NameSelector(catalog, namesRandom);
        long squadsSeed = streamSeed(seed, SQUADS_STREAM);
        MatchRandom squadsRandom = new MatchRandom(squadsSeed);
        SquadGenerator squadGenerator = new SquadGenerator(
                profile.individualVariation(), roleProfiles, profile.ageProfile(), profile.talents());
        return new Generation(profile, seed, names, squadsRandom, squadGenerator);
    }

    private static long streamSeed(long seed, String stream) {
        long streamId = SeedMixer.ofText(stream);
        return SeedMixer.mix(seed, streamId);
    }

    private final class Generation {

        private final LeagueProfile profile;
        private final long seed;
        private final NameSelector names;
        private final MatchRandom squadsRandom;
        private final SquadGenerator squadGenerator;

        private Generation(
                LeagueProfile profile,
                long seed,
                NameSelector names,
                MatchRandom squadsRandom,
                SquadGenerator squadGenerator) {
            this.profile = profile;
            this.seed = seed;
            this.names = names;
            this.squadsRandom = squadsRandom;
            this.squadGenerator = squadGenerator;
        }

        private League generate() {
            List<LeagueGroup> groups = new ArrayList<>();
            for (DivisionProfile division : profile.divisions()) {
                List<LeagueGroup> divisionGroups = generateDivision(division);
                groups.addAll(divisionGroups);
            }
            return new League(seed, groups, null);
        }

        private List<LeagueGroup> generateDivision(DivisionProfile division) {
            List<LeagueGroup> groups = new ArrayList<>();
            for (int index = 1; index <= division.groupCount(); index++) {
                LeagueGroup group = generateGroup(division, index);
                groups.add(group);
            }
            return groups;
        }

        private LeagueGroup generateGroup(DivisionProfile division, int index) {
            List<LeagueTeam> teams = generateTeams(division);
            SeasonCalendar calendar = buildCalendar(division, index, teams);
            return new LeagueGroup(division.code(), index, teams, calendar);
        }

        private List<LeagueTeam> generateTeams(DivisionProfile division) {
            List<LeagueTeam> teams = new ArrayList<>();
            for (TierBand band : division.bands()) {
                for (int teamIndex = 0; teamIndex < band.count(); teamIndex++) {
                    LeagueTeam team = generateTeam(division, band, teamIndex);
                    teams.add(team);
                }
            }
            return teams;
        }

        private LeagueTeam generateTeam(DivisionProfile division, TierBand band, int teamIndex) {
            String teamName = names.nextTeamName();
            String coachName = names.nextCoachName();
            List<String> playerNames = names.nextPlayerNames(SquadGenerator.ROSTER_SIZE);
            int coachReading = squadsRandom.nextIntInclusive(
                    profile.minimumCoachReading(), profile.maximumCoachReading());
            int strength = division.strengthOf(band, teamIndex);
            TalentRule talentRule = profile.talents().ruleOf(band.tier());
            SquadSpecification specification = new SquadSpecification(
                    teamName, coachName, coachReading, playerNames, strength, talentRule);
            Squad squad = squadGenerator.generate(specification, squadsRandom);
            return new LeagueTeam(squad, band.tier());
        }

        private SeasonCalendar buildCalendar(DivisionProfile division, int index, List<LeagueTeam> teams) {
            List<String> teamNames = teams.stream()
                    .map(LeagueTeam::name)
                    .toList();
            String calendarStream = CALENDAR_STREAM + " " + division.code() + "-" + index;
            long calendarSeed = streamSeed(seed, calendarStream);
            return calendarBuilder.build(teamNames, calendarSeed);
        }
    }
}

package org.tasktelemetry.matchsimulator.league.save;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Supplier;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.ClosedRoundEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.FixtureEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.GroupEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.ResultEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.TeamEntry;
import org.tasktelemetry.matchsimulator.teamfile.InvalidTeamFileException;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileReader;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileWriter;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class SeasonDocumentMapper {

    private static final String SEED_FIELD = "seed";
    private static final String GROUPS_FIELD = "groups";
    private static final String CLOSED_ROUNDS_FIELD = "closedRounds";
    private static final String LEAGUE_LOCATION = "league";

    private final TeamFileWriter squadWriter;
    private final TeamFileReader squadReader;
    private final SaveFileErrors errors;
    private final JsonMapper mapper = JsonMapper.builder().build();

    SeasonDocumentMapper(TeamFileWriter squadWriter, TeamFileReader squadReader, SaveFileErrors errors) {
        this.squadWriter = squadWriter;
        this.squadReader = squadReader;
        this.errors = errors;
    }

    static SeasonDocumentMapper italian() {
        TeamFileWriter squadWriter = TeamFileWriter.italian();
        TeamFileReader squadReader = TeamFileReader.italian();
        SaveFileErrors errors = SaveFileErrors.italian();
        return new SeasonDocumentMapper(squadWriter, squadReader, errors);
    }

    SeasonDocument toDocument(Season season) {
        League league = season.league();
        List<GroupEntry> groups = toGroupEntries(league.groups());
        List<List<MatchResult>> closedResults = season.closedResults();
        List<ClosedRoundEntry> closedRounds = toClosedRoundEntries(closedResults);
        return new SeasonDocument(SeasonDocument.FORMAT_VERSION, league.seed(), league.userTeamName(), groups,
                closedRounds);
    }

    Season toSeason(SeasonDocument document) {
        Long seed = requirePresent(document.seed(), SEED_FIELD);
        List<GroupEntry> groupEntries = requirePresent(document.groups(), GROUPS_FIELD);
        List<LeagueGroup> groups = translateEach(groupEntries, GROUPS_FIELD, this::toGroup);
        League league = createLeague(seed, groups, document.userTeam());
        List<ClosedRoundEntry> roundEntries = requirePresent(document.closedRounds(), CLOSED_ROUNDS_FIELD);
        List<List<MatchResult>> closedRounds = toClosedRounds(roundEntries);
        return createSeason(league, closedRounds);
    }

    private List<GroupEntry> toGroupEntries(List<LeagueGroup> groups) {
        return groups.stream()
                .map(this::toGroupEntry)
                .toList();
    }

    private GroupEntry toGroupEntry(LeagueGroup group) {
        List<TeamEntry> teams = toTeamEntries(group.teams());
        List<List<FixtureEntry>> calendar = toCalendarEntries(group.calendar());
        return new GroupEntry(group.division(), group.index(), teams, calendar);
    }

    private List<TeamEntry> toTeamEntries(List<LeagueTeam> teams) {
        return teams.stream()
                .map(this::toTeamEntry)
                .toList();
    }

    private TeamEntry toTeamEntry(LeagueTeam team) {
        String squadText = squadWriter.toText(team.squad());
        JsonNode squad = mapper.readTree(squadText);
        return new TeamEntry(team.tier(), squad);
    }

    private List<List<FixtureEntry>> toCalendarEntries(SeasonCalendar calendar) {
        return calendar.rounds().stream()
                .map(this::toFixtureEntries)
                .toList();
    }

    private List<FixtureEntry> toFixtureEntries(List<Fixture> round) {
        return round.stream()
                .map(this::toFixtureEntry)
                .toList();
    }

    private FixtureEntry toFixtureEntry(Fixture fixture) {
        return new FixtureEntry(fixture.home(), fixture.away());
    }

    private List<ClosedRoundEntry> toClosedRoundEntries(List<List<MatchResult>> closedRounds) {
        List<ClosedRoundEntry> entries = new ArrayList<>();
        for (int index = 0; index < closedRounds.size(); index++) {
            int round = index + 1;
            List<MatchResult> results = closedRounds.get(index);
            ClosedRoundEntry entry = toClosedRoundEntry(round, results);
            entries.add(entry);
        }
        return entries;
    }

    private ClosedRoundEntry toClosedRoundEntry(int round, List<MatchResult> results) {
        List<ResultEntry> resultEntries = results.stream()
                .map(this::toResultEntry)
                .toList();
        return new ClosedRoundEntry(round, resultEntries);
    }

    private ResultEntry toResultEntry(MatchResult result) {
        return new ResultEntry(result.home(), result.away(), result.homeGoals(), result.awayGoals());
    }

    private LeagueGroup toGroup(GroupEntry entry, String field) {
        String divisionField = field + ".division";
        String division = requirePresent(entry.division(), divisionField);
        String indexField = field + ".index";
        Integer index = requirePresent(entry.index(), indexField);
        String teamsField = field + ".teams";
        List<TeamEntry> teamEntries = requirePresent(entry.teams(), teamsField);
        List<LeagueTeam> teams = translateEach(teamEntries, teamsField, this::toTeam);
        String calendarField = field + ".calendar";
        List<List<FixtureEntry>> roundEntries = requirePresent(entry.calendar(), calendarField);
        SeasonCalendar calendar = toCalendar(roundEntries, calendarField);
        return construct(field, () -> new LeagueGroup(division, index, teams, calendar));
    }

    private LeagueTeam toTeam(TeamEntry entry, String field) {
        String tierField = field + ".tier";
        TeamTier tier = requirePresent(entry.tier(), tierField);
        String squadField = field + ".squad";
        Squad squad = toSquad(entry.squad(), squadField);
        return new LeagueTeam(squad, tier);
    }

    private Squad toSquad(JsonNode node, String field) {
        if (node == null || node.isNull()) {
            throw errors.missingField(field);
        }
        String squadText = mapper.writeValueAsString(node);
        try {
            return squadReader.readText(squadText, field);
        } catch (InvalidTeamFileException exception) {
            throw errors.invalidSquad(exception);
        }
    }

    private SeasonCalendar toCalendar(List<List<FixtureEntry>> roundEntries, String field) {
        List<List<Fixture>> rounds = translateEach(roundEntries, field, this::toRound);
        return new SeasonCalendar(rounds);
    }

    private List<Fixture> toRound(List<FixtureEntry> fixtureEntries, String field) {
        return translateEach(fixtureEntries, field, this::toFixture);
    }

    private Fixture toFixture(FixtureEntry entry, String field) {
        String homeField = field + ".home";
        String home = requirePresent(entry.home(), homeField);
        String awayField = field + ".away";
        String away = requirePresent(entry.away(), awayField);
        return construct(field, () -> new Fixture(home, away));
    }

    private List<List<MatchResult>> toClosedRounds(List<ClosedRoundEntry> entries) {
        List<List<MatchResult>> closedRounds = new ArrayList<>();
        for (int index = 0; index < entries.size(); index++) {
            String field = CLOSED_ROUNDS_FIELD + "[" + index + "]";
            ClosedRoundEntry listed = entries.get(index);
            ClosedRoundEntry entry = requirePresent(listed, field);
            List<MatchResult> results = toClosedRound(entry, index + 1, field);
            closedRounds.add(results);
        }
        return closedRounds;
    }

    private List<MatchResult> toClosedRound(ClosedRoundEntry entry, int expectedRound, String field) {
        String roundField = field + ".round";
        Integer round = requirePresent(entry.round(), roundField);
        requireExpectedRound(round, expectedRound, roundField);
        String resultsField = field + ".results";
        List<ResultEntry> resultEntries = requirePresent(entry.results(), resultsField);
        return translateEach(resultEntries, resultsField,
                (resultEntry, resultField) -> toResult(expectedRound, resultEntry, resultField));
    }

    private void requireExpectedRound(int round, int expectedRound, String field) {
        if (round != expectedRound) {
            String detail = "round " + round + " found where round " + expectedRound
                    + " was expected, closed rounds must be consecutive from 1";
            throw errors.inconsistent(field, detail);
        }
    }

    private MatchResult toResult(int round, ResultEntry entry, String field) {
        String homeField = field + ".home";
        String home = requirePresent(entry.home(), homeField);
        String awayField = field + ".away";
        String away = requirePresent(entry.away(), awayField);
        String homeGoalsField = field + ".homeGoals";
        Integer homeGoals = requirePresent(entry.homeGoals(), homeGoalsField);
        String awayGoalsField = field + ".awayGoals";
        Integer awayGoals = requirePresent(entry.awayGoals(), awayGoalsField);
        return construct(field, () -> new MatchResult(round, home, away, homeGoals, awayGoals));
    }

    private League createLeague(long seed, List<LeagueGroup> groups, String userTeam) {
        return construct(LEAGUE_LOCATION, () -> new League(seed, groups, userTeam));
    }

    private Season createSeason(League league, List<List<MatchResult>> closedRounds) {
        return construct(CLOSED_ROUNDS_FIELD, () -> new Season(league, closedRounds));
    }

    private <E, T> List<T> translateEach(List<E> entries, String listField, BiFunction<E, String, T> translation) {
        List<T> translated = new ArrayList<>();
        for (int index = 0; index < entries.size(); index++) {
            String field = listField + "[" + index + "]";
            E listed = entries.get(index);
            E entry = requirePresent(listed, field);
            T element = translation.apply(entry, field);
            translated.add(element);
        }
        return translated;
    }

    private <T> T construct(String location, Supplier<T> construction) {
        try {
            return construction.get();
        } catch (IllegalArgumentException | IllegalStateException exception) {
            throw errors.inconsistent(location, exception);
        }
    }

    private <T> T requirePresent(T value, String field) {
        if (value == null) {
            throw errors.missingField(field);
        }
        return value;
    }
}

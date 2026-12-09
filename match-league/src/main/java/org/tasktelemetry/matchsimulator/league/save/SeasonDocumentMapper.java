package org.tasktelemetry.matchsimulator.league.save;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Supplier;

import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.availability.Absence;
import org.tasktelemetry.matchsimulator.league.availability.AbsenceCause;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.AbsenceEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.ClosedRoundEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.FixtureEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.GroupEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.LetterEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.LineupEntry;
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
    private static final String ABSENCES_FIELD = "absences";
    private static final String USER_LINEUP_FIELD = "userLineup";
    private static final String LEAGUE_LOCATION = "league";

    private final TeamFileWriter squadWriter;
    private final TeamFileReader squadReader;
    private final SaveFileErrors errors;
    private final JsonMapper mapper = JsonMapper.builder().build();
    private final CoachConfig coachConfig = CoachConfig.defaults();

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
        List<AbsenceEntry> absences = toAbsenceEntries(season.absences());
        Optional<LineupEntry> userLineup = toLineupEntry(season);
        LineupEntry rememberedLineup = userLineup.orElse(null);
        return new SeasonDocument(SeasonDocument.FORMAT_VERSION, league.seed(), league.userTeamName(), groups,
                closedRounds, absences, rememberedLineup);
    }

    Season toSeason(SeasonDocument document) {
        Long seed = requirePresent(document.seed(), SEED_FIELD);
        List<GroupEntry> groupEntries = requirePresent(document.groups(), GROUPS_FIELD);
        List<LeagueGroup> groups = translateEach(groupEntries, GROUPS_FIELD, this::toGroup);
        League league = createLeague(seed, groups, document.userTeam());
        List<ClosedRoundEntry> roundEntries = requirePresent(document.closedRounds(), CLOSED_ROUNDS_FIELD);
        List<List<MatchResult>> closedRounds = toClosedRounds(roundEntries);
        Season closedSeason = createSeason(league, closedRounds);
        Absences absences = toAbsences(document);
        Optional<LineupDraft> userLineup = toUserLineup(document, league);
        if (userLineup.isPresent()) {
            return createSeasonWithLineup(league, closedRounds, absences, userLineup.get());
        }
        if (absences.entries().isEmpty()) {
            return closedSeason;
        }
        return createSeasonWithAbsences(league, closedRounds, absences);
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

    private List<AbsenceEntry> toAbsenceEntries(Absences absences) {
        return absences.entries().stream()
                .map(this::toAbsenceEntry)
                .toList();
    }

    private AbsenceEntry toAbsenceEntry(Absences.Entry entry) {
        Absence absence = entry.absence();
        String cause = absence.cause().name();
        return new AbsenceEntry(entry.teamName(), entry.playerName(), cause, absence.returnRound());
    }

    private Optional<LineupEntry> toLineupEntry(Season season) {
        Optional<LineupDraft> remembered = season.userLineup();
        if (remembered.isEmpty()) {
            return Optional.empty();
        }
        LineupDraft draft = remembered.get();
        String formation = writableFormationLabel(draft.formation());
        List<Player> roster = userRosterOf(season.league());
        List<LetterEntry> letters = toLetterEntries(draft, roster);
        LineupEntry lineup = new LineupEntry(formation, letters);
        return Optional.of(lineup);
    }

    private String writableFormationLabel(Formation formation) {
        String label = formation.label();
        if (findFormation(label).isEmpty()) {
            throw new IllegalStateException("the remembered lineup uses the formation " + label
                    + ", which is not in the formation catalog");
        }
        return label;
    }

    private List<LetterEntry> toLetterEntries(LineupDraft draft, List<Player> roster) {
        List<LetterEntry> entries = new ArrayList<>();
        for (Player player : roster) {
            LineupLetter letter = draft.letters().get(player);
            if (letter != null) {
                LetterEntry entry = new LetterEntry(player.name(), letter.name());
                entries.add(entry);
            }
        }
        return entries;
    }

    private List<Player> userRosterOf(League league) {
        String userTeamName = league.userTeamName();
        LeagueTeam userTeam = league.teamNamed(userTeamName);
        return userTeam.squad().players();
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

    private Absences toAbsences(SeasonDocument document) {
        if (!carriesAvailability(document)) {
            return Absences.none();
        }
        List<AbsenceEntry> absenceEntries = requirePresent(document.absences(), ABSENCES_FIELD);
        List<Absences.Entry> entries = translateEach(absenceEntries, ABSENCES_FIELD, this::toAbsence);
        return registryOf(entries);
    }

    private Absences.Entry toAbsence(AbsenceEntry entry, String field) {
        String teamField = field + ".team";
        String team = requirePresent(entry.team(), teamField);
        String playerField = field + ".player";
        String player = requirePresent(entry.player(), playerField);
        String causeField = field + ".cause";
        String causeText = requirePresent(entry.cause(), causeField);
        AbsenceCause cause = toEnum(AbsenceCause.class, causeText, causeField);
        String returnRoundField = field + ".returnRound";
        Integer returnRound = requirePresent(entry.returnRound(), returnRoundField);
        Absence absence = new Absence(cause, returnRound);
        return new Absences.Entry(team, player, absence);
    }

    private Absences registryOf(List<Absences.Entry> entries) {
        Absences registry = Absences.none();
        for (Absences.Entry entry : entries) {
            requireNotRegistered(registry, entry);
            registry = registry.with(entry.teamName(), entry.playerName(), entry.absence());
        }
        return registry;
    }

    private void requireNotRegistered(Absences registry, Absences.Entry entry) {
        if (registry.of(entry.teamName(), entry.playerName()).isPresent()) {
            String detail = "more than one absence for " + entry.playerName() + " of " + entry.teamName();
            throw errors.inconsistent(ABSENCES_FIELD, detail);
        }
    }

    private Optional<LineupDraft> toUserLineup(SeasonDocument document, League league) {
        LineupEntry entry = document.userLineup();
        if (!carriesAvailability(document) || entry == null) {
            return Optional.empty();
        }
        List<Player> roster = rosterOfTheRememberedLineup(league);
        String formationField = USER_LINEUP_FIELD + ".formation";
        String formationLabel = requirePresent(entry.formation(), formationField);
        Formation formation = toFormation(formationLabel, formationField);
        String lettersField = USER_LINEUP_FIELD + ".letters";
        List<LetterEntry> letterEntries = requirePresent(entry.letters(), lettersField);
        LineupDraft empty = LineupDraft.empty(formation, coachConfig.maximumBenchSize());
        LineupDraft draft = withLetters(empty, letterEntries, roster, lettersField);
        return Optional.of(draft);
    }

    private List<Player> rosterOfTheRememberedLineup(League league) {
        if (league.userTeam().isEmpty()) {
            throw errors.inconsistent(USER_LINEUP_FIELD, "a lineup is remembered but the league has no user team");
        }
        return userRosterOf(league);
    }

    private Formation toFormation(String label, String field) {
        return findFormation(label)
                .orElseThrow(() -> errors.inconsistent(field, "the formation is not in the catalog: " + label));
    }

    private Optional<Formation> findFormation(String label) {
        return coachConfig.formations().formations().stream()
                .filter(formation -> formation.label().equals(label))
                .findFirst();
    }

    private LineupDraft withLetters(LineupDraft draft, List<LetterEntry> entries, List<Player> roster,
            String lettersField) {
        LineupDraft updated = draft;
        for (int index = 0; index < entries.size(); index++) {
            String field = lettersField + "[" + index + "]";
            LetterEntry listed = entries.get(index);
            LetterEntry entry = requirePresent(listed, field);
            updated = withLetter(updated, entry, roster, field);
        }
        return updated;
    }

    private LineupDraft withLetter(LineupDraft draft, LetterEntry entry, List<Player> roster, String field) {
        String playerField = field + ".player";
        String playerName = requirePresent(entry.player(), playerField);
        String letterField = field + ".letter";
        String letterName = requirePresent(entry.letter(), letterField);
        Player player = findPlayer(roster, playerName, playerField);
        LineupLetter letter = toEnum(LineupLetter.class, letterName, letterField);
        requireNoLetterYet(draft, player, playerField);
        return construct(field, () -> draft.withLetter(player, letter));
    }

    private Player findPlayer(List<Player> roster, String playerName, String field) {
        return roster.stream()
                .filter(player -> player.name().equals(playerName))
                .findFirst()
                .orElseThrow(() -> errors.inconsistent(field, "unknown player of the user team: " + playerName));
    }

    private void requireNoLetterYet(LineupDraft draft, Player player, String field) {
        if (draft.letterOf(player).isPresent()) {
            throw errors.inconsistent(field, "more than one letter for " + player.name());
        }
    }

    private boolean carriesAvailability(SeasonDocument document) {
        return document.formatVersion() >= SeasonDocument.FIRST_VERSION_WITH_AVAILABILITY;
    }

    private <E extends Enum<E>> E toEnum(Class<E> type, String text, String field) {
        return construct(field, () -> Enum.valueOf(type, text));
    }

    private League createLeague(long seed, List<LeagueGroup> groups, String userTeam) {
        return construct(LEAGUE_LOCATION, () -> new League(seed, groups, userTeam));
    }

    private Season createSeason(League league, List<List<MatchResult>> closedRounds) {
        return construct(CLOSED_ROUNDS_FIELD, () -> new Season(league, closedRounds));
    }

    private Season createSeasonWithAbsences(League league, List<List<MatchResult>> closedRounds, Absences absences) {
        return construct(ABSENCES_FIELD, () -> new Season(league, closedRounds, absences));
    }

    private Season createSeasonWithLineup(League league, List<List<MatchResult>> closedRounds, Absences absences,
            LineupDraft userLineup) {
        return construct(ABSENCES_FIELD, () -> new Season(league, closedRounds, absences, userLineup));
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

package org.tasktelemetry.matchsimulator.league.save;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absence;
import org.tasktelemetry.matchsimulator.league.availability.AbsenceCause;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

class SeasonAvailabilitySaveTest {

    private static final String USER_TEAM = "a1";
    private static final int REQUIRED_RESERVES = 4;
    private static final Formation FOUR_FOUR_TWO = new Formation(4, 4, 2, 0);

    private final JsonMapper json = JsonMapper.builder().build();
    private final SeasonReader reader = new SeasonReader();

    @Test
    void theAbsencesAndTheRememberedLineupAreReadBack() {
        Season season = seasonWithAvailability();

        Season resumed = roundTrip(season);

        assertThat(resumed.absences()).isEqualTo(season.absences());
        assertThat(resumed.userLineup()).isEqualTo(season.userLineup());
        assertThat(resumed.closedResults()).isEqualTo(season.closedResults());
    }

    @Test
    void theLetterOfARememberedStarterWhoIsNowAbsentIsNotDroppedByTheSaveNorByTheReading() {
        League league = league();
        Season season = new Season(league);
        Squad roster = league.teamNamed(USER_TEAM).squad();
        LineupDraft draft = completeDraftOf(roster);
        season.confirmUserLineup(draft, List.of());
        Player injuredStarter = RosterSquads.player(roster, Role.DEFENDER, 1);
        PlayerId injuredId = league.idOf(USER_TEAM, injuredStarter.name());
        Absences absences = Absences.none().with(injuredId, new Absence(AbsenceCause.INJURED, 3));
        season.closeRound(resultsOfRound(league, 1), absences);

        Season resumed = roundTrip(season);

        assertThat(resumed.userLineup()).contains(draft);
        assertThat(resumed.userLineup().orElseThrow().letterOf(injuredStarter)).contains(LineupLetter.DEFENDER);
    }

    @Test
    void theAbsencesKeepTheirOrderAndTheirFields() {
        Season season = seasonWithAvailability();

        Season resumed = roundTrip(season);

        assertThat(resumed.absences().entries()).isEqualTo(season.absences().entries());
        assertThat(resumed.absences().entries()).hasSize(2);
    }

    @Test
    void aSeasonWithoutAbsencesNorLineupIsReadBackWithNeither() {
        Season season = new Season(league());

        Season resumed = roundTrip(season);

        assertThat(resumed.absences()).isEqualTo(Absences.none());
        assertThat(resumed.userLineup()).isEmpty();
    }

    @Test
    void theSavedFileIsTheCurrentVersionAndWritesTheLineupFormationAsItsLabel() {
        Season season = seasonWithAvailability();

        JsonNode saved = json.readTree(SeasonSaveRoundTripTest.save(season));

        assertThat(saved.get("formatVersion").intValue()).isEqualTo(SeasonDocument.FORMAT_VERSION);
        assertThat(saved.get("absences").size()).isEqualTo(2);
        assertThat(saved.get("userLineup").get("formation").asString()).isEqualTo("4-4-2");
        int rememberedLetters = season.userLineup().orElseThrow().letters().size();
        assertThat(saved.get("userLineup").get("letters").size()).isEqualTo(rememberedLetters);
    }

    @Test
    void aVersionOneFileIsOpenedWithEveryoneAvailableAndNoRememberedLineup() {
        ObjectNode save = validSave();
        save.put("formatVersion", 1);
        save.remove("absences");
        save.remove("userLineup");

        Season resumed = reader.read(new ByteArrayInputStream(json.writeValueAsBytes(save)));

        assertThat(resumed.absences()).isEqualTo(Absences.none());
        assertThat(resumed.userLineup()).isEmpty();
        assertThat(resumed.closedRoundCount()).isEqualTo(1);
    }

    @Test
    void aVersionOneFileIsRewrittenAsTheCurrentVersion() {
        ObjectNode save = validSave();
        save.put("formatVersion", 1);
        save.remove("absences");
        save.remove("userLineup");
        Season resumed = reader.read(new ByteArrayInputStream(json.writeValueAsBytes(save)));

        JsonNode rewritten = json.readTree(SeasonSaveRoundTripTest.save(resumed));

        assertThat(rewritten.get("formatVersion").intValue()).isEqualTo(SeasonDocument.FORMAT_VERSION);
        assertThat(rewritten.get("absences").size()).isZero();
        assertThat(rewritten.has("userLineup")).isFalse();
    }

    @Test
    void aVersionTwoFileWithoutTheAbsencesFieldIsRefused() {
        InvalidSaveFileException exception = refusedAfter(save -> save.remove("absences"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("absences");
    }

    @Test
    void anAbsenceOfAPlayerThatDoesNotExistIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> absence(save, 0).put("player", "Nessuno"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("absences").contains("Nessuno");
    }

    @Test
    void anAbsenceOfATeamThatDoesNotExistIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> absence(save, 0).put("team", "zz"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("absences").contains("zz");
    }

    @Test
    void anAbsenceWithAnUnknownCauseIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> absence(save, 1).put("cause", "BORED"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("absences[1].cause");
    }

    @Test
    void anAbsenceThatEndsBeforeTheClosedRoundsIsRefused() {
        InvalidSaveFileException exception = refusedAfter(save -> absence(save, 0).put("returnRound", 1));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("absences");
    }

    @Test
    void twoAbsencesOfTheSamePlayerAreRefused() {
        InvalidSaveFileException exception = refusedAfter(save -> {
            ArrayNode absences = (ArrayNode) save.get("absences");
            absences.add(absence(save, 0).deepCopy());
        });

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("absences");
    }

    @Test
    void aLetterOfAPlayerThatDoesNotExistIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> letter(save, 0).put("player", "Nessuno"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("userLineup.letters[0].player").contains("Nessuno");
    }

    @Test
    void anUnknownLetterIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> letter(save, 2).put("letter", "STRIKER"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("userLineup.letters[2].letter");
    }

    @Test
    void aFormationOutsideTheCatalogIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> lineup(save).put("formation", "9-0-1"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("userLineup.formation").contains("9-0-1");
    }

    @Test
    void moreLettersThanTheFormationAllowsAreRefused() {
        InvalidSaveFileException exception = refusedAfter(save -> {
            ObjectNode extra = letter(save, 0).deepCopy();
            extra.put("player", RosterSquads.player(userSquad(), Role.MIDFIELDER, 6).name());
            extra.put("letter", "GOALKEEPER");
            ((ArrayNode) lineup(save).get("letters")).add(extra);
        });

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("userLineup.letters");
    }

    @Test
    void twoLettersForTheSamePlayerAreRefused() {
        InvalidSaveFileException exception = refusedAfter(save -> {
            ObjectNode duplicate = letter(save, 0).deepCopy();
            ((ArrayNode) lineup(save).get("letters")).add(duplicate);
        });

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("userLineup.letters");
    }

    @Test
    void aLineupWithoutAUserTeamInTheLeagueIsRefused() {
        InvalidSaveFileException exception = refusedAfter(save -> save.remove("userTeam"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("userLineup");
    }

    @Test
    void theLettersOfThePrimaveraAreLeftOutOfTheFile() {
        League league = league();
        Squad roster = league.teamNamed(USER_TEAM).squad();
        Player replaced = RosterSquads.player(roster, Role.DEFENDER, 1);
        Player primavera = RosterSquads.outsider("Primavera 3.1", Role.DEFENDER);
        LineupDraft withPrimavera = completeDraftOf(roster)
                .withoutLetter(replaced)
                .withLetter(primavera, LineupLetter.DEFENDER);
        Season season = new Season(league);
        season.confirmUserLineup(withPrimavera, List.of(primavera));

        byte[] saved = SeasonSaveRoundTripTest.save(season);
        Season resumed = reader.read(new ByteArrayInputStream(saved));

        assertThat(new String(saved, StandardCharsets.UTF_8)).doesNotContain("Primavera 3.1");
        assertThat(resumed.userLineup()).contains(withPrimavera.without(List.of(primavera)));
    }

    @Test
    void aLineupThatLostAReserveToThePrimaveraIsReadBackWithThreeReservesAndIsNotComplete() {
        League league = league();
        Squad roster = league.teamNamed(USER_TEAM).squad();
        LineupDraft complete = completeDraftOf(roster);
        Player rosterReserve = roster.players().stream()
                .filter(player -> complete.letterOf(player).filter(LineupLetter.RESERVE::equals).isPresent())
                .findFirst()
                .orElseThrow();
        Player primavera = RosterSquads.outsider("Primavera 1.1", Role.MIDFIELDER);
        LineupDraft withPrimavera = complete
                .withoutLetter(rosterReserve)
                .withLetter(primavera, LineupLetter.RESERVE);
        Season season = new Season(league);
        season.confirmUserLineup(withPrimavera, List.of(primavera));
        season.closeRound(resultsOfRound(league, 1), Absences.none());

        Season resumed = roundTrip(season);

        LineupDraft resumedLineup = resumed.userLineup().orElseThrow();
        assertThat(resumedLineup.assignedOf(LineupLetter.RESERVE)).isEqualTo(REQUIRED_RESERVES - 1);
        assertThat(resumedLineup.isComplete()).isFalse();
        assertThat(resumedLineup).isEqualTo(season.userLineup().orElseThrow());
    }

    @Test
    void aRememberedFormationOutsideTheCatalogEmitsNoByteAtAll() {
        League league = league();
        Squad roster = league.teamNamed(USER_TEAM).squad();
        Formation outsideTheCatalog = new Formation(6, 2, 2, 0);
        LineupDraft draft = draftOf(roster, outsideTheCatalog, 6, 2, 2);
        Season season = new Season(league, List.of(), Absences.none(), draft);
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        assertThatThrownBy(() -> new SeasonWriter().write(season, output))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("6-2-2");

        assertThat(output.size()).isZero();
    }

    private Season seasonWithAvailability() {
        League league = league();
        Season season = new Season(league);
        Squad roster = league.teamNamed(USER_TEAM).squad();
        season.confirmUserLineup(completeDraftOf(roster), List.of());
        Player suspended = RosterSquads.player(roster, Role.FORWARD, 3);
        Squad opponent = league.teamNamed("a2").squad();
        Player injured = RosterSquads.player(opponent, Role.DEFENDER, 1);
        PlayerId suspendedId = league.idOf(USER_TEAM, suspended.name());
        PlayerId injuredId = league.idOf("a2", injured.name());
        Absences absences = Absences.none()
                .with(suspendedId, new Absence(AbsenceCause.SUSPENDED, 3))
                .with(injuredId, new Absence(AbsenceCause.INJURED, 4));
        season.closeRound(resultsOfRound(league, 1), absences);
        return season;
    }

    private League league() {
        LeagueGroup group = RosterSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        return new League(7L, List.of(group), USER_TEAM);
    }

    private Squad userSquad() {
        return league().teamNamed(USER_TEAM).squad();
    }

    private List<MatchResult> resultsOfRound(League league, int round) {
        List<MatchResult> results = new ArrayList<>();
        for (LeagueGroup group : league.groups()) {
            for (Fixture fixture : group.calendar().fixturesOf(round)) {
                results.add(new MatchResult(round, fixture.home(), fixture.away(), 1, 0));
            }
        }
        return results;
    }

    private LineupDraft completeDraftOf(Squad squad) {
        return draftOf(squad, FOUR_FOUR_TWO, 4, 4, 2);
    }

    private LineupDraft draftOf(Squad squad, Formation formation, int defenders, int midfielders, int forwards) {
        Player goalkeeper = RosterSquads.player(squad, Role.GOALKEEPER, 1);
        LineupDraft draft = LineupDraft.empty(formation, REQUIRED_RESERVES)
                .withLetter(goalkeeper, LineupLetter.GOALKEEPER);
        draft = withLetters(draft, squad, Role.DEFENDER, defenders, LineupLetter.DEFENDER);
        draft = withLetters(draft, squad, Role.MIDFIELDER, midfielders, LineupLetter.MIDFIELDER);
        draft = withLetters(draft, squad, Role.FORWARD, forwards, LineupLetter.FORWARD);
        return RosterSquads.withReserves(draft, squad, REQUIRED_RESERVES);
    }

    private LineupDraft withLetters(LineupDraft draft, Squad squad, Role role, int count, LineupLetter letter) {
        LineupDraft updated = draft;
        for (int number = 1; number <= count; number++) {
            Player player = RosterSquads.player(squad, role, number);
            updated = updated.withLetter(player, letter);
        }
        return updated;
    }

    private Season roundTrip(Season season) {
        byte[] saved = SeasonSaveRoundTripTest.save(season);
        return reader.read(new ByteArrayInputStream(saved));
    }

    private ObjectNode validSave() {
        byte[] saved = SeasonSaveRoundTripTest.save(seasonWithAvailability());
        return (ObjectNode) json.readTree(saved);
    }

    private InvalidSaveFileException refusedAfter(Consumer<ObjectNode> edit) {
        ObjectNode save = validSave();
        edit.accept(save);
        byte[] content = json.writeValueAsBytes(save);
        return (InvalidSaveFileException) assertThatThrownBy(() -> reader.read(new ByteArrayInputStream(content)))
                .isInstanceOf(InvalidSaveFileException.class)
                .actual();
    }

    private ObjectNode absence(ObjectNode save, int index) {
        return (ObjectNode) save.get("absences").get(index);
    }

    private ObjectNode lineup(ObjectNode save) {
        return (ObjectNode) save.get("userLineup");
    }

    private ObjectNode letter(ObjectNode save, int index) {
        return (ObjectNode) lineup(save).get("letters").get(index);
    }
}

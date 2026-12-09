package org.tasktelemetry.matchsimulator.league.save;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

class SeasonLineupStyleSaveTest {

    private static final String USER_TEAM = "a1";
    private static final String LINEUP_FIELD = "userLineup";
    private static final String STYLE_FIELD = "style";
    private static final int REQUIRED_RESERVES = 4;
    private static final Formation FOUR_FOUR_TWO = new Formation(4, 4, 2, 0);

    private final JsonMapper json = JsonMapper.builder().build();
    private final SeasonReader reader = new SeasonReader();

    @Test
    void theChosenStyleIsWrittenAsTheNameOfTheEnum() {
        Season season = seasonRemembering(PlayStyle.ATTACKING);

        JsonNode saved = json.readTree(SeasonSaveRoundTripTest.save(season));

        assertThat(saved.get(LINEUP_FIELD).get(STYLE_FIELD).asString()).isEqualTo("ATTACKING");
    }

    @Test
    void anAutomaticStyleIsNotWrittenAtAll() {
        Season season = seasonRemembering(null);

        JsonNode saved = json.readTree(SeasonSaveRoundTripTest.save(season));

        assertThat(saved.get(LINEUP_FIELD).has(STYLE_FIELD)).isFalse();
    }

    @Test
    void theRememberedLineupKeepsItsChosenStyleAcrossTheSave() {
        Season season = seasonRemembering(PlayStyle.POSSESSION);

        Season resumed = roundTrip(season);

        LineupDraft resumedLineup = resumed.userLineup().orElseThrow();
        assertThat(resumedLineup.style()).contains(PlayStyle.POSSESSION);
        assertThat(resumedLineup).isEqualTo(season.userLineup().orElseThrow());
    }

    @Test
    void theRememberedLineupWithAnAutomaticStyleIsReadBackAutomatic() {
        Season season = seasonRemembering(null);

        Season resumed = roundTrip(season);

        assertThat(resumed.userLineup().orElseThrow().style()).isEmpty();
    }

    @Test
    void aFileWrittenBeforeTheStyleExistedIsReadAsAutomatic() {
        ObjectNode save = validSave(PlayStyle.DEFENSIVE);
        lineup(save).remove(STYLE_FIELD);

        Season resumed = reader.read(new ByteArrayInputStream(json.writeValueAsBytes(save)));

        assertThat(resumed.userLineup().orElseThrow().style()).isEmpty();
        assertThat(save.get("formatVersion").intValue()).isEqualTo(SeasonDocument.FORMAT_VERSION);
    }

    @Test
    void aStyleThatDoesNotExistIsRefusedNamingThePoint() {
        ObjectNode save = validSave(PlayStyle.ATTACKING);
        lineup(save).put(STYLE_FIELD, "RECKLESS");
        byte[] content = json.writeValueAsBytes(save);

        InvalidSaveFileException exception = (InvalidSaveFileException) assertThatThrownBy(
                () -> reader.read(new ByteArrayInputStream(content)))
                .isInstanceOf(InvalidSaveFileException.class)
                .actual();

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("userLineup.style");
    }

    private Season seasonRemembering(PlayStyle style) {
        League league = league();
        Season season = new Season(league);
        Squad roster = league.teamNamed(USER_TEAM).squad();
        LineupDraft complete = completeDraftOf(roster);
        LineupDraft draft = style == null ? complete : complete.withStyle(style);
        season.confirmUserLineup(draft, List.of());
        return season;
    }

    private ObjectNode validSave(PlayStyle style) {
        Season season = seasonRemembering(style);
        return (ObjectNode) json.readTree(SeasonSaveRoundTripTest.save(season));
    }

    private ObjectNode lineup(ObjectNode save) {
        return (ObjectNode) save.get(LINEUP_FIELD);
    }

    private Season roundTrip(Season season) {
        byte[] saved = SeasonSaveRoundTripTest.save(season);
        return reader.read(new ByteArrayInputStream(saved));
    }

    private League league() {
        LeagueGroup group = RosterSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        return new League(7L, List.of(group), USER_TEAM);
    }

    private LineupDraft completeDraftOf(Squad squad) {
        Player goalkeeper = RosterSquads.player(squad, Role.GOALKEEPER, 1);
        LineupDraft draft = LineupDraft.empty(FOUR_FOUR_TWO, REQUIRED_RESERVES)
                .withLetter(goalkeeper, LineupLetter.GOALKEEPER);
        draft = withLetters(draft, squad, Role.DEFENDER, 4, LineupLetter.DEFENDER);
        draft = withLetters(draft, squad, Role.MIDFIELDER, 4, LineupLetter.MIDFIELDER);
        draft = withLetters(draft, squad, Role.FORWARD, 2, LineupLetter.FORWARD);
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
}

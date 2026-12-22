package org.tasktelemetry.matchsimulator.league.save;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.tracking.TrackedTeams;

import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

class SeasonTrackedTeamsSaveTest {

    private static final int VERSION_WITHOUT_TRACKED_TEAMS = 13;
    private static final String TRACKED_TEAMS_FIELD = "trackedTeams";

    private final JsonMapper json = JsonMapper.builder().build();
    private final SeasonReader reader = new SeasonReader();

    static Stream<List<String>> incoherentLists() {
        League league = SeasonSaveRoundTripTest.generatedLeagueWithUserTeam();
        List<String> others = teamNamesOtherThanTheUser(league);
        List<String> sixTeams = others.subList(0, 6);
        List<String> unknownTeam = List.of(others.get(0), "Nessuna Squadra");
        List<String> userTeam = List.of(others.get(0), league.userTeamName());
        List<String> duplicate = List.of(others.get(0), others.get(1), others.get(0));
        return Stream.of(unknownTeam, userTeam, duplicate, sixTeams);
    }

    @Test
    void theTrackedTeamsAreReadBackInTheSameOrder() {
        Season season = seasonWithUserTeam();
        List<String> others = teamNamesOtherThanTheUser(season.league());
        List<String> tracked = List.of(others.get(3), others.get(0), others.get(5));
        season.recordTrackedTeams(new TrackedTeams(tracked));

        Season resumed = read(savedDocumentOf(season));

        assertThat(resumed.trackedTeams().names()).containsExactlyElementsOf(tracked);
    }

    @Test
    void anEmptyListIsNotWrittenAndIsReadBackEmpty() {
        ObjectNode save = savedDocumentOf(seasonWithUserTeam());

        Season resumed = read(save);

        assertThat(save.has(TRACKED_TEAMS_FIELD)).isFalse();
        assertThat(resumed.trackedTeams()).isEqualTo(TrackedTeams.none());
    }

    @Test
    void aFileOfTheVersionBeforeTheTrackedTeamsIsOpenedWithoutThem() {
        Season season = seasonWithUserTeam();
        List<String> others = teamNamesOtherThanTheUser(season.league());
        season.recordTrackedTeams(new TrackedTeams(List.of(others.get(0))));
        ObjectNode former = savedDocumentOf(season);
        former.put("formatVersion", VERSION_WITHOUT_TRACKED_TEAMS);

        Season opened = read(former);

        assertThat(opened.trackedTeams()).isEqualTo(TrackedTeams.none());
    }

    @ParameterizedTest
    @MethodSource("incoherentLists")
    void anIncoherentListIsRefusedNamingTheField(List<String> names) {
        ObjectNode save = savedDocumentOf(seasonWithUserTeam());
        ArrayNode listed = save.putArray(TRACKED_TEAMS_FIELD);
        names.forEach(listed::add);

        assertThatThrownBy(() -> read(save))
                .isInstanceOfSatisfying(InvalidSaveFileException.class, exception -> {
                    assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
                    assertThat(exception.getMessage()).contains(TRACKED_TEAMS_FIELD);
                });
    }

    private static List<String> teamNamesOtherThanTheUser(League league) {
        return league.groups().stream()
                .flatMap(group -> group.teams().stream())
                .map(LeagueTeam::name)
                .filter(name -> !name.equals(league.userTeamName()))
                .toList();
    }

    private Season seasonWithUserTeam() {
        League league = SeasonSaveRoundTripTest.generatedLeagueWithUserTeam();
        return new Season(league);
    }

    private Season read(ObjectNode save) {
        byte[] content = json.writeValueAsBytes(save);
        return reader.read(new ByteArrayInputStream(content));
    }

    private ObjectNode savedDocumentOf(Season season) {
        byte[] saved = SeasonSaveRoundTripTest.save(season);
        return (ObjectNode) json.readTree(saved);
    }
}

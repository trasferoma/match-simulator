package org.tasktelemetry.matchsimulator.league.save;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.management.morale.LeagueMorale;
import org.tasktelemetry.matchsimulator.league.management.morale.TeamMorale;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;

import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

class SeasonMoraleSaveTest {

    private static final int VERSION_WITHOUT_MORALE = 11;
    private static final String MORALE_FIELD = "morale";

    private final JsonMapper json = JsonMapper.builder().build();
    private final SeasonReader reader = new SeasonReader();

    @Test
    void theMoraleOfEveryTeamWithItsStreaksIsReadBackEqual() {
        Season season = seasonWithDifferentMoraleForTwoTeams();

        Season resumed = roundTrip(season);

        assertThat(resumed.morale()).isEqualTo(season.morale());
    }

    @Test
    void aFileOfTheVersionBeforeTheMoraleIsOpenedWithEveryTeamAtTheNeutral() {
        ObjectNode former = savedDocumentOf(seasonWithDifferentMoraleForTwoTeams());
        former.remove(MORALE_FIELD);
        former.put("formatVersion", VERSION_WITHOUT_MORALE);

        Season opened = read(former);

        assertThat(opened.morale()).isEqualTo(LeagueMorale.neutral());
    }

    @Test
    void aMoraleOfATeamThatIsNotInTheLeagueIsRefusedAsInconsistent() {
        ObjectNode save = savedDocumentOf(seasonWithDifferentMoraleForTwoTeams());
        ObjectNode firstEntry = (ObjectNode) save.get(MORALE_FIELD).get(0);
        firstEntry.put("team", "Squadra Inesistente");

        assertThatThrownBy(() -> read(save))
                .isInstanceOfSatisfying(InvalidSaveFileException.class, exception -> {
                    assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
                    assertThat(exception.getMessage()).contains("morale[0].team");
                });
    }

    private Season seasonWithDifferentMoraleForTwoTeams() {
        League league = SeasonSaveRoundTripTest.generatedLeagueWithUserTeam();
        List<String> teams = league.groups().getFirst().teams().stream()
                .map(team -> team.name())
                .toList();
        LeagueMorale morale = LeagueMorale.neutral()
                .with(teams.get(0), new TeamMorale(582, 3, 0))
                .with(teams.get(1), new TeamMorale(213, 0, 2));
        Season season = new Season(league);
        season.recordMorale(morale);
        return season;
    }

    private Season roundTrip(Season season) {
        ObjectNode saved = savedDocumentOf(season);
        return read(saved);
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

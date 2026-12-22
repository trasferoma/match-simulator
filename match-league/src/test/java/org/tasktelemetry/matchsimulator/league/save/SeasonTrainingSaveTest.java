package org.tasktelemetry.matchsimulator.league.save;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingChoice;
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingProfile;
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingStatus;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;

import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

class SeasonTrainingSaveTest {

    private static final int VERSION_WITHOUT_TRAINING = 12;
    private static final String TRAINING_FIELD = "training";

    private final JsonMapper json = JsonMapper.builder().build();
    private final SeasonReader reader = new SeasonReader();

    static Stream<TrainingStatus> statusesWithAPause() {
        TrainingStatus pendingChoice = TrainingStatus.free().choosing(TrainingChoice.EXTRA_TRAINING,
                TrainingProfile.defaults());
        TrainingStatus pauseOnly = new TrainingStatus(Optional.empty(), 2);
        return Stream.of(pendingChoice, pauseOnly);
    }

    @ParameterizedTest
    @MethodSource("statusesWithAPause")
    void aPendingChoiceAndAPauseOnlyAreReadBackEqual(TrainingStatus status) {
        Season season = seasonWithUserTeam();
        season.recordTraining(status);

        Season resumed = read(savedDocumentOf(season));

        assertThat(resumed.training()).isEqualTo(status);
    }

    @Test
    void aFileOfTheVersionBeforeTheTrainingIsOpenedFree() {
        ObjectNode former = savedDocumentOf(seasonWithUserTeam());
        former.remove(TRAINING_FIELD);
        former.put("formatVersion", VERSION_WITHOUT_TRAINING);

        Season opened = read(former);

        assertThat(opened.training()).isEqualTo(TrainingStatus.free());
    }

    @Test
    void anUnknownChoiceNameIsRefusedAsInconsistent() {
        Season season = seasonWithUserTeam();
        season.recordTraining(TrainingStatus.free().choosing(TrainingChoice.REST, TrainingProfile.defaults()));
        ObjectNode save = savedDocumentOf(season);
        ObjectNode training = (ObjectNode) save.get(TRAINING_FIELD);
        training.put("pendingChoice", "SLEEP");

        assertThatThrownBy(() -> read(save))
                .isInstanceOfSatisfying(InvalidSaveFileException.class, exception -> {
                    assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
                    assertThat(exception.getMessage()).contains("training.pendingChoice");
                });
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

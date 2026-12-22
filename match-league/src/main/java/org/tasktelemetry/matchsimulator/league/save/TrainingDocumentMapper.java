package org.tasktelemetry.matchsimulator.league.save;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import org.tasktelemetry.matchsimulator.league.management.morale.TrainingChoice;
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingStatus;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.TrainingEntry;

final class TrainingDocumentMapper {

    private static final String TRAINING_FIELD = "training";

    private final SaveFileErrors errors;

    TrainingDocumentMapper(SaveFileErrors errors) {
        this.errors = Objects.requireNonNull(errors, "save file errors must not be null");
    }

    TrainingEntry toEntry(Season season) {
        TrainingStatus status = season.training();
        if (status.isFree()) {
            return null;
        }
        String pendingChoice = status.pendingChoice()
                .map(TrainingChoice::name)
                .orElse(null);
        return new TrainingEntry(pendingChoice, status.matchesUntilAvailable());
    }

    void restore(SeasonDocument document, Season season) {
        TrainingEntry entry = document.training();
        if (document.formatVersion() < SeasonDocument.FIRST_VERSION_WITH_TRAINING || entry == null) {
            return;
        }
        Optional<TrainingChoice> pendingChoice = toPendingChoice(entry);
        String waitField = TRAINING_FIELD + ".matchesUntilAvailable";
        Integer matchesUntilAvailable = requirePresent(entry.matchesUntilAvailable(), waitField);
        TrainingStatus status = construct(TRAINING_FIELD,
                () -> new TrainingStatus(pendingChoice, matchesUntilAvailable));
        record(season, status);
    }

    private Optional<TrainingChoice> toPendingChoice(TrainingEntry entry) {
        String listedChoice = entry.pendingChoice();
        if (listedChoice == null) {
            return Optional.empty();
        }
        String choiceField = TRAINING_FIELD + ".pendingChoice";
        TrainingChoice choice = construct(choiceField, () -> TrainingChoice.valueOf(listedChoice));
        return Optional.of(choice);
    }

    private void record(Season season, TrainingStatus status) {
        try {
            season.recordTraining(status);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            throw errors.inconsistent(TRAINING_FIELD, exception);
        }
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

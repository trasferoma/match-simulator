package org.tasktelemetry.matchsimulator.league.save;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.management.ExpectedPositions;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.ExpectedPositionEntry;

final class ExpectedPositionsDocumentMapper {

    static final String EXPECTED_POSITIONS_FIELD = "expectedPositions";

    private final SaveFileErrors errors;

    ExpectedPositionsDocumentMapper(SaveFileErrors errors) {
        this.errors = Objects.requireNonNull(errors, "save file errors must not be null");
    }

    List<ExpectedPositionEntry> toEntries(Season season) {
        ExpectedPositions expectedPositions = season.expectedPositions();
        if (expectedPositions.isEmpty()) {
            return null;
        }
        return expectedPositions.positionByTeam().entrySet().stream()
                .map(this::toEntry)
                .toList();
    }

    void restore(SeasonDocument document, Season season) {
        List<ExpectedPositionEntry> entries = document.expectedPositions();
        if (document.formatVersion() < SeasonDocument.FIRST_VERSION_WITH_CLUB_SIZE_TRACK || entries == null) {
            return;
        }
        Map<String, Integer> positionByTeam = toPositionByTeam(entries);
        try {
            ExpectedPositions expectedPositions = new ExpectedPositions(positionByTeam);
            season.recordExpectedPositions(expectedPositions);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            throw errors.inconsistent(EXPECTED_POSITIONS_FIELD, exception);
        }
    }

    private ExpectedPositionEntry toEntry(Map.Entry<String, Integer> expected) {
        return new ExpectedPositionEntry(expected.getKey(), expected.getValue());
    }

    private Map<String, Integer> toPositionByTeam(List<ExpectedPositionEntry> entries) {
        Map<String, Integer> positionByTeam = new LinkedHashMap<>();
        for (int index = 0; index < entries.size(); index++) {
            String field = EXPECTED_POSITIONS_FIELD + "[" + index + "]";
            ExpectedPositionEntry listed = entries.get(index);
            ExpectedPositionEntry entry = requirePresent(listed, field);
            String teamField = field + ".team";
            String team = requirePresent(entry.team(), teamField);
            String positionField = field + ".position";
            Integer position = requirePresent(entry.position(), positionField);
            if (positionByTeam.containsKey(team)) {
                throw errors.inconsistent(field, "more than one expected position for " + team);
            }
            positionByTeam.put(team, position);
        }
        return positionByTeam;
    }

    private <T> T requirePresent(T value, String field) {
        if (value == null) {
            throw errors.missingField(field);
        }
        return value;
    }
}

package org.tasktelemetry.matchsimulator.league.records;

import java.util.function.Predicate;

public enum StreakKind {
    WINS(RecordKind.WINNING_STREAK, result -> result.goalsFor() > result.goalsAgainst()),
    DEFEATS(RecordKind.LOSING_STREAK, result -> result.goalsFor() < result.goalsAgainst()),
    DRAWS(RecordKind.DRAWING_STREAK, result -> result.goalsFor() == result.goalsAgainst()),
    UNBEATEN(RecordKind.UNBEATEN_STREAK, result -> result.goalsFor() >= result.goalsAgainst()),
    WINLESS(RecordKind.WINLESS_STREAK, result -> result.goalsFor() <= result.goalsAgainst()),
    SCORING(RecordKind.SCORING_STREAK, result -> result.goalsFor() > 0),
    SCORELESS(RecordKind.SCORELESS_STREAK, result -> result.goalsFor() == 0),
    CLEAN_SHEETS(RecordKind.CLEAN_SHEET_STREAK, result -> result.goalsAgainst() == 0),
    CONCEDING(RecordKind.CONCEDING_STREAK, result -> result.goalsAgainst() > 0);

    private final RecordKind recordKind;
    private final Predicate<PlayedResult> extension;

    StreakKind(RecordKind recordKind, Predicate<PlayedResult> extension) {
        this.recordKind = recordKind;
        this.extension = extension;
    }

    public RecordKind recordKind() {
        return recordKind;
    }

    public boolean isExtendedBy(PlayedResult result) {
        return extension.test(result);
    }
}

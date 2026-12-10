package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record CupBoardView(
        String title,
        String turnsTitle,
        String bracketTitle,
        CupViewMode mode,
        List<CupTurnView> turns,
        List<CupBracketColumnView> bracketColumns) {

    public CupBoardView {
        Objects.requireNonNull(title, "cup board title must not be null");
        Objects.requireNonNull(turnsTitle, "cup board turns title must not be null");
        Objects.requireNonNull(bracketTitle, "cup board bracket title must not be null");
        Objects.requireNonNull(mode, "cup board mode must not be null");
        Objects.requireNonNull(turns, "cup board turns must not be null");
        Objects.requireNonNull(bracketColumns, "cup board bracket columns must not be null");
        turns = List.copyOf(turns);
        bracketColumns = List.copyOf(bracketColumns);
        requireBracketOnlyInBracketMode(mode, bracketColumns);
    }

    private static void requireBracketOnlyInBracketMode(CupViewMode mode, List<CupBracketColumnView> columns) {
        boolean hasBracket = !columns.isEmpty();
        boolean isBracketMode = mode == CupViewMode.BRACKET;
        if (hasBracket != isBracketMode) {
            throw new IllegalArgumentException("a cup board has bracket columns only in bracket mode, found "
                    + columns.size() + " columns in mode " + mode);
        }
    }
}

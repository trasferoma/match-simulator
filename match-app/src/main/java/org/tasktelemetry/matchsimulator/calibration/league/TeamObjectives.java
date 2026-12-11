package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.Locale;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.management.CupObjective;
import org.tasktelemetry.matchsimulator.league.management.SeasonObjective;

public record TeamObjectives(String teamName, SeasonObjective standings, CupObjective cup) {

    private static final String LINE = "  squadra %-24s classifica: attesa %2d, traguardo %2d su %2d; coppa: traguardo"
            + " %s, probabilità %.3f%n";
    private static final String WIN = "vittoria";
    private static final String TURN = "turno %d di %d";
    private static final int FIRST_TURN = 1;

    public TeamObjectives {
        Objects.requireNonNull(teamName, "team name must not be null");
        Objects.requireNonNull(standings, "standings objective must not be null");
        Objects.requireNonNull(cup, "cup objective must not be null");
    }

    public boolean standingsTargetIsWholeGroup() {
        return standings.targetPosition() == standings.groupSize();
    }

    public boolean cupTargetIsFirstTurn() {
        return cup.targetTurn() == FIRST_TURN;
    }

    public boolean cupTargetIsWin() {
        return cup.isWinTarget();
    }

    public String cupTurnText(int turn) {
        int turnCount = cup.turnCount();
        int turnOfTheWin = turnCount + 1;
        if (turn == turnOfTheWin) {
            return WIN;
        }
        return String.format(Locale.ROOT, TURN, turn, turnCount);
    }

    public String render() {
        int targetTurn = cup.targetTurn();
        String targetText = cupTurnText(targetTurn);
        return String.format(Locale.ROOT, LINE, teamName, standings.expectedPosition(), standings.targetPosition(),
                standings.groupSize(), targetText, cup.targetReachProbability());
    }
}

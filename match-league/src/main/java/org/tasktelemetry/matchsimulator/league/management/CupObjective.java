package org.tasktelemetry.matchsimulator.league.management;

public record CupObjective(int teamCount, int turnCount, int targetTurn, double targetReachProbability) {

    private static final int MINIMUM_TEAMS = 2;
    private static final int FIRST_TURN = 1;
    private static final int SURVIVORS_OF_THE_WINNER = 1;

    public CupObjective {
        requireAtLeastTwoTeams(teamCount);
        requireAtLeastOneTurn(turnCount);
        requireTargetWithinTurnsOrWin(targetTurn, turnCount);
        requireProbabilityAboveZeroUpToOne(targetReachProbability);
    }

    public ObjectiveVerdict verdictOf(int reachedTurn) {
        requireTurnUpToWin(reachedTurn, turnCount);
        if (reachedTurn < targetTurn) {
            return ObjectiveVerdict.BELOW;
        }
        return reachedTurn == targetTurn ? ObjectiveVerdict.ON : ObjectiveVerdict.ABOVE;
    }

    public int survivorsAtStartOf(int turn) {
        requireTurnUpToWin(turn, turnCount);
        return survivorsAtStart(teamCount, turnCount, turn);
    }

    public boolean isWinTarget() {
        return targetTurn == turnCount + 1;
    }

    static int survivorsAtStart(int teamCount, int turnCount, int turn) {
        if (turn == FIRST_TURN) {
            return teamCount;
        }
        if (turn == turnCount + 1) {
            return SURVIVORS_OF_THE_WINNER;
        }
        return 1 << (turnCount - turn + 1);
    }

    private static void requireAtLeastTwoTeams(int teamCount) {
        if (teamCount < MINIMUM_TEAMS) {
            throw new IllegalArgumentException("cup team count must be at least " + MINIMUM_TEAMS + ", found "
                    + teamCount);
        }
    }

    private static void requireAtLeastOneTurn(int turnCount) {
        if (turnCount < 1) {
            throw new IllegalArgumentException("cup turn count must be at least 1, found " + turnCount);
        }
    }

    private static void requireTargetWithinTurnsOrWin(int targetTurn, int turnCount) {
        if (targetTurn < FIRST_TURN || targetTurn > turnCount + 1) {
            throw new IllegalArgumentException("cup target turn must be between 1 and " + (turnCount + 1)
                    + ", the last being the win of the cup, found " + targetTurn);
        }
    }

    private static void requireProbabilityAboveZeroUpToOne(double probability) {
        if (!Double.isFinite(probability) || probability <= 0 || probability > 1) {
            throw new IllegalArgumentException("cup target reach probability must be finite, above 0 and at most 1,"
                    + " found " + probability);
        }
    }

    private static void requireTurnUpToWin(int turn, int turnCount) {
        if (turn < FIRST_TURN || turn > turnCount + 1) {
            throw new IllegalArgumentException("cup turn must be between 1 and " + (turnCount + 1)
                    + ", the last being the win of the cup, found " + turn);
        }
    }
}

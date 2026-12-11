package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.Locale;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.management.CupObjective;
import org.tasktelemetry.matchsimulator.league.management.ObjectiveVerdict;
import org.tasktelemetry.matchsimulator.league.management.SeasonObjective;

public record SeasonObjectivesOutcome(TeamObjectives objectives, int finalPosition, int reachedCupTurn) {

    private static final String TEXT = "classifica: attesa %d, traguardo %d su %d, finale %d, %s; coppa: traguardo %s,"
            + " probabilità %.3f, raggiunto %s, %s";
    private static final String STANDINGS_REACHED = "raggiunto";
    private static final String STANDINGS_MISSED = "mancato";
    private static final String CUP_ABOVE = "sopra le attese";
    private static final String CUP_ON = "in linea";
    private static final String CUP_BELOW = "sotto le attese";

    public SeasonObjectivesOutcome {
        Objects.requireNonNull(objectives, "objectives must not be null");
    }

    public boolean standingsReached() {
        return objectives.standings().isReachedBy(finalPosition);
    }

    public ObjectiveVerdict cupVerdict() {
        return objectives.cup().verdictOf(reachedCupTurn);
    }

    public String render() {
        SeasonObjective standings = objectives.standings();
        CupObjective cup = objectives.cup();
        String standingsText = standingsReached() ? STANDINGS_REACHED : STANDINGS_MISSED;
        int targetTurn = cup.targetTurn();
        String targetText = objectives.cupTurnText(targetTurn);
        String reachedText = objectives.cupTurnText(reachedCupTurn);
        String verdictText = cupVerdictText();
        return String.format(Locale.ROOT, TEXT, standings.expectedPosition(), standings.targetPosition(),
                standings.groupSize(), finalPosition, standingsText, targetText, cup.targetReachProbability(),
                reachedText, verdictText);
    }

    private String cupVerdictText() {
        return switch (cupVerdict()) {
            case ABOVE -> CUP_ABOVE;
            case ON -> CUP_ON;
            case BELOW -> CUP_BELOW;
        };
    }
}

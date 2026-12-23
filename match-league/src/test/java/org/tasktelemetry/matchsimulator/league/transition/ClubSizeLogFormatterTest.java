package org.tasktelemetry.matchsimulator.league.transition;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.economy.ClubSize;
import org.tasktelemetry.matchsimulator.league.economy.ClubSizeTrack;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSeasonOutcome;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeChangeReason;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeLogFormatter;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeReview;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeVerdict;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;

class ClubSizeLogFormatterTest {

    private final ClubSizeLogFormatter formatter = ClubSizeLogFormatter.standard();

    @Test
    void everyTeamGetsARowWithTheSeedTheSeasonTheSeriesTheOutcomeAndTheReasonOfTheVerdict() {
        League league = FinishedSeasons.twoSeriesLeague("a4");
        Season finished = Season.started(league);
        ClubSeasonOutcome farAbove = new ClubSeasonOutcome(5, 1, 0, false, false);
        ClubSizeVerdict grown = new ClubSizeVerdict(ClubSize.SMALL, ClubSize.MEDIUM,
                ClubSizeChangeReason.FAR_ABOVE_EXPECTATIONS, ClubSizeTrack.none(), farAbove);
        ClubSeasonOutcome withoutExpectation = ClubSeasonOutcome.withoutExpectation(4, 2, false, true);
        ClubSizeVerdict unchanged = new ClubSizeVerdict(ClubSize.LARGE, ClubSize.LARGE,
                ClubSizeChangeReason.UNCHANGED, new ClubSizeTrack(0, 1), withoutExpectation);
        Map<String, ClubSizeVerdict> verdicts = new LinkedHashMap<>();
        verdicts.put("a1", grown);
        verdicts.put("b4", unchanged);
        ClubSizeReview review = new ClubSizeReview(verdicts);

        List<String> rows = formatter.rowsOf(finished, review);

        assertThat(rows).containsExactly(
                "7;1;a1;A;5;1;-4;no;SMALL;MEDIUM;CRESCE;FAR_ABOVE_EXPECTATIONS;0;0",
                "7;1;b4;B;;4;;no;LARGE;LARGE;RESTA;UNCHANGED;0;1");
    }

    @Test
    void theHeaderHasOneNamePerColumnOfTheRows() {
        String header = formatter.header();

        assertThat(header.split(ClubSizeLogFormatter.SEPARATOR)).hasSize(14);
    }
}

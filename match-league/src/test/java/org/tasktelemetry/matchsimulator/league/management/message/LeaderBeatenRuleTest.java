package org.tasktelemetry.matchsimulator.league.management.message;

import static org.assertj.core.api.Assertions.assertThat;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.ALPHA;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.DELTA;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.league.management.ManagementSeasons;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;

class LeaderBeatenRuleTest {

    private static final double SURPRISE = 0.5;
    private static final double LEAGUE_FACTOR = 1.0;
    private static final double CUP_FACTOR = 2.0;
    private static final ClosingSwingProfile CLOSING_SWING = ClosingSwingProfile.defaults();
    private static final PositionUpsetProfile POSITION_UPSET = PositionUpsetProfile.defaults();

    @ParameterizedTest
    @CsvSource({
        "3, 2, 3",
        "3, 2, 6",
        "3, 3, 6",
        "1, 1, 3"
    })
    void theLeaderBeatenByTheUserFarEnoughBelowAndAfterEnoughRoundsGivesAMessage(int minGap, int minRounds,
            int closedRounds) {
        LeaderBeatenRule rule = ruleOf(minGap, minRounds);
        Season season = userOfDeltaWinsRound(closedRounds);

        Optional<ManagementMessage> message = rule.ofLastClosedRound(season, DELTA);

        ManagementMessage expected = new ManagementMessage(ManagementMessageReason.LEADER_BEATEN,
                List.of(ALPHA, "1", "0"));
        assertThat(message).contains(expected);
    }

    @ParameterizedTest
    @CsvSource({
        "4, 2, 3, 1, 0",
        "3, 3, 3, 1, 0",
        "3, 2, 3, 0, 0",
        "3, 2, 3, 0, 1",
        "3, 2, 4, 1, 0",
        "3, 2, 6, 0, 0",
        "3, 2, 6, 0, 1"
    })
    void withoutAllTheConditionsOfTheLeaderBeatenThereIsNoMessage(int minGap, int minRounds, int closedRounds,
            int userGoals, int opponentGoals) {
        LeaderBeatenRule rule = ruleOf(minGap, minRounds);
        League league = ManagementSeasons.singleSeriesLeague(DELTA);
        Season season = ManagementMessageSeasons.afterRoundOfUserResult(league, closedRounds, userGoals,
                opponentGoals);

        Optional<ManagementMessage> message = rule.ofLastClosedRound(season, DELTA);

        assertThat(message).isEmpty();
    }

    private Season userOfDeltaWinsRound(int closedRounds) {
        League league = ManagementSeasons.singleSeriesLeague(DELTA);
        return ManagementMessageSeasons.afterRoundOfUserResult(league, closedRounds, 1, 0);
    }

    private LeaderBeatenRule ruleOf(int minGap, int minRounds) {
        ManagementMessageProfile messageProfile = new ManagementMessageProfile(SURPRISE, LEAGUE_FACTOR, CUP_FACTOR,
                minGap, minRounds, CLOSING_SWING, POSITION_UPSET);
        StandingsCalculator standingsCalculator = new StandingsCalculator();
        return new LeaderBeatenRule(standingsCalculator, messageProfile);
    }
}

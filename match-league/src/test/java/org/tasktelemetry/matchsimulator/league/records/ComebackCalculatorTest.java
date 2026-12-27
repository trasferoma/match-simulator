package org.tasktelemetry.matchsimulator.league.records;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.engine.MatchSide;

class ComebackCalculatorTest {

    private final ComebackCalculator calculator = new ComebackCalculator();

    @ParameterizedTest
    @CsvSource({
            "AAFFF, 2, 0",
            "FFAA, 0, 2",
            "AFFA, 1, 1",
            "AAF, 0, 0",
            "FFA, 0, 0"
    })
    void comebacksFollowTheOrderOfTheGoals(String goals, int made, int conceded) {
        RecordMatches match = RecordMatches.userAway().goals(goals);

        Comebacks comebacks = calculator.comebacksOf(match.summary(), MatchSide.AWAY);

        assertThat(comebacks).isEqualTo(new Comebacks(made, conceded));
    }

    @Test
    void aSuspendedMatchHasNoComebacks() {
        RecordMatches match = RecordMatches.userAtHome().goals("AAFFF").suspended(3, 0);

        Comebacks comebacks = calculator.comebacksOf(match.summary(), MatchSide.HOME);

        assertThat(comebacks).isEqualTo(Comebacks.none());
    }

    @Test
    void aMatchDecidedOnShootoutIsADrawForTheComebacks() {
        RecordMatches match = RecordMatches.userAtHome().inCup().goals("AF").lostOnShootout();

        Comebacks comebacks = calculator.comebacksOf(match.summary(), MatchSide.HOME);

        assertThat(comebacks).isEqualTo(new Comebacks(1, 0));
    }
}

package org.tasktelemetry.matchsimulator.league.records;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.tasktelemetry.matchsimulator.league.simulation.MatchCompetition;

class PlayedResultTest {

    @ParameterizedTest
    @MethodSource("matchesAndTheirResults")
    void theResultIsSeenFromTheUserSide(RecordMatches match, PlayedResult expected) {
        PlayedResult result = PlayedResult.of(match.userMatch(), match.summary());

        assertThat(result).isEqualTo(expected);
    }

    private static Stream<Arguments> matchesAndTheirResults() {
        Optional<Boolean> noShootout = Optional.empty();
        return Stream.of(
                Arguments.of(RecordMatches.userAtHome().goals("FFA"),
                        new PlayedResult(2, 1, true, MatchCompetition.LEAGUE, noShootout)),
                Arguments.of(RecordMatches.userAway().goals("FFA"),
                        new PlayedResult(2, 1, false, MatchCompetition.LEAGUE, noShootout)),
                Arguments.of(RecordMatches.userAway().goals("F").suspended(0, 3),
                        new PlayedResult(0, 3, false, MatchCompetition.LEAGUE, noShootout)),
                Arguments.of(RecordMatches.userAtHome().inCup().goals("FA").wonOnShootout(),
                        new PlayedResult(1, 1, true, MatchCompetition.CUP, Optional.of(true))),
                Arguments.of(RecordMatches.userAway().inCup().goals("FA").lostOnShootout(),
                        new PlayedResult(1, 1, false, MatchCompetition.CUP, Optional.of(false))));
    }
}

package org.tasktelemetry.matchsimulator.calibration.evolution;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.calibration.evolution.RoundVoteReader.RoundVote;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.summary.MatchRatings;
import org.tasktelemetry.matchsimulator.summary.PlayerRating;

class RoundVoteReaderTest {

    private static final PlayerKey ROSSI = new PlayerKey("Alfa", "Rossi");
    private static final PlayerKey BIANCHI = new PlayerKey("Beta", "Bianchi");

    private final RoundVoteReader reader = new RoundVoteReader();

    @Test
    void theFirstRoundGivesTheRatingOfEveryPlayerWhoPlayed() {
        RatingLedger afterTheRound = RatingLedger.EMPTY.withMatch(firstMatch());

        List<RoundVote> votes = reader.votesOf(RatingLedger.EMPTY, afterTheRound);

        assertThat(votes).containsExactly(new RoundVote(ROSSI, 70), new RoundVote(BIANCHI, 55));
    }

    @Test
    void aLaterRoundGivesTheRatingOfThatMatchAndNotTheSeasonAverage() {
        RatingLedger afterTheFirstRound = RatingLedger.EMPTY.withMatch(firstMatch());
        RatingLedger afterTheSecondRound = afterTheFirstRound.withMatch(secondMatch());

        List<RoundVote> votes = reader.votesOf(afterTheFirstRound, afterTheSecondRound);

        assertThat(afterTheSecondRound.performanceOf(ROSSI).orElseThrow().averageTenths()).isNotEqualTo(60);
        assertThat(votes).containsExactly(new RoundVote(ROSSI, 60));
    }

    @Test
    void aRoundWithoutNewMatchesGivesNoVotes() {
        RatingLedger ledger = RatingLedger.EMPTY.withMatch(firstMatch());

        List<RoundVote> votes = reader.votesOf(ledger, ledger);

        assertThat(votes).isEmpty();
    }

    private MatchRatings firstMatch() {
        PlayerRating rossi = new PlayerRating("Alfa", "Rossi", Role.FORWARD, 90, 70);
        PlayerRating bianchi = new PlayerRating("Beta", "Bianchi", Role.DEFENDER, 60, 55);
        return new MatchRatings(List.of(rossi), List.of(bianchi));
    }

    private MatchRatings secondMatch() {
        PlayerRating rossi = new PlayerRating("Alfa", "Rossi", Role.FORWARD, 45, 60);
        return new MatchRatings(List.of(rossi), List.of());
    }
}

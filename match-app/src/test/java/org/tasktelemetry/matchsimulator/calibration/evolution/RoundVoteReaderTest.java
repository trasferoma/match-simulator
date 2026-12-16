package org.tasktelemetry.matchsimulator.calibration.evolution;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.calibration.evolution.RoundVoteReader.RoundVote;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;
import org.tasktelemetry.matchsimulator.summary.PlayerRating;

class RoundVoteReaderTest {

    private static final PlayerId ROSSI = PlayerId.of(1);
    private static final PlayerId BIANCHI = PlayerId.of(2);

    private final RoundVoteReader reader = new RoundVoteReader();

    @Test
    void theFirstRoundGivesTheRatingOfEveryPlayerWhoPlayed() {
        RatingLedger afterTheRound = ledgerOf(RatingLedger.EMPTY, firstMatch());

        List<RoundVote> votes = reader.votesOf(RatingLedger.EMPTY, afterTheRound);

        assertThat(votes).containsExactly(new RoundVote(ROSSI, 70), new RoundVote(BIANCHI, 55));
    }

    @Test
    void aLaterRoundGivesTheRatingOfThatMatchAndNotTheSeasonAverage() {
        RatingLedger afterTheFirstRound = ledgerOf(RatingLedger.EMPTY, firstMatch());
        RatingLedger afterTheSecondRound = ledgerOf(afterTheFirstRound, secondMatch());

        List<RoundVote> votes = reader.votesOf(afterTheFirstRound, afterTheSecondRound);

        assertThat(afterTheSecondRound.performanceOf(ROSSI).orElseThrow().averageTenths()).isNotEqualTo(60);
        assertThat(votes).containsExactly(new RoundVote(ROSSI, 60));
    }

    @Test
    void aRoundWithoutNewMatchesGivesNoVotes() {
        RatingLedger ledger = ledgerOf(RatingLedger.EMPTY, firstMatch());

        List<RoundVote> votes = reader.votesOf(ledger, ledger);

        assertThat(votes).isEmpty();
    }

    private RatingLedger ledgerOf(RatingLedger base, Map<PlayerId, PlayerRating> match) {
        RatingLedger updated = base;
        for (Map.Entry<PlayerId, PlayerRating> entry : match.entrySet()) {
            SeasonPerformance singleMatch = SeasonPerformance.ofMatch(entry.getValue());
            updated = updated.withPerformance(entry.getKey(), singleMatch);
        }
        return updated;
    }

    private Map<PlayerId, PlayerRating> firstMatch() {
        PlayerRating rossi = new PlayerRating("Alfa", "Rossi", Role.FORWARD, 90, 70);
        PlayerRating bianchi = new PlayerRating("Beta", "Bianchi", Role.DEFENDER, 60, 55);
        return Map.of(ROSSI, rossi, BIANCHI, bianchi);
    }

    private Map<PlayerId, PlayerRating> secondMatch() {
        PlayerRating rossi = new PlayerRating("Alfa", "Rossi", Role.FORWARD, 45, 60);
        return Map.of(ROSSI, rossi);
    }
}

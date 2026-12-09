package org.tasktelemetry.matchsimulator.calibration.evolution;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;

public final class RoundVoteReader {

    public record RoundVote(PlayerKey key, int ratingTenths) {

        public RoundVote {
            Objects.requireNonNull(key, "vote key must not be null");
        }
    }

    public List<RoundVote> votesOf(RatingLedger before, RatingLedger after) {
        Objects.requireNonNull(before, "ledger before the round must not be null");
        Objects.requireNonNull(after, "ledger after the round must not be null");
        List<RoundVote> votes = new ArrayList<>();
        for (Map.Entry<PlayerKey, SeasonPerformance> entry : after.entries().entrySet()) {
            Optional<RoundVote> vote = voteOf(entry.getKey(), entry.getValue(), before);
            if (vote.isPresent()) {
                RoundVote roundVote = vote.get();
                votes.add(roundVote);
            }
        }
        return votes;
    }

    private Optional<RoundVote> voteOf(PlayerKey key, SeasonPerformance current, RatingLedger before) {
        Optional<SeasonPerformance> previous = before.performanceOf(key);
        if (previous.isEmpty()) {
            RoundVote firstVote = voteFrom(key, current);
            return Optional.of(firstVote);
        }
        SeasonPerformance previousPerformance = previous.get();
        return voteSince(key, current, previousPerformance);
    }

    private Optional<RoundVote> voteSince(PlayerKey key, SeasonPerformance current, SeasonPerformance previous) {
        int playedMatches = current.matches() - previous.matches();
        if (playedMatches == 0) {
            return Optional.empty();
        }
        int playedMinutes = current.minutes() - previous.minutes();
        long playedRatingMinutes = current.ratingMinutesSum() - previous.ratingMinutesSum();
        SeasonPerformance played = new SeasonPerformance(playedMatches, playedMinutes, playedRatingMinutes);
        RoundVote vote = voteFrom(key, played);
        return Optional.of(vote);
    }

    private RoundVote voteFrom(PlayerKey key, SeasonPerformance performance) {
        int ratingTenths = performance.averageTenths();
        return new RoundVote(key, ratingTenths);
    }
}

package org.tasktelemetry.matchsimulator.calibration.evolution;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;

public final class RoundVoteReader {

    public record RoundVote(PlayerId id, int ratingTenths) {

        public RoundVote {
            Objects.requireNonNull(id, "vote player id must not be null");
        }
    }

    public List<RoundVote> votesOf(RatingLedger before, RatingLedger after) {
        Objects.requireNonNull(before, "ledger before the round must not be null");
        Objects.requireNonNull(after, "ledger after the round must not be null");
        List<RoundVote> votes = new ArrayList<>();
        for (Map.Entry<PlayerId, SeasonPerformance> entry : after.entries().entrySet()) {
            Optional<RoundVote> vote = voteOf(entry.getKey(), entry.getValue(), before);
            if (vote.isPresent()) {
                RoundVote roundVote = vote.get();
                votes.add(roundVote);
            }
        }
        return votes;
    }

    private Optional<RoundVote> voteOf(PlayerId id, SeasonPerformance current, RatingLedger before) {
        Optional<SeasonPerformance> previous = before.performanceOf(id);
        if (previous.isEmpty()) {
            RoundVote firstVote = voteFrom(id, current);
            return Optional.of(firstVote);
        }
        SeasonPerformance previousPerformance = previous.get();
        return voteSince(id, current, previousPerformance);
    }

    private Optional<RoundVote> voteSince(PlayerId id, SeasonPerformance current, SeasonPerformance previous) {
        int playedMatches = current.matches() - previous.matches();
        if (playedMatches == 0) {
            return Optional.empty();
        }
        int playedMinutes = current.minutes() - previous.minutes();
        long playedRatingMinutes = current.ratingMinutesSum() - previous.ratingMinutesSum();
        SeasonPerformance played = new SeasonPerformance(playedMatches, playedMinutes, playedRatingMinutes);
        RoundVote vote = voteFrom(id, played);
        return Optional.of(vote);
    }

    private RoundVote voteFrom(PlayerId id, SeasonPerformance performance) {
        int ratingTenths = performance.averageTenths();
        return new RoundVote(id, ratingTenths);
    }
}

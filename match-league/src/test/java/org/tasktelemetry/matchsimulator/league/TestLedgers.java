package org.tasktelemetry.matchsimulator.league;

import java.util.List;

import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;
import org.tasktelemetry.matchsimulator.league.tally.SeasonTally;
import org.tasktelemetry.matchsimulator.league.tally.TallyLedger;
import org.tasktelemetry.matchsimulator.summary.MatchRatings;
import org.tasktelemetry.matchsimulator.summary.MatchTallies;
import org.tasktelemetry.matchsimulator.summary.PlayerRating;
import org.tasktelemetry.matchsimulator.summary.PlayerTally;

public final class TestLedgers {

    private TestLedgers() {
    }

    public static RatingLedger withMatch(League league, RatingLedger ledger, MatchRatings match) {
        RatingLedger withHome = withSide(league, ledger, match.home());
        return withSide(league, withHome, match.away());
    }

    public static RatingLedger ratingsOfMatch(League league, MatchRatings match) {
        return withMatch(league, RatingLedger.EMPTY, match);
    }

    public static TallyLedger withTally(League league, TallyLedger ledger, PlayerTally tally) {
        PlayerId id = league.idOf(tally.teamName(), tally.playerName());
        SeasonTally singleMatch = SeasonTally.ofMatch(tally);
        return ledger.withTally(id, singleMatch);
    }

    public static TallyLedger talliesOfMatch(League league, MatchTallies match) {
        TallyLedger ledger = TallyLedger.EMPTY;
        for (PlayerTally tally : match.home()) {
            ledger = withTally(league, ledger, tally);
        }
        for (PlayerTally tally : match.away()) {
            ledger = withTally(league, ledger, tally);
        }
        return ledger;
    }

    private static RatingLedger withSide(League league, RatingLedger ledger, List<PlayerRating> side) {
        RatingLedger updated = ledger;
        for (PlayerRating rating : side) {
            PlayerId id = league.idOf(rating.teamName(), rating.playerName());
            SeasonPerformance singleMatch = SeasonPerformance.ofMatch(rating);
            updated = updated.withPerformance(id, singleMatch);
        }
        return updated;
    }
}

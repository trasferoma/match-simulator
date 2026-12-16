package org.tasktelemetry.matchsimulator.league.leaders;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.tally.SeasonTally;
import org.tasktelemetry.matchsimulator.league.tally.TallyLedger;

public final class GoalkeepersRanker {

    private static final long PERCENT_DIVISOR = 100L;
    private static final long AT_LEAST_ONE_MINUTE = 1L;

    private static final Comparator<SeasonTally> LOWEST_CONCEDED_RATE_FIRST = GoalkeepersRanker::compareConcededRate;
    private static final Comparator<SeasonTally> MOST_GOALKEEPER_MINUTES_FIRST = Comparator
            .comparingInt(SeasonTally::goalkeeperMinutes)
            .reversed();
    private static final Comparator<TalliedPlayer> RANKING_ORDER = Comparator
            .comparing(TalliedPlayer::tally, LOWEST_CONCEDED_RATE_FIRST)
            .thenComparing(TalliedPlayer::tally, MOST_GOALKEEPER_MINUTES_FIRST)
            .thenComparing(TalliedPlayer::player);

    private final TalliedPlayersFinder finder = new TalliedPlayersFinder();
    private final LeadersProfile profile;

    public GoalkeepersRanker(LeadersProfile profile) {
        this.profile = Objects.requireNonNull(profile, "leaders profile must not be null");
    }

    public List<GoalkeeperRow> rank(TallyLedger ledger, LeagueGroup group, int closedRounds) {
        Objects.requireNonNull(ledger, "ledger must not be null");
        Objects.requireNonNull(group, "group must not be null");
        requireNotNegativeClosedRounds(closedRounds);
        long minimumMinutes = minimumGoalkeeperMinutes(closedRounds);
        List<TalliedPlayer> goalkeepers = goalkeepersOf(ledger, group, minimumMinutes);
        return toRows(goalkeepers);
    }

    private long minimumGoalkeeperMinutes(int closedRounds) {
        long roundsMinutes = (long) closedRounds * profile.minutesPerRound();
        long scaledByPercent = roundsMinutes * profile.goalkeeperMinimumMinutesPercent() / PERCENT_DIVISOR;
        return Math.max(AT_LEAST_ONE_MINUTE, scaledByPercent);
    }

    private List<TalliedPlayer> goalkeepersOf(TallyLedger ledger, LeagueGroup group, long minimumMinutes) {
        List<TalliedPlayer> talliedPlayers = finder.findIn(ledger, group);
        return talliedPlayers.stream()
                .filter(talliedPlayer -> talliedPlayer.tally().goalkeeperMinutes() >= minimumMinutes)
                .sorted(RANKING_ORDER)
                .toList();
    }

    private List<GoalkeeperRow> toRows(List<TalliedPlayer> ordered) {
        List<GoalkeeperRow> rows = new ArrayList<>();
        for (int slot = 0; slot < ordered.size(); slot++) {
            int position = slot + 1;
            TalliedPlayer talliedPlayer = ordered.get(slot);
            GoalkeeperRow row = rowAt(position, talliedPlayer);
            rows.add(row);
        }
        return List.copyOf(rows);
    }

    private GoalkeeperRow rowAt(int position, TalliedPlayer talliedPlayer) {
        SeasonTally tally = talliedPlayer.tally();
        int concededPer90Hundredths = GoalkeeperRow.concededPer90Hundredths(tally.goalsConceded(),
                tally.goalkeeperMinutes());
        return new GoalkeeperRow(position, talliedPlayer.id(), talliedPlayer.player(), tally.goalsConceded(),
                tally.goalkeeperMinutes(), concededPer90Hundredths, tally.matches());
    }

    private static int compareConcededRate(SeasonTally first, SeasonTally second) {
        long firstCrossProduct = (long) first.goalsConceded() * second.goalkeeperMinutes();
        long secondCrossProduct = (long) second.goalsConceded() * first.goalkeeperMinutes();
        return Long.compare(firstCrossProduct, secondCrossProduct);
    }

    private static void requireNotNegativeClosedRounds(int closedRounds) {
        if (closedRounds < 0) {
            throw new IllegalArgumentException("closed rounds must not be negative, was " + closedRounds);
        }
    }
}

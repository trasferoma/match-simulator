package org.tasktelemetry.matchsimulator.league.leaders;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.tally.SeasonTally;
import org.tasktelemetry.matchsimulator.league.tally.TallyLedger;

public final class GoalkeepersRanker {

    private static final long PERCENT_DIVISOR = 100L;
    private static final long AT_LEAST_ONE_MINUTE = 1L;

    private static final Comparator<SeasonTally> LOWEST_CONCEDED_RATE_FIRST = GoalkeepersRanker::compareConcededRate;
    private static final Comparator<SeasonTally> MOST_GOALKEEPER_MINUTES_FIRST = Comparator
            .comparingInt(SeasonTally::goalkeeperMinutes)
            .reversed();
    private static final Comparator<Map.Entry<PlayerKey, SeasonTally>> RANKING_ORDER = Comparator
            .comparing(Map.Entry<PlayerKey, SeasonTally>::getValue, LOWEST_CONCEDED_RATE_FIRST)
            .thenComparing(Map.Entry::getValue, MOST_GOALKEEPER_MINUTES_FIRST)
            .thenComparing(Map.Entry::getKey);

    private final LeadersProfile profile;

    public GoalkeepersRanker(LeadersProfile profile) {
        this.profile = Objects.requireNonNull(profile, "leaders profile must not be null");
    }

    public List<GoalkeeperRow> rank(TallyLedger ledger, LeagueGroup group, int closedRounds) {
        Objects.requireNonNull(ledger, "ledger must not be null");
        Objects.requireNonNull(group, "group must not be null");
        requireNotNegativeClosedRounds(closedRounds);
        long minimumMinutes = minimumGoalkeeperMinutes(closedRounds);
        List<Map.Entry<PlayerKey, SeasonTally>> goalkeepers = goalkeepersOf(ledger, group, minimumMinutes);
        return toRows(goalkeepers);
    }

    private long minimumGoalkeeperMinutes(int closedRounds) {
        long roundsMinutes = (long) closedRounds * profile.minutesPerRound();
        long scaledByPercent = roundsMinutes * profile.goalkeeperMinimumMinutesPercent() / PERCENT_DIVISOR;
        return Math.max(AT_LEAST_ONE_MINUTE, scaledByPercent);
    }

    private List<Map.Entry<PlayerKey, SeasonTally>> goalkeepersOf(TallyLedger ledger, LeagueGroup group,
            long minimumMinutes) {
        List<String> teamNames = group.teamNames();
        return ledger.entries().entrySet().stream()
                .filter(entry -> teamNames.contains(entry.getKey().teamName()))
                .filter(entry -> entry.getValue().goalkeeperMinutes() >= minimumMinutes)
                .sorted(RANKING_ORDER)
                .toList();
    }

    private List<GoalkeeperRow> toRows(List<Map.Entry<PlayerKey, SeasonTally>> ordered) {
        List<GoalkeeperRow> rows = new ArrayList<>();
        for (int slot = 0; slot < ordered.size(); slot++) {
            int position = slot + 1;
            Map.Entry<PlayerKey, SeasonTally> entry = ordered.get(slot);
            GoalkeeperRow row = rowAt(position, entry);
            rows.add(row);
        }
        return List.copyOf(rows);
    }

    private GoalkeeperRow rowAt(int position, Map.Entry<PlayerKey, SeasonTally> entry) {
        SeasonTally tally = entry.getValue();
        int concededPer90Hundredths = GoalkeeperRow.concededPer90Hundredths(tally.goalsConceded(),
                tally.goalkeeperMinutes());
        return new GoalkeeperRow(position, entry.getKey(), tally.goalsConceded(), tally.goalkeeperMinutes(),
                concededPer90Hundredths, tally.matches());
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

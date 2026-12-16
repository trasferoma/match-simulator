package org.tasktelemetry.matchsimulator.league.leaders;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.tally.SeasonTally;
import org.tasktelemetry.matchsimulator.league.tally.TallyLedger;

public final class ScorersRanker {

    private static final Comparator<SeasonTally> MOST_GOALS_FIRST = Comparator
            .comparingInt(SeasonTally::goals)
            .reversed();
    private static final Comparator<SeasonTally> FEWEST_MINUTES_FIRST = Comparator.comparingInt(SeasonTally::minutes);
    private static final Comparator<TalliedPlayer> RANKING_ORDER = Comparator
            .comparing(TalliedPlayer::tally, MOST_GOALS_FIRST)
            .thenComparing(TalliedPlayer::tally, FEWEST_MINUTES_FIRST)
            .thenComparing(TalliedPlayer::player);

    private final TalliedPlayersFinder finder = new TalliedPlayersFinder();

    public ScorersRanker(LeadersProfile profile) {
        Objects.requireNonNull(profile, "leaders profile must not be null");
    }

    public List<ScorerRow> rank(TallyLedger ledger, LeagueGroup group) {
        Objects.requireNonNull(ledger, "ledger must not be null");
        Objects.requireNonNull(group, "group must not be null");
        List<TalliedPlayer> scorers = scorersOf(ledger, group);
        return toRows(scorers);
    }

    private List<TalliedPlayer> scorersOf(TallyLedger ledger, LeagueGroup group) {
        List<TalliedPlayer> talliedPlayers = finder.findIn(ledger, group);
        return talliedPlayers.stream()
                .filter(talliedPlayer -> talliedPlayer.tally().goals() >= 1)
                .sorted(RANKING_ORDER)
                .toList();
    }

    private List<ScorerRow> toRows(List<TalliedPlayer> ordered) {
        List<ScorerRow> rows = new ArrayList<>();
        for (int slot = 0; slot < ordered.size(); slot++) {
            int position = slot + 1;
            TalliedPlayer talliedPlayer = ordered.get(slot);
            ScorerRow row = rowAt(position, talliedPlayer);
            rows.add(row);
        }
        return List.copyOf(rows);
    }

    private ScorerRow rowAt(int position, TalliedPlayer talliedPlayer) {
        SeasonTally tally = talliedPlayer.tally();
        return new ScorerRow(position, talliedPlayer.id(), talliedPlayer.player(), tally.goals(), tally.minutes(),
                tally.matches());
    }
}

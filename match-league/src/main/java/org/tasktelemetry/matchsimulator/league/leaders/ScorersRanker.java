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

public final class ScorersRanker {

    private static final Comparator<SeasonTally> MOST_GOALS_FIRST = Comparator
            .comparingInt(SeasonTally::goals)
            .reversed();
    private static final Comparator<SeasonTally> FEWEST_MINUTES_FIRST = Comparator.comparingInt(SeasonTally::minutes);
    private static final Comparator<Map.Entry<PlayerKey, SeasonTally>> RANKING_ORDER = Comparator
            .comparing(Map.Entry<PlayerKey, SeasonTally>::getValue, MOST_GOALS_FIRST)
            .thenComparing(Map.Entry::getValue, FEWEST_MINUTES_FIRST)
            .thenComparing(Map.Entry::getKey);

    public ScorersRanker(LeadersProfile profile) {
        Objects.requireNonNull(profile, "leaders profile must not be null");
    }

    public List<ScorerRow> rank(TallyLedger ledger, LeagueGroup group) {
        Objects.requireNonNull(ledger, "ledger must not be null");
        Objects.requireNonNull(group, "group must not be null");
        List<Map.Entry<PlayerKey, SeasonTally>> scorers = scorersOf(ledger, group);
        return toRows(scorers);
    }

    private List<Map.Entry<PlayerKey, SeasonTally>> scorersOf(TallyLedger ledger, LeagueGroup group) {
        List<String> teamNames = group.teamNames();
        return ledger.entries().entrySet().stream()
                .filter(entry -> teamNames.contains(entry.getKey().teamName()))
                .filter(entry -> entry.getValue().goals() >= 1)
                .sorted(RANKING_ORDER)
                .toList();
    }

    private List<ScorerRow> toRows(List<Map.Entry<PlayerKey, SeasonTally>> ordered) {
        List<ScorerRow> rows = new ArrayList<>();
        for (int slot = 0; slot < ordered.size(); slot++) {
            int position = slot + 1;
            Map.Entry<PlayerKey, SeasonTally> entry = ordered.get(slot);
            ScorerRow row = rowAt(position, entry);
            rows.add(row);
        }
        return List.copyOf(rows);
    }

    private ScorerRow rowAt(int position, Map.Entry<PlayerKey, SeasonTally> entry) {
        SeasonTally tally = entry.getValue();
        return new ScorerRow(position, entry.getKey(), tally.goals(), tally.minutes(), tally.matches());
    }
}

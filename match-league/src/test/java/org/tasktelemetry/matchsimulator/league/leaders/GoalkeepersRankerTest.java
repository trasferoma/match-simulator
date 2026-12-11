package org.tasktelemetry.matchsimulator.league.leaders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.tally.SeasonTally;
import org.tasktelemetry.matchsimulator.league.tally.TallyLedger;

class GoalkeepersRankerTest {

    private static final int FULL_SEASON_ROUNDS = 38;
    private static final LeagueGroup FIRST_GROUP = TestSquads.groupOfFour("Serie A", 1, "Reds", "Blues", "Greens",
            "Yellows");

    private final GoalkeepersRanker ranker = new GoalkeepersRanker(LeadersProfile.defaults());
    private final Map<PlayerKey, SeasonTally> entries = new TreeMap<>();

    private void keep(String team, String player, int goalkeeperMinutes, int goalsConceded) {
        SeasonTally tally = new SeasonTally(10, goalkeeperMinutes, 0, goalkeeperMinutes, goalsConceded);
        entries.put(new PlayerKey(team, player), tally);
    }

    private List<GoalkeeperRow> rank(LeagueGroup group, int closedRounds) {
        TallyLedger ledger = TallyLedger.of(entries);
        return ranker.rank(ledger, group, closedRounds);
    }

    private static List<String> playerNames(List<GoalkeeperRow> rows) {
        return rows.stream()
                .map(row -> row.player().playerName())
                .toList();
    }

    @Test
    void theValueIsPer90MinutesInHundredths() {
        keep("Reds", "Rossi", 1980, 24);

        List<GoalkeeperRow> rows = rank(FIRST_GROUP, 22);

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).concededPer90Hundredths()).isEqualTo(109);
        assertThat(rows.get(0).goalsConceded()).isEqualTo(24);
        assertThat(rows.get(0).goalkeeperMinutes()).isEqualTo(1980);
        assertThat(rows.get(0).matches()).isEqualTo(10);
        assertThat(rows.get(0).position()).isEqualTo(1);
    }

    @Test
    void theValueRoundsHalfUp() {
        keep("Reds", "Rossi", 3600, 1);

        assertThat(rank(FIRST_GROUP, 10).get(0).concededPer90Hundredths()).isEqualTo(3);
    }

    @Test
    void aGoalkeeperWhoConcededNothingHasValueZeroAndLeads() {
        keep("Reds", "Rossi", 1800, 10);
        keep("Blues", "Verdi", 1000, 0);

        List<GoalkeeperRow> rows = rank(FIRST_GROUP, 10);

        assertThat(playerNames(rows)).containsExactly("Verdi", "Rossi");
        assertThat(rows.get(0).concededPer90Hundredths()).isZero();
    }

    @Test
    void theOrderUsesTheExactFractionEvenWhenTheRoundedValuesCoincide() {
        keep("Reds", "Rossi", 5500, 2);
        keep("Blues", "Verdi", 3000, 1);

        List<GoalkeeperRow> rows = rank(FIRST_GROUP, FULL_SEASON_ROUNDS);

        assertThat(rows).extracting(GoalkeeperRow::concededPer90Hundredths).containsExactly(3, 3);
        assertThat(playerNames(rows)).containsExactly("Verdi", "Rossi");
    }

    @Test
    void anEqualFractionPutsTheMoreMinutesFirst() {
        keep("Blues", "Verdi", 3000, 1);
        keep("Reds", "Rossi", 6000, 2);

        assertThat(playerNames(rank(FIRST_GROUP, FULL_SEASON_ROUNDS))).containsExactly("Rossi", "Verdi");
    }

    @Test
    void anEqualFractionAndEqualMinutesFallBackOnThePlayerKey() {
        keep("Reds", "Zeta", 3000, 1);
        keep("Reds", "Alfa", 3000, 1);
        keep("Blues", "Omega", 3000, 1);

        assertThat(playerNames(rank(FIRST_GROUP, FULL_SEASON_ROUNDS))).containsExactly("Omega", "Alfa", "Zeta");
    }

    @Test
    void theThresholdIsHalfTheMinutesOfTheClosedRoundsAtTheEdge() {
        keep("Reds", "Rossi", 1710, 20);
        keep("Blues", "Verdi", 1709, 20);

        assertThat(playerNames(rank(FIRST_GROUP, FULL_SEASON_ROUNDS))).containsExactly("Rossi");
    }

    @Test
    void withNoClosedRoundsAtLeastOneGoalkeeperMinuteIsNeeded() {
        keep("Reds", "Rossi", 1, 0);
        SeasonTally outfield = new SeasonTally(3, 270, 2, 0, 0);
        entries.put(new PlayerKey("Blues", "Verdi"), outfield);

        assertThat(playerNames(rank(FIRST_GROUP, 0))).containsExactly("Rossi");
    }

    @Test
    void anOutfieldPlayerWithFewMinutesInGoalIsBelowTheThreshold() {
        SeasonTally outfieldWhoWentInGoal = new SeasonTally(30, 2700, 3, 30, 1);
        entries.put(new PlayerKey("Reds", "Rossi"), outfieldWhoWentInGoal);
        keep("Blues", "Verdi", 1800, 20);

        assertThat(playerNames(rank(FIRST_GROUP, 20))).containsExactly("Verdi");
    }

    @Test
    void onlyThePlayersOfTheGroupAreRanked() {
        LeagueGroup secondGroup = TestSquads.groupOfFour("Serie A", 2, "Cyans", "Magentas", "Oranges", "Purples");
        keep("Reds", "Rossi", 1800, 10);
        keep("Cyans", "Neri", 1800, 5);

        assertThat(playerNames(rank(FIRST_GROUP, 10))).containsExactly("Rossi");
        assertThat(playerNames(rank(secondGroup, 10))).containsExactly("Neri");
    }

    @Test
    void theRankingIsEmptyWhenNobodyReachesTheThreshold() {
        keep("Reds", "Rossi", 100, 1);

        assertThat(rank(FIRST_GROUP, FULL_SEASON_ROUNDS)).isEmpty();
    }

    @Test
    void positionsAreConsecutiveFromOne() {
        keep("Reds", "Rossi", 1800, 10);
        keep("Blues", "Verdi", 1800, 20);
        keep("Greens", "Neri", 1800, 30);

        assertThat(rank(FIRST_GROUP, 10)).extracting(GoalkeeperRow::position).containsExactly(1, 2, 3);
    }

    @Test
    void negativeClosedRoundsAreRejected() {
        assertThatThrownBy(() -> ranker.rank(TallyLedger.EMPTY, FIRST_GROUP, -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("closed rounds");
    }

    @Test
    void theRankerRejectsMissingInputs() {
        assertThatThrownBy(() -> ranker.rank(null, FIRST_GROUP, 1)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> ranker.rank(TallyLedger.EMPTY, null, 1)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new GoalkeepersRanker(null)).isInstanceOf(NullPointerException.class);
    }
}

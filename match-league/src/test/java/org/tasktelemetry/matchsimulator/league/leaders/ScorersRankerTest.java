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

class ScorersRankerTest {

    private static final LeagueGroup FIRST_GROUP = TestSquads.groupOfFour("Serie A", 1, "Reds", "Blues", "Greens",
            "Yellows");

    private final ScorersRanker ranker = new ScorersRanker(LeadersProfile.defaults());
    private final Map<PlayerKey, SeasonTally> entries = new TreeMap<>();

    private void score(String team, String player, int goals, int minutes) {
        SeasonTally tally = new SeasonTally(10, minutes, goals, 0, 0);
        entries.put(new PlayerKey(team, player), tally);
    }

    private List<ScorerRow> rank(LeagueGroup group) {
        TallyLedger ledger = TallyLedger.of(entries);
        return ranker.rank(ledger, group);
    }

    private static List<String> playerNames(List<ScorerRow> rows) {
        return rows.stream()
                .map(row -> row.player().playerName())
                .toList();
    }

    @Test
    void ordersByGoalsDescendingWithConsecutivePositions() {
        score("Reds", "Rossi", 5, 900);
        score("Reds", "Bianchi", 3, 900);
        score("Blues", "Verdi", 7, 900);

        List<ScorerRow> rows = rank(FIRST_GROUP);

        assertThat(playerNames(rows)).containsExactly("Verdi", "Rossi", "Bianchi");
        assertThat(rows).extracting(ScorerRow::position).containsExactly(1, 2, 3);
        assertThat(rows).extracting(ScorerRow::goals).containsExactly(7, 5, 3);
    }

    @Test
    void rowsCarryMinutesAndMatches() {
        score("Reds", "Rossi", 5, 810);

        ScorerRow row = rank(FIRST_GROUP).get(0);

        assertThat(row.minutes()).isEqualTo(810);
        assertThat(row.matches()).isEqualTo(10);
    }

    @Test
    void equalGoalsPutTheFewerMinutesFirst() {
        score("Reds", "Rossi", 5, 900);
        score("Blues", "Verdi", 5, 700);

        assertThat(playerNames(rank(FIRST_GROUP))).containsExactly("Verdi", "Rossi");
    }

    @Test
    void equalGoalsAndMinutesFallBackOnThePlayerKey() {
        score("Reds", "Zeta", 5, 900);
        score("Reds", "Alfa", 5, 900);
        score("Blues", "Omega", 5, 900);

        assertThat(playerNames(rank(FIRST_GROUP))).containsExactly("Omega", "Alfa", "Zeta");
    }

    @Test
    void aPlayerWithoutGoalsIsNotRanked() {
        score("Reds", "Rossi", 0, 900);
        score("Reds", "Bianchi", 1, 900);

        assertThat(playerNames(rank(FIRST_GROUP))).containsExactly("Bianchi");
    }

    @Test
    void theRankingIsEmptyWhenNobodyScored() {
        score("Reds", "Rossi", 0, 900);

        assertThat(rank(FIRST_GROUP)).isEmpty();
        assertThat(ranker.rank(TallyLedger.EMPTY, FIRST_GROUP)).isEmpty();
    }

    @Test
    void onlyThePlayersOfTheGroupAreRankedEvenWithTwoGroupsInTheLedger() {
        LeagueGroup secondGroup = TestSquads.groupOfFour("Serie A", 2, "Cyans", "Magentas", "Oranges", "Purples");
        score("Reds", "Rossi", 4, 900);
        score("Cyans", "Neri", 9, 900);

        assertThat(playerNames(rank(FIRST_GROUP))).containsExactly("Rossi");
        assertThat(playerNames(rank(secondGroup))).containsExactly("Neri");
    }

    @Test
    void theRankingIsNotCutToTheShownRows() {
        for (int number = 1; number <= 12; number++) {
            score("Reds", "Player" + number, number, 900);
        }

        assertThat(rank(FIRST_GROUP)).hasSize(12);
    }

    @Test
    void theSameLedgerGivesTheSameRanking() {
        score("Reds", "Rossi", 5, 900);
        score("Blues", "Verdi", 5, 900);

        assertThat(rank(FIRST_GROUP)).isEqualTo(rank(FIRST_GROUP));
    }

    @Test
    void theRankerRejectsMissingInputs() {
        assertThatThrownBy(() -> ranker.rank(null, FIRST_GROUP)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> ranker.rank(TallyLedger.EMPTY, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ScorersRanker(null)).isInstanceOf(NullPointerException.class);
    }
}

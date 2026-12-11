package org.tasktelemetry.matchsimulator.league.leaders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.tally.SeasonTally;
import org.tasktelemetry.matchsimulator.league.tally.TallyLedger;

class PodiumSelectorTest {

    private static final int CLOSED_ROUNDS = 6;
    private static final LeagueGroup FIRST_GROUP = TestSquads.groupOfFour("Serie A", 1, "Reds", "Blues", "Greens",
            "Yellows");
    private static final LeagueGroup SECOND_GROUP = TestSquads.groupOfFour("Serie A", 2, "Cyans", "Magentas",
            "Oranges", "Purples");
    private static final LeagueGroup THIRD_GROUP = TestSquads.groupOfFour("Serie B", 1, "Golds", "Silvers",
            "Bronzes", "Irons");
    private static final League LEAGUE = new League(1L, List.of(FIRST_GROUP, SECOND_GROUP, THIRD_GROUP), null);

    private final PodiumSelector selector = PodiumSelector.standard();
    private final Map<PlayerKey, SeasonTally> entries = new TreeMap<>();

    private void score(String team, String player, int goals) {
        SeasonTally tally = new SeasonTally(6, 540, goals, 0, 0);
        entries.put(new PlayerKey(team, player), tally);
    }

    private void keep(String team, String player, int goalsConceded) {
        SeasonTally tally = new SeasonTally(6, 540, 0, 540, goalsConceded);
        entries.put(new PlayerKey(team, player), tally);
    }

    private SeasonPodiums select() {
        TallyLedger ledger = TallyLedger.of(entries);
        return selector.select(LEAGUE, ledger, CLOSED_ROUNDS);
    }

    @Test
    void takesThreePlacesPerRankingFromEachGroup() {
        score("Reds", "Rossi", 9);
        score("Reds", "Bianchi", 7);
        score("Blues", "Verdi", 5);
        score("Greens", "Neri", 3);
        keep("Reds", "Portiere1", 2);
        keep("Blues", "Portiere2", 4);
        keep("Greens", "Portiere3", 6);
        keep("Yellows", "Portiere4", 8);

        GroupPodium podium = select().podiumOf("Serie A", 1).orElseThrow();

        assertThat(podium.scorers()).extracting(row -> row.player().playerName())
                .containsExactly("Rossi", "Bianchi", "Verdi");
        assertThat(podium.goalkeepers()).extracting(row -> row.player().playerName())
                .containsExactly("Portiere1", "Portiere2", "Portiere3");
    }

    @Test
    void takesFewerPlacesWhenFewerPlayersQualify() {
        score("Cyans", "Neri", 4);
        score("Magentas", "Rossi", 2);
        keep("Cyans", "Portiere", 3);

        GroupPodium podium = select().podiumOf("Serie A", 2).orElseThrow();

        assertThat(podium.scorers()).hasSize(2);
        assertThat(podium.goalkeepers()).hasSize(1);
    }

    @Test
    void aGroupWithEmptyRankingsGetsAnEmptyPodium() {
        score("Reds", "Rossi", 4);

        GroupPodium podium = select().podiumOf("Serie B", 1).orElseThrow();

        assertThat(podium.scorers()).isEmpty();
        assertThat(podium.goalkeepers()).isEmpty();
    }

    @Test
    void keepsTheOrderOfTheGroupsOfTheLeague() {
        SeasonPodiums podiums = select();

        assertThat(podiums.groups()).extracting(GroupPodium::division, GroupPodium::index)
                .containsExactly(
                        tuple("Serie A", 1),
                        tuple("Serie A", 2),
                        tuple("Serie B", 1));
    }

    @Test
    void doesNotMixPlayersOfDifferentGroups() {
        score("Reds", "Rossi", 4);
        score("Golds", "Neri", 8);

        SeasonPodiums podiums = select();

        assertThat(podiums.podiumOf("Serie A", 1).orElseThrow().scorers()).hasSize(1);
        assertThat(podiums.podiumOf("Serie B", 1).orElseThrow().scorers().get(0).player().playerName())
                .isEqualTo("Neri");
    }

    @Test
    void aSmallerProfileShrinksThePodium() {
        LeadersProfile twoPlaces = new LeadersProfile(2, 10, 50, 90);
        PodiumSelector narrow = new PodiumSelector(new ScorersRanker(twoPlaces), new GoalkeepersRanker(twoPlaces),
                twoPlaces);
        score("Reds", "Rossi", 9);
        score("Reds", "Bianchi", 7);
        score("Blues", "Verdi", 5);

        TallyLedger ledger = TallyLedger.of(entries);
        GroupPodium podium = narrow.select(LEAGUE, ledger, CLOSED_ROUNDS).podiumOf("Serie A", 1).orElseThrow();

        assertThat(podium.scorers()).hasSize(2);
    }

    @Test
    void rejectsMissingInputs() {
        assertThatThrownBy(() -> selector.select(null, TallyLedger.EMPTY, 1))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> selector.select(LEAGUE, null, 1)).isInstanceOf(NullPointerException.class);
    }
}

package org.tasktelemetry.matchsimulator.league.cup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.seed.MatchSeedDeriver;

class CupDrawerTest {

    private static final long LEAGUE_SEED = 20261209L;

    private final MatchSeedDeriver seeds = new MatchSeedDeriver();
    private final CupDrawer drawer = new CupDrawer(seeds);

    @Test
    void sixtySurvivorsPlayTwentyEightTiesAndFourTeamsPassTheTurn() {
        CupDraw draw = drawer.draw(LEAGUE_SEED, 1, survivors(60));

        assertThat(draw.ties()).hasSize(28);
        assertThat(draw.byes()).hasSize(4);
    }

    @Test
    void aPowerOfTwoOfSurvivorsAllPlay() {
        CupDraw draw = drawer.draw(LEAGUE_SEED, 2, survivors(32));

        assertThat(draw.ties()).hasSize(16);
        assertThat(draw.byes()).isEmpty();
    }

    @Test
    void threeSurvivorsPlayOneTieAndOneTeamPassesTheTurn() {
        CupDraw draw = drawer.draw(LEAGUE_SEED, 1, survivors(3));

        assertThat(draw.ties()).hasSize(1);
        assertThat(draw.byes()).hasSize(1);
    }

    @Test
    void theTieOfATeamIsFoundByItsIndexAndATeamThatPassesTheTurnHasNone() {
        CupDraw draw = drawer.draw(LEAGUE_SEED, 1, survivors(3));
        Fixture tie = draw.ties().get(0);

        assertThat(draw.tieIndexOf(tie.home())).hasValue(0);
        assertThat(draw.tieIndexOf(tie.away())).hasValue(0);
        assertThat(draw.tieIndexOf(draw.byes().get(0))).isEmpty();
    }

    @Test
    void twoSurvivorsPlayTheFinal() {
        CupDraw draw = drawer.draw(LEAGUE_SEED, 6, survivors(2));

        assertThat(draw.ties()).hasSize(1);
        assertThat(draw.byes()).isEmpty();
    }

    @Test
    void theDrawCarriesTheTurn() {
        CupDraw draw = drawer.draw(LEAGUE_SEED, 4, survivors(8));

        assertThat(draw.turn()).isEqualTo(4);
    }

    @Test
    void everySurvivorAppearsExactlyOnceBetweenTiesAndByes() {
        List<String> survivors = survivors(60);

        CupDraw draw = drawer.draw(LEAGUE_SEED, 1, survivors);

        List<String> drawn = teamsOf(draw);
        assertThat(drawn).containsExactlyInAnyOrderElementsOf(survivors);
    }

    @Test
    void theSameSeedTurnAndSurvivorsGiveTheSameDraw() {
        List<String> survivors = survivors(60);

        CupDraw first = drawer.draw(LEAGUE_SEED, 1, survivors);
        CupDraw second = new CupDrawer(new MatchSeedDeriver()).draw(LEAGUE_SEED, 1, survivors(60));

        assertThat(first).isEqualTo(second);
    }

    @Test
    void differentTurnsGiveDifferentDraws() {
        List<String> survivors = survivors(60);

        CupDraw firstTurn = drawer.draw(LEAGUE_SEED, 1, survivors);
        CupDraw secondTurn = drawer.draw(LEAGUE_SEED, 2, survivors);

        assertThat(secondTurn.ties()).isNotEqualTo(firstTurn.ties());
    }

    @Test
    void differentLeagueSeedsGiveDifferentDraws() {
        List<String> survivors = survivors(60);

        CupDraw first = drawer.draw(LEAGUE_SEED, 1, survivors);
        CupDraw second = drawer.draw(LEAGUE_SEED + 1, 1, survivors);

        assertThat(second.ties()).isNotEqualTo(first.ties());
    }

    @Test
    void theDrawFollowsTheShuffleOfTheSurvivorsByTheTurnSeedTheFirstDrawnPlayingAtHome() {
        List<String> survivors = List.of("A", "B", "C", "D", "E");
        List<String> expectedOrder = shuffledAsTheDrawShould(survivors, 3);

        CupDraw draw = drawer.draw(LEAGUE_SEED, 3, survivors);

        Fixture expectedTie = new Fixture(expectedOrder.get(0), expectedOrder.get(1));
        List<String> expectedByes = List.of(expectedOrder.get(2), expectedOrder.get(3), expectedOrder.get(4));
        assertThat(draw.ties()).containsExactly(expectedTie);
        assertThat(draw.byes()).containsExactlyElementsOf(expectedByes);
    }

    @Test
    void theSurvivorsReceivedAreNotReordered() {
        List<String> survivors = survivors(12);
        List<String> before = List.copyOf(survivors);

        drawer.draw(LEAGUE_SEED, 1, survivors);

        assertThat(survivors).isEqualTo(before);
    }

    @Test
    void fewerThanTwoSurvivorsAreRejected() {
        List<String> one = survivors(1);
        List<String> none = List.of();

        assertThatThrownBy(() -> drawer.draw(LEAGUE_SEED, 1, one))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least 2 survivors");
        assertThatThrownBy(() -> drawer.draw(LEAGUE_SEED, 1, none)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void nullSurvivorsAreRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> drawer.draw(LEAGUE_SEED, 1, null))
                .withMessageContaining("survivors");
    }

    @Test
    void aTurnBelowOneIsRejected() {
        List<String> survivors = survivors(4);

        assertThatThrownBy(() -> drawer.draw(LEAGUE_SEED, 0, survivors))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("numbered from 1");
    }

    private List<String> shuffledAsTheDrawShould(List<String> survivors, int turn) {
        long drawSeed = seeds.cupDrawSeedOf(LEAGUE_SEED, turn);
        MatchRandom random = new MatchRandom(drawSeed);
        List<String> shuffled = new ArrayList<>(survivors);
        for (int last = shuffled.size() - 1; last >= 1; last--) {
            int chosen = random.nextIntInclusive(0, last);
            String kept = shuffled.get(last);
            shuffled.set(last, shuffled.get(chosen));
            shuffled.set(chosen, kept);
        }
        return shuffled;
    }

    private List<String> teamsOf(CupDraw draw) {
        Stream<String> played = draw.ties().stream().flatMap(tie -> Stream.of(tie.home(), tie.away()));
        Stream<String> passing = draw.byes().stream();
        return Stream.concat(played, passing).toList();
    }

    private List<String> survivors(int count) {
        return IntStream.rangeClosed(1, count)
                .mapToObj(number -> "Team " + number)
                .toList();
    }
}

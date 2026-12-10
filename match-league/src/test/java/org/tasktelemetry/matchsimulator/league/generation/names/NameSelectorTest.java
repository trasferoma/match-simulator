package org.tasktelemetry.matchsimulator.league.generation.names;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.league.generation.SquadGenerator;

class NameSelectorTest {

    private static final int TEAMS_IN_A_LEAGUE = 60;
    private static final int PLAYERS_IN_A_SQUAD = SquadGenerator.ROSTER_SIZE;

    private final NameCatalog standardCatalog = NameCatalogReader.standard().read();

    @Test
    void sameCatalogAndSeedGiveTheSameSequence() {
        List<String> first = drawEverything(selectorWithSeed(42L));
        List<String> second = drawEverything(selectorWithSeed(42L));

        assertThat(first).isEqualTo(second);
    }

    @Test
    void differentSeedsGiveDifferentSequences() {
        List<String> first = drawEverything(selectorWithSeed(42L));
        List<String> second = drawEverything(selectorWithSeed(43L));

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void teamNamesAreNeverRepeated() {
        NameSelector selector = selectorWithSeed(7L);

        List<String> teamNames = drawTeamNames(selector, TEAMS_IN_A_LEAGUE);

        assertThat(teamNames).doesNotHaveDuplicates();
    }

    @Test
    void teamNamesAreBuiltFromACityAndASuffix() {
        NameSelector selector = selectorWithSeed(7L);

        String teamName = selector.nextTeamName();

        int lastSpace = teamName.lastIndexOf(' ');
        String city = teamName.substring(0, lastSpace);
        String suffix = teamName.substring(lastSpace + 1);
        assertThat(standardCatalog.cities()).contains(city);
        assertThat(standardCatalog.suffixes()).contains(suffix);
    }

    @Test
    void coachNamesAreNeverRepeated() {
        NameSelector selector = selectorWithSeed(7L);

        List<String> coachNames = drawCoachNames(selector, TEAMS_IN_A_LEAGUE);

        assertThat(coachNames).doesNotHaveDuplicates();
    }

    @Test
    void playerNamesInOneListAreFullNamesAndUnique() {
        NameSelector selector = selectorWithSeed(7L);

        List<String> playerNames = selector.nextPlayerNames(PLAYERS_IN_A_SQUAD);

        assertThat(playerNames).hasSize(PLAYERS_IN_A_SQUAD);
        assertThat(playerNames).doesNotHaveDuplicates();
        assertThat(playerNames).allMatch(name -> name.contains(" "));
    }

    @Test
    void playerNamesAreUniqueInEveryListOfASeasonOfSquads() {
        NameSelector selector = selectorWithSeed(11L);

        for (int squad = 0; squad < TEAMS_IN_A_LEAGUE; squad++) {
            List<String> playerNames = selector.nextPlayerNames(PLAYERS_IN_A_SQUAD);
            assertThat(playerNames).doesNotHaveDuplicates();
        }
    }

    @Test
    void exhaustedTeamCatalogFailsClearly() {
        NameCatalog small = new NameCatalog(
                List.of("Valdoria", "Brenvalle"), List.of("Dragons", "Titans"), List.of("Marco"), List.of("Abbadessa"));
        NameSelector selector = new NameSelector(small, new MatchRandom(1L));
        selector.nextTeamName();
        selector.nextTeamName();

        assertThatIllegalStateException()
                .isThrownBy(selector::nextTeamName)
                .withMessageContaining("team name");
    }

    @Test
    void exhaustedCoachCatalogFailsClearly() {
        NameCatalog small = new NameCatalog(
                List.of("Valdoria"), List.of("Dragons"), List.of("Marco", "Luca"), List.of("Abbadessa"));
        NameSelector selector = new NameSelector(small, new MatchRandom(1L));
        selector.nextCoachName();
        selector.nextCoachName();

        assertThatIllegalStateException()
                .isThrownBy(selector::nextCoachName)
                .withMessageContaining("coach name");
    }

    @Test
    void askingForMorePlayersThanFullNamesFailsClearly() {
        NameCatalog small = new NameCatalog(
                List.of("Valdoria"), List.of("Dragons"), List.of("Marco", "Luca"), List.of("Abbadessa"));
        NameSelector selector = new NameSelector(small, new MatchRandom(1L));

        assertThatIllegalStateException()
                .isThrownBy(() -> selector.nextPlayerNames(3))
                .withMessageContaining("player name");
    }

    @Test
    void aNegativePlayerCountIsRejected() {
        NameSelector selector = selectorWithSeed(1L);

        assertThatIllegalArgumentException().isThrownBy(() -> selector.nextPlayerNames(-1));
    }

    @Test
    void aFreeNameIsNeverOneOfTheTakenNames() {
        NameCatalog small = new NameCatalog(
                List.of("Valdoria"), List.of("Dragons"), List.of("Marco"), List.of("Abbadessa", "Bellini", "Conti"));
        NameSelector selector = new NameSelector(small, new MatchRandom(1L));
        List<String> taken = List.of("Marco Abbadessa", "Marco Bellini");

        for (long seed = 0; seed < 50; seed++) {
            String name = selector.freeNameFor(new MatchRandom(seed), taken);

            assertThat(name).isEqualTo("Marco Conti");
        }
    }

    @Test
    void aFreeNameDependsOnlyOnTheGivenRandomAndTheTakenNames() {
        NameSelector first = selectorWithSeed(1L);
        NameSelector second = selectorWithSeed(2L);
        List<String> taken = List.of("Marco Abbadessa");

        String fromFirst = first.freeNameFor(new MatchRandom(9L), taken);
        String fromSecond = second.freeNameFor(new MatchRandom(9L), taken);

        assertThat(fromSecond).isEqualTo(fromFirst);
    }

    @Test
    void drawingAFreeNameDoesNotConsumeTheInternalRandom() {
        NameSelector used = selectorWithSeed(5L);
        NameSelector untouched = selectorWithSeed(5L);

        used.freeNameFor(new MatchRandom(9L), List.of());

        assertThat(used.nextCoachName()).isEqualTo(untouched.nextCoachName());
    }

    @Test
    void whenEveryNameIsTakenAFreeNameFailsClearly() {
        NameCatalog small = new NameCatalog(
                List.of("Valdoria"), List.of("Dragons"), List.of("Marco"), List.of("Abbadessa", "Bellini"));
        NameSelector selector = new NameSelector(small, new MatchRandom(1L));
        List<String> taken = List.of("Marco Abbadessa", "Marco Bellini");

        assertThatIllegalStateException()
                .isThrownBy(() -> selector.freeNameFor(new MatchRandom(1L), taken))
                .withMessageContaining("player name");
    }

    private NameSelector selectorWithSeed(long seed) {
        MatchRandom random = new MatchRandom(seed);
        return new NameSelector(standardCatalog, random);
    }

    private List<String> drawEverything(NameSelector selector) {
        List<String> drawn = new ArrayList<>();
        drawn.addAll(drawTeamNames(selector, TEAMS_IN_A_LEAGUE));
        drawn.addAll(drawCoachNames(selector, TEAMS_IN_A_LEAGUE));
        drawn.addAll(selector.nextPlayerNames(PLAYERS_IN_A_SQUAD));
        return drawn;
    }

    private List<String> drawTeamNames(NameSelector selector, int count) {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            names.add(selector.nextTeamName());
        }
        return names;
    }

    private List<String> drawCoachNames(NameSelector selector, int count) {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            names.add(selector.nextCoachName());
        }
        return names;
    }
}

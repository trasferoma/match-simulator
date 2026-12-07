package org.tasktelemetry.matchsimulator.league.generation.names;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.narration.TeamShortNameConverter;

class TeamNameSelectorTest {

    private static final int SEEDS_TRIED = 50;
    private static final List<String> CITIES =
            List.of("Alpha", "Bravo", "Charlie", "Delta", "Echo", "Foxtrot", "Golf", "Hotel");
    private static final List<String> SUFFIXES =
            List.of("Dragons", "Eagles", "Foxes", "Giants", "Hawks", "Ibexes");

    private final TeamShortNameConverter shortNameConverter = new TeamShortNameConverter();

    @Test
    void sameSeedGivesTheSameTeamNames() {
        List<String> first = drawTeamNames(selectorWithSeed(CITIES, SUFFIXES, 42L), SUFFIXES.size());
        List<String> second = drawTeamNames(selectorWithSeed(CITIES, SUFFIXES, 42L), SUFFIXES.size());

        assertThat(first).isEqualTo(second);
    }

    @Test
    void differentSeedsGiveDifferentTeamNames() {
        List<String> first = drawTeamNames(selectorWithSeed(CITIES, SUFFIXES, 42L), SUFFIXES.size());
        List<String> second = drawTeamNames(selectorWithSeed(CITIES, SUFFIXES, 43L), SUFFIXES.size());

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void everyNameIsACityFollowedByASuffix() {
        List<String> teamNames = drawTeamNames(selectorWithSeed(CITIES, SUFFIXES, 7L), SUFFIXES.size());

        for (String teamName : teamNames) {
            assertThat(CITIES).contains(cityOf(teamName));
            assertThat(SUFFIXES).contains(suffixOf(teamName));
        }
    }

    @Test
    void citiesSuffixesAndInitialsAreNeverRepeated() {
        List<String> teamNames = drawTeamNames(selectorWithSeed(CITIES, SUFFIXES, 7L), SUFFIXES.size());

        List<String> cities = teamNames.stream().map(this::cityOf).toList();
        List<String> suffixes = teamNames.stream().map(this::suffixOf).toList();
        List<String> shortNames = teamNames.stream().map(shortNameConverter::shortNameOf).toList();
        assertThat(cities).doesNotHaveDuplicates();
        assertThat(suffixes).doesNotHaveDuplicates();
        assertThat(shortNames).doesNotHaveDuplicates();
    }

    @Test
    void twoWordCitiesAreKeptWhole() {
        List<String> cities = List.of("Monte Cassino");
        List<String> suffixes = List.of("Titans");

        String teamName = selectorWithSeed(cities, suffixes, 1L).nextTeamName();

        assertThat(teamName).isEqualTo("Monte Cassino Titans");
    }

    @Test
    void aPairWithAnAlreadyUsedInitialsIsNeverAssigned() {
        List<String> cities = List.of("Lilliput", "Laputa");
        List<String> suffixes = List.of("Dragons", "Dolphins", "Titans");

        for (long seed = 0; seed < SEEDS_TRIED; seed++) {
            List<String> teamNames = drawTeamNames(selectorWithSeed(cities, suffixes, seed), 2);

            List<String> shortNames = teamNames.stream().map(shortNameConverter::shortNameOf).toList();
            assertThat(shortNames).doesNotHaveDuplicates();
        }
    }

    @Test
    void theOnlyCompatibleSuffixIsTheOneAssigned() {
        List<String> cities = List.of("Lilliput", "Laputa");
        List<String> suffixes = List.of("Dragons", "Dolphins", "Titans");

        for (long seed = 0; seed < SEEDS_TRIED; seed++) {
            TeamNameSelector selector = selectorWithSeed(cities, suffixes, seed);
            String first = selector.nextTeamName();
            String second = selector.nextTeamName();

            if (!suffixOf(first).equals("Titans")) {
                assertThat(suffixOf(second)).isEqualTo("Titans");
            }
        }
    }

    @Test
    void aCityWithoutCompatibleSuffixesIsDiscardedAndAnotherIsTried() {
        List<String> cities = List.of("Lilliput", "Laputa", "Utopia");
        List<String> suffixes = List.of("Dragons", "Dolphins");

        for (long seed = 0; seed < SEEDS_TRIED; seed++) {
            List<String> teamNames = drawTeamNames(selectorWithSeed(cities, suffixes, seed), 2);

            List<String> shortNames = teamNames.stream().map(shortNameConverter::shortNameOf).toList();
            assertThat(shortNames).doesNotHaveDuplicates();
        }
    }

    @Test
    void exhaustedCitiesFailWithTeamNameInTheMessage() {
        List<String> cities = List.of("Valdoria", "Brenvalle");
        List<String> suffixes = List.of("Dragons", "Titans");
        TeamNameSelector selector = selectorWithSeed(cities, suffixes, 1L);
        selector.nextTeamName();
        selector.nextTeamName();

        assertThatIllegalStateException()
                .isThrownBy(selector::nextTeamName)
                .withMessageContaining("team name");
    }

    @Test
    void noPairWithUnusedInitialsFailsWithTeamNameInTheMessage() {
        List<String> cities = List.of("Lilliput", "Laputa");
        List<String> suffixes = List.of("Dragons", "Dolphins");
        TeamNameSelector selector = selectorWithSeed(cities, suffixes, 1L);
        selector.nextTeamName();

        assertThatIllegalStateException()
                .isThrownBy(selector::nextTeamName)
                .withMessageContaining("team name");
    }

    private TeamNameSelector selectorWithSeed(List<String> cities, List<String> suffixes, long seed) {
        MatchRandom random = new MatchRandom(seed);
        return new TeamNameSelector(cities, suffixes, random, shortNameConverter);
    }

    private List<String> drawTeamNames(TeamNameSelector selector, int count) {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            names.add(selector.nextTeamName());
        }
        return names;
    }

    private String cityOf(String teamName) {
        int lastSpace = teamName.lastIndexOf(' ');
        return teamName.substring(0, lastSpace);
    }

    private String suffixOf(String teamName) {
        int lastSpace = teamName.lastIndexOf(' ');
        return teamName.substring(lastSpace + 1);
    }
}

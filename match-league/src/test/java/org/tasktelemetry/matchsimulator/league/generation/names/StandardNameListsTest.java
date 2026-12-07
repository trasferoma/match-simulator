package org.tasktelemetry.matchsimulator.league.generation.names;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.narration.TeamShortNameConverter;

class StandardNameListsTest {

    private static final int CITIES_PER_TEAM = 3;
    private static final int SUFFIXES_PER_TEAM = 2;
    private static final int SHORT_NAMES_PER_TEAM = 3;
    private static final int MAX_CITY_WORDS = 2;
    private static final int MAX_FULL_NAME_LENGTH = NameCatalog.MAX_CITY_LENGTH + 1 + NameCatalog.MAX_SUFFIX_LENGTH;
    private static final List<String> EXCLUDED_NAMES = List.of(
            "Minas Tirith", "Mordor", "Gondor", "Rohan", "Rivendell", "Hobbiton", "Narnia", "Hogwarts", "Gotham",
            "Westeros", "Winterfell", "Tatooine", "Panem");

    private final NameCatalog catalog = NameCatalogReader.standard().read();
    private final TeamShortNameConverter shortNameConverter = new TeamShortNameConverter();

    @Test
    void thereAreAtLeastThreeCitiesAndTwoSuffixesForEveryTeamOfTheDefaultLeague() {
        int teams = teamsOfTheDefaultLeague();

        assertThat(catalog.cities()).hasSizeGreaterThanOrEqualTo(teams * CITIES_PER_TEAM);
        assertThat(catalog.suffixes()).hasSizeGreaterThanOrEqualTo(teams * SUFFIXES_PER_TEAM);
    }

    @Test
    void everyCityIsOneOrTwoAsciiWordsWithinTheMaximumLength() {
        assertThat(catalog.cities()).allSatisfy(city -> {
            assertThat(city).matches("[A-Z][a-z]+( [A-Z][a-z]+)?");
            assertThat(city.split(" ")).hasSizeBetween(1, MAX_CITY_WORDS);
            assertThat(city.length()).isLessThanOrEqualTo(NameCatalog.MAX_CITY_LENGTH);
        });
    }

    @Test
    void everySuffixIsOneAsciiPluralWordWithinTheMaximumLength() {
        assertThat(catalog.suffixes()).allSatisfy(suffix -> {
            assertThat(suffix).matches("[A-Z][a-z]*s");
            assertThat(suffix.length()).isLessThanOrEqualTo(NameCatalog.MAX_SUFFIX_LENGTH);
        });
    }

    @Test
    void everyPossibleFullNameFitsTheMaximumLength() {
        int longestCity = longestLengthOf(catalog.cities());
        int longestSuffix = longestLengthOf(catalog.suffixes());

        assertThat(longestCity + 1 + longestSuffix).isLessThanOrEqualTo(MAX_FULL_NAME_LENGTH);
    }

    @Test
    void thereAreNoRepeatedCitiesNorRepeatedSuffixes() {
        assertThat(catalog.cities()).doesNotHaveDuplicates();
        assertThat(catalog.suffixes()).doesNotHaveDuplicates();
    }

    @Test
    void theDistinctPossibleShortNamesAreAtLeastThreeTimesTheTeamsOfTheDefaultLeague() {
        Set<String> shortNames = new HashSet<>();
        for (String city : catalog.cities()) {
            for (String suffix : catalog.suffixes()) {
                shortNames.add(shortNameConverter.shortNameOf(city + " " + suffix));
            }
        }

        assertThat(shortNames).hasSizeGreaterThanOrEqualTo(teamsOfTheDefaultLeague() * SHORT_NAMES_PER_TEAM);
    }

    @Test
    void noExcludedNameIsAmongTheCitiesOrTheSuffixes() {
        assertThat(catalog.cities()).doesNotContainAnyElementsOf(EXCLUDED_NAMES);
        assertThat(catalog.suffixes()).doesNotContainAnyElementsOf(EXCLUDED_NAMES);
    }

    @Test
    void theCitiesAndTheSuffixesOfTheExampleTeamsArePresent() {
        assertThat(catalog.cities()).contains("Lilliput", "Utopia");
        assertThat(catalog.suffixes()).contains("Dragons", "Titans");
    }

    private int longestLengthOf(List<String> entries) {
        return entries.stream()
                .mapToInt(String::length)
                .max()
                .orElseThrow();
    }

    private int teamsOfTheDefaultLeague() {
        return LeagueProfile.defaults().divisions().stream()
                .mapToInt(this::teamsOfDivision)
                .sum();
    }

    private int teamsOfDivision(DivisionProfile division) {
        return division.groupCount() * division.teamsPerGroup();
    }
}

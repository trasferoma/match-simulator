package org.tasktelemetry.matchsimulator.league.generation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.generation.names.NameCatalog;
import org.tasktelemetry.matchsimulator.league.generation.names.NameCatalogReader;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.narration.TeamShortNameConverter;

class LeagueTeamNamesTest {

    private static final long SEED = 31L;
    private static final int SEEDS = 1000;

    private final NameCatalog catalog = NameCatalogReader.standard().read();
    private final LeagueFactory factory = LeagueFactory.standard();
    private final TeamShortNameConverter shortNameConverter = new TeamShortNameConverter();

    @Test
    void everyTeamOfTheDefaultLeagueIsACityOfTheListFollowedBySuffixOfTheList() {
        League league = factory.generated(SEED);

        for (String name : teamNamesOf(league)) {
            assertThat(catalog.cities()).contains(cityOf(name));
            assertThat(catalog.suffixes()).contains(suffixOf(name));
        }
    }

    @Test
    void citiesSuffixesAndShortNamesAreAllDifferentInTheDefaultLeague() {
        League league = factory.generated(SEED);

        assertUniqueCitiesSuffixesAndShortNames(teamNamesOf(league));
    }

    @Test
    void citiesSuffixesAndShortNamesAreAllDifferentInALeagueWithManyGroups() {
        League league = factory.create(leagueWithThreeGroupsOfSixTeams(), SEED);

        List<String> names = teamNamesOf(league);

        assertThat(names).hasSize(18);
        assertUniqueCitiesSuffixesAndShortNames(names);
    }

    @Test
    void theSameSeedGivesTheSameTeamNamesWithTwoFactories() {
        List<String> first = teamNamesOf(factory.generated(SEED));
        List<String> second = teamNamesOf(LeagueFactory.standard().generated(SEED));

        assertThat(second).isEqualTo(first);
    }

    @Test
    void differentSeedsGiveDifferentTeamNames() {
        List<String> first = teamNamesOf(factory.generated(SEED));
        List<String> second = teamNamesOf(factory.generated(SEED + 1));

        assertThat(second).isNotEqualTo(first);
    }

    @Test
    void aThousandSeedsGenerateTheDefaultLeagueWithEveryUniquenessRespected() {
        for (long seed = 1; seed <= SEEDS; seed++) {
            List<String> names = teamNamesOf(factory.generated(seed));

            assertUniqueCitiesSuffixesAndShortNames(names);
        }
    }

    private void assertUniqueCitiesSuffixesAndShortNames(List<String> names) {
        List<String> cities = names.stream()
                .map(LeagueTeamNamesTest::cityOf)
                .toList();
        List<String> suffixes = names.stream()
                .map(LeagueTeamNamesTest::suffixOf)
                .toList();
        List<String> shortNames = names.stream()
                .map(shortNameConverter::shortNameOf)
                .toList();
        assertThat(cities).doesNotHaveDuplicates();
        assertThat(suffixes).doesNotHaveDuplicates();
        assertThat(shortNames).doesNotHaveDuplicates();
    }

    private static String cityOf(String name) {
        return name.substring(0, name.lastIndexOf(' '));
    }

    private static String suffixOf(String name) {
        return name.substring(name.lastIndexOf(' ') + 1);
    }

    private static List<String> teamNamesOf(League league) {
        return league.groups().stream()
                .flatMap(group -> group.teams().stream())
                .map(LeagueTeam::name)
                .toList();
    }

    private static LeagueProfile leagueWithThreeGroupsOfSixTeams() {
        TierBand strong = new TierBand(TeamTier.STRONG, 2, 70, 76);
        TierBand medium = new TierBand(TeamTier.MEDIUM, 3, 62, 68);
        TierBand weak = new TierBand(TeamTier.WEAK, 1, 55, 59);
        DivisionProfile division = new DivisionProfile("X", 3, List.of(strong, medium, weak), 0);
        return new LeagueProfile(List.of(division), 3, 40, 70, AgeProfile.defaults());
    }
}

package org.tasktelemetry.matchsimulator.league.market;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.InitialContractGenerator;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.PreferredTermRule;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.presentation.StarScaleDeriver;

class MarketPlayerGeneratorTest {

    private static final long SEED = 20261215L;
    private static final int OPENING_COUNT = 40;
    private static final PlayerId FIRST_ID = PlayerId.of(100);

    private final MarketSizeProfile size = MarketProfile.defaults().size();
    private final MarketPlayerGenerator generator = MarketPlayerGenerator.of(size, LeagueProfile.defaults(),
            contractGenerator());

    @Test
    void itGeneratesTheRequestedNumberOfFreeAgentsForEverySeries() {
        for (int rank = 1; rank <= 3; rank++) {
            List<FreeAgent> freeAgents = generator.generate(rank, OPENING_COUNT, FIRST_ID, Set.of(), SEED);

            assertThat(freeAgents).hasSize(OPENING_COUNT);
        }
    }

    @Test
    void zeroPlayersAreAnEmptyList() {
        assertThat(generator.generate(1, 0, FIRST_ID, Set.of(), SEED)).isEmpty();
    }

    @Test
    void theIdsAreConsecutiveFromTheFirstOne() {
        List<FreeAgent> freeAgents = generator.generate(2, OPENING_COUNT, FIRST_ID, Set.of(), SEED);

        for (int position = 0; position < freeAgents.size(); position++) {
            assertThat(freeAgents.get(position).id()).isEqualTo(PlayerId.of(FIRST_ID.value() + position));
        }
    }

    @Test
    void theAgesStayWithinTheProfileAndAreNotAllTheSame() {
        List<FreeAgent> freeAgents = generator.generate(1, OPENING_COUNT, FIRST_ID, Set.of(), SEED);

        Set<Integer> ages = new HashSet<>();
        for (FreeAgent freeAgent : freeAgents) {
            int age = freeAgent.player().age();
            assertThat(age).isBetween(size.minimumAge(), size.maximumAge());
            ages.add(age);
        }
        assertThat(ages.size()).isGreaterThanOrEqualTo(8);
    }

    @Test
    void theTalentsAreExactlyTheQuotaOfTheProfileAndHaveHighGrowth() {
        List<FreeAgent> freeAgents = generator.generate(3, OPENING_COUNT, FIRST_ID, Set.of(), SEED);

        long talents = freeAgents.stream()
                .filter(this::isTalent)
                .count();

        assertThat(talents).isEqualTo(8);
    }

    @Test
    void theTalentQuotaIsRoundedOnTheBatchSize() {
        List<FreeAgent> freeAgents = generator.generate(1, 15, FIRST_ID, Set.of(), SEED);

        long talents = freeAgents.stream()
                .filter(this::isTalent)
                .count();

        assertThat(talents).isEqualTo(3);
    }

    @Test
    void theMeanLevelGrowsFromTheLowestSeriesToTheHighest() {
        double meanOfC = meanLevelOf(generator.generate(3, OPENING_COUNT, FIRST_ID, Set.of(), SEED));
        double meanOfB = meanLevelOf(generator.generate(2, OPENING_COUNT, FIRST_ID, Set.of(), SEED));
        double meanOfA = meanLevelOf(generator.generate(1, OPENING_COUNT, FIRST_ID, Set.of(), SEED));

        assertThat(meanOfC).isLessThan(meanOfB);
        assertThat(meanOfB).isLessThan(meanOfA);
    }

    @Test
    void everyRoleIsRepresented() {
        List<FreeAgent> freeAgents = generator.generate(1, OPENING_COUNT, FIRST_ID, Set.of(), SEED);

        Set<Role> roles = new HashSet<>();
        for (FreeAgent freeAgent : freeAgents) {
            roles.add(freeAgent.player().role());
        }
        assertThat(roles).containsExactlyInAnyOrder(Role.values());
    }

    @ParameterizedTest
    @CsvSource({
            "0, GOALKEEPER DEFENDER MIDFIELDER DEFENDER MIDFIELDER",
            "5, FORWARD DEFENDER MIDFIELDER FORWARD DEFENDER"})
    void theRolesFollowTheCycleFromTheIndicatedStart(int roleCycleStart, String expectedRoles) {
        List<FreeAgent> freeAgents = generator.generate(1, 5, FIRST_ID, roleCycleStart, Set.of(), SEED);

        List<Role> roles = rolesOf(freeAgents);
        assertThat(roles).containsExactlyElementsOf(rolesNamed(expectedRoles));
    }

    @Test
    void twoConsecutiveLotsOfFiveCoverEveryRole() {
        List<Role> first = rolesOf(generator.generate(1, 5, FIRST_ID, 0, Set.of(), SEED));
        List<Role> second = rolesOf(generator.generate(1, 5, PlayerId.of(200), 5, Set.of(), SEED));

        Set<Role> roles = new HashSet<>(first);
        roles.addAll(second);
        assertThat(roles).containsExactlyInAnyOrder(Role.values());
    }

    @Test
    void aNegativeRoleCycleStartIsRefused() {
        assertThatThrownBy(() -> generator.generate(1, 5, FIRST_ID, -1, Set.of(), SEED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("role cycle start must not be negative");
    }

    @Test
    void theNamesAreUniqueAndNeverAmongTheTakenOnes() {
        List<FreeAgent> first = generator.generate(1, OPENING_COUNT, FIRST_ID, Set.of(), SEED);
        Set<String> takenNames = namesOf(first);

        List<FreeAgent> second = generator.generate(2, OPENING_COUNT, PlayerId.of(200), takenNames, SEED);

        Set<String> secondNames = namesOf(second);
        assertThat(takenNames).hasSize(OPENING_COUNT);
        assertThat(secondNames).hasSize(OPENING_COUNT);
        assertThat(secondNames).doesNotContainAnyElementsOf(takenNames);
    }

    @Test
    void theReferenceSalaryIsPositiveAndNothingIsUnsold() {
        List<FreeAgent> freeAgents = generator.generate(1, OPENING_COUNT, FIRST_ID, Set.of(), SEED);

        for (FreeAgent freeAgent : freeAgents) {
            assertThat(freeAgent.referenceSalaryThousands()).isPositive();
            assertThat(freeAgent.unsoldSeasons()).isZero();
        }
    }

    @Test
    void theSameSeedGivesTheSamePlayersAndAnotherSeedGivesOthers() {
        List<FreeAgent> first = generator.generate(2, OPENING_COUNT, FIRST_ID, Set.of(), SEED);
        List<FreeAgent> again = generator.generate(2, OPENING_COUNT, FIRST_ID, Set.of(), SEED);
        List<FreeAgent> other = generator.generate(2, OPENING_COUNT, FIRST_ID, Set.of(), SEED + 1);

        assertThat(again).isEqualTo(first);
        assertThat(other).isNotEqualTo(first);
    }

    @Test
    void aSeriesOutsideTheProfileIsRefused() {
        assertThatThrownBy(() -> generator.generate(0, 5, FIRST_ID, Set.of(), SEED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("series rank must be between 1 and 3")
                .hasMessageContaining("found 0");
        assertThatThrownBy(() -> generator.generate(4, 5, FIRST_ID, Set.of(), SEED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("found 4");
    }

    @Test
    void aNegativeCountIsRefused() {
        assertThatThrownBy(() -> generator.generate(1, -1, FIRST_ID, Set.of(), SEED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must not be negative");
    }

    @Test
    void missingArgumentsAreRefused() {
        assertThatNullPointerException().isThrownBy(() -> generator.generate(1, 5, null, Set.of(), SEED))
                .withMessageContaining("first player id must not be null");
        assertThatNullPointerException().isThrownBy(() -> generator.generate(1, 5, FIRST_ID, null, SEED))
                .withMessageContaining("taken names must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> MarketPlayerGenerator.of(null, LeagueProfile.defaults(), contractGenerator()))
                .withMessageContaining("market size profile must not be null");
    }

    private boolean isTalent(FreeAgent freeAgent) {
        int growth = freeAgent.player().traits().growth();
        return growth >= size.talentMinimumGrowth();
    }

    private static double meanLevelOf(List<FreeAgent> freeAgents) {
        return freeAgents.stream()
                .mapToDouble(freeAgent -> meanAttributeOf(freeAgent.player()))
                .average()
                .orElseThrow();
    }

    private static double meanAttributeOf(Player player) {
        PlayerAttributes attributes = player.attributes();
        int sum = attributes.passing() + attributes.dribbling() + attributes.shooting() + attributes.tackling()
                + attributes.positioning() + attributes.pace() + attributes.aerial() + attributes.goalkeeping()
                + attributes.stamina();
        return sum / 9.0;
    }

    private static List<Role> rolesOf(List<FreeAgent> freeAgents) {
        return freeAgents.stream()
                .map(freeAgent -> freeAgent.player().role())
                .toList();
    }

    private static List<Role> rolesNamed(String names) {
        return Arrays.stream(names.split(" "))
                .map(Role::valueOf)
                .toList();
    }

    private static Set<String> namesOf(List<FreeAgent> freeAgents) {
        Set<String> names = new HashSet<>();
        for (FreeAgent freeAgent : freeAgents) {
            names.add(freeAgent.player().name());
        }
        return names;
    }

    private static InitialContractGenerator contractGenerator() {
        EconomyProfile profile = EconomyProfile.defaults();
        StarScale scale = StarScaleDeriver.standard().derive(LeagueProfile.defaults());
        PlayerValuer valuer = PlayerValuer.of(profile.value(), scale);
        PreferredTermRule termRule = PreferredTermRule.of(profile.term(), valuer);
        return InitialContractGenerator.of(profile, valuer, termRule);
    }
}

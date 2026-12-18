package org.tasktelemetry.matchsimulator.league.generation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.within;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.generation.names.NameCatalog;
import org.tasktelemetry.matchsimulator.league.generation.names.NameCatalogReader;
import org.tasktelemetry.matchsimulator.league.generation.names.NameSelector;

class ReplacementPlayerGeneratorTest {

    private static final String TEAM = "Valdoria Dragons";
    private static final int SEEDS = 200;
    private static final double LEVEL_TOLERANCE = 1.5;
    private static final double MEAN_STRENGTH_TOLERANCE = 0.3;
    private static final int PEAK_AGE = 28;
    private static final int TEAM_STRENGTH = 65;
    private static final int LEVEL_DISCOUNT = 4;

    private final ReplacementProfile profile = ReplacementProfile.defaults();
    private final RoleProfiles roleProfiles = RoleProfiles.defaults();
    private final DevelopmentTraitsGenerator traitsGenerator = DevelopmentTraitsGenerator.standard();
    private final NameCatalog standardCatalog = NameCatalogReader.standard().read();
    private final ReplacementPlayerGenerator generator = generatorWith(standardCatalog);

    @Test
    void theReplacementHasTheRoleOfTheRetiredPlayer() {
        for (Role role : Role.values()) {
            Player retired = playerOf("Retired " + role, role, 35);
            List<Player> remaining = rosterOf(TEAM_STRENGTH, 6);

            Player replacement = generator.replace(retired, remaining, List.of(), request(1L));

            assertThat(replacement.role()).isEqualTo(role);
        }
    }

    @Test
    void theReplacementIsBetweenSixteenAndNineteenYearsOld() {
        Player retired = playerOf("Retired Player", Role.MIDFIELDER, 35);
        List<Player> remaining = rosterOf(TEAM_STRENGTH, 6);

        for (long seed = 0; seed < SEEDS; seed++) {
            Player replacement = generator.replace(retired, remaining, List.of(), request(seed));

            assertThat(replacement.age()).isBetween(profile.minimumAge(), profile.maximumAge());
        }
    }

    @Test
    void theReplacementWorksWhenEveryGoalkeeperRetired() {
        Player retired = playerOf("Retired Keeper", Role.GOALKEEPER, 36);
        List<Player> remaining = rosterWithoutGoalkeepers();

        for (long seed = 0; seed < SEEDS; seed++) {
            Player replacement = generator.replace(retired, remaining, List.of(), request(seed));

            assertThat(replacement.role()).isEqualTo(Role.GOALKEEPER);
            assertThat(attributeValuesOf(replacement)).allMatch(ReplacementPlayerGeneratorTest::isInScale);
        }
    }

    @Test
    void theNameDiffersFromRemainingRetiredAndAlreadyCreatedReplacements() {
        NameCatalog small = new NameCatalog(
                List.of("Valdoria"), List.of("Dragons"), List.of("Marco"), List.of("Abbadessa", "Bellini", "Conti",
                        "Dorigo"));
        ReplacementPlayerGenerator smallGenerator = generatorWith(small);
        Player retired = playerOf("Marco Abbadessa", Role.DEFENDER, 35);
        List<Player> remaining = List.of(playerOf("Marco Bellini", Role.FORWARD, 25));
        List<String> replacementNames = List.of("Marco Conti");

        for (long seed = 0; seed < SEEDS; seed++) {
            Player replacement = smallGenerator.replace(retired, remaining, replacementNames, request(seed));

            assertThat(replacement.name()).isEqualTo("Marco Dorigo");
        }
    }

    @Test
    void anAllRetiredRosterGetsValidDistinctNamesOverManySeeds() {
        Player retired = playerOf("Retired Player", Role.DEFENDER, 36);

        for (long seed = 0; seed < SEEDS; seed++) {
            List<String> replacementNames = new ArrayList<>();
            for (int position = 0; position < 4; position++) {
                Player replacement = generator.replace(retired, List.of(), replacementNames, request(seed + position));
                replacementNames.add(replacement.name());
                assertThat(attributeValuesOf(replacement)).allMatch(ReplacementPlayerGeneratorTest::isInScale);
            }
            assertThat(replacementNames).doesNotHaveDuplicates().doesNotContain(retired.name());
        }
    }

    @Test
    void anAllRetiredRosterUsesTheFallbackStrength() {
        Player retired = playerOf("Retired Player", Role.MIDFIELDER, 36);
        int ageShiftSum = 0;
        int attributeAverageSum = 0;
        for (long seed = 0; seed < SEEDS; seed++) {
            Player replacement = generator.replace(retired, List.of(), List.of(), request(seed));
            double meanPenalty = meanPenaltyOfAllGenerationAges();
            ageShiftSum += (int) Math.round(meanPenalty - profile.ageProfile().penaltyOf(replacement.age()));
            attributeAverageSum += (int) Math.round(attributeAverageOf(replacement));
        }

        double expectedMean = profile.fallbackStrength() - profile.levelDiscount() + (double) ageShiftSum / SEEDS;
        double actualMean = (double) attributeAverageSum / SEEDS;
        assertThat(actualMean).isCloseTo(expectedMean, within(LEVEL_TOLERANCE));
    }

    @Test
    void theLevelFollowsTheEstimatedStrengthPlusTheNegativeAgeShiftOfAYoungster() {
        Player retired = playerOf("Retired Player", Role.FORWARD, 35);
        List<Player> remaining = rosterOf(TEAM_STRENGTH, 17);
        double attributeAverageSum = 0;
        double expectedSum = 0;
        for (long seed = 0; seed < SEEDS; seed++) {
            Player replacement = generator.replace(retired, remaining, List.of(), request(seed));
            int ageShift = ageShiftAgainstPeakRoster(replacement.age());
            assertThat(ageShift).isNegative();
            expectedSum += TEAM_STRENGTH + ageShift - profile.levelDiscount();
            attributeAverageSum += attributeAverageOf(replacement);
        }

        assertThat(attributeAverageSum / SEEDS).isCloseTo(expectedSum / SEEDS, within(LEVEL_TOLERANCE));
    }

    @Test
    void theSameInstanceCalledTwiceWithTheSameSeedGivesTheSamePlayer() {
        Player retired = playerOf("Retired Player", Role.MIDFIELDER, 35);
        List<Player> remaining = rosterOf(TEAM_STRENGTH, 8);

        Player first = generator.replace(retired, remaining, List.of(), request(77L));
        Player second = generator.replace(retired, remaining, List.of(), request(77L));

        assertThat(second).isEqualTo(first);
    }

    @Test
    void theOrderOfTheRemainingPlayersDoesNotChangeTheResult() {
        Player retired = playerOf("Retired Player", Role.MIDFIELDER, 35);
        List<Player> remaining = rosterOf(TEAM_STRENGTH, 8);
        List<Player> reversed = new ArrayList<>(remaining);
        Collections.reverse(reversed);

        Player inOrder = generator.replace(retired, remaining, List.of(), request(5L));
        Player inReverse = generator.replace(retired, reversed, List.of(), request(5L));

        assertThat(inReverse).isEqualTo(inOrder);
    }

    @Test
    void theTraitsAreTheOnesTheTraitsGeneratorGivesForTheSeedTeamAndName() {
        Player retired = playerOf("Retired Player", Role.DEFENDER, 35);
        List<Player> remaining = rosterOf(TEAM_STRENGTH, 6);
        DevelopmentTraitsProfile traitsProfile = DevelopmentTraitsProfile.defaults();
        boolean anyNonNeutral = false;

        for (long seed = 0; seed < SEEDS; seed++) {
            Player replacement = generator.replace(retired, remaining, List.of(), request(seed));

            DevelopmentTraits expected = traitsGenerator.traitsFor(seed, TEAM, replacement.name());
            assertThat(replacement.traits()).isEqualTo(expected);
            assertThat(replacement.traits().growth()).isBetween(traitsProfile.minimumTrait(),
                    traitsProfile.maximumTrait());
            assertThat(replacement.traits().resilience()).isBetween(traitsProfile.minimumTrait(),
                    traitsProfile.maximumTrait());
            anyNonNeutral = anyNonNeutral || !replacement.traits().equals(DevelopmentTraits.NEUTRAL);
        }
        assertThat(anyNonNeutral).isTrue();
    }

    @Test
    void aProfileWithInvertedAgesIsRejected() {
        AgeProfile ageProfile = AgeProfile.defaults();

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ReplacementProfile(50, 19, 16, 3, 0, ageProfile));
    }

    @Test
    void aLevelDiscountLowersEveryAttributeByItsAmountAndLeavesTheOtherDrawsOfTheSeedUntouched() {
        ReplacementPlayerGenerator neutral = generatorWithDiscount(0);
        ReplacementPlayerGenerator discounted = generatorWithDiscount(LEVEL_DISCOUNT);
        Player retired = playerOf("Retired Player", Role.MIDFIELDER, 35);
        List<Player> remaining = rosterOf(TEAM_STRENGTH, 8);

        for (long seed = 0; seed < SEEDS; seed++) {
            Player undiscounted = neutral.replace(retired, remaining, List.of(), request(seed));
            Player lowered = discounted.replace(retired, remaining, List.of(), request(seed));

            List<Integer> expectedValues = attributeValuesOf(undiscounted).stream()
                    .map(value -> Math.max(value - LEVEL_DISCOUNT, PlayerAttributes.MIN_VALUE))
                    .toList();
            assertThat(lowered.name()).isEqualTo(undiscounted.name());
            assertThat(lowered.age()).isEqualTo(undiscounted.age());
            assertThat(lowered.traits()).isEqualTo(undiscounted.traits());
            assertThat(attributeValuesOf(lowered)).isEqualTo(expectedValues);
        }
    }

    @Test
    void aNegativeLevelDiscountIsRejected() {
        AgeProfile ageProfile = AgeProfile.defaults();

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ReplacementProfile(50, 16, 19, 3, -1, ageProfile))
                .withMessageContaining("level discount must not be negative")
                .withMessageContaining("was -1");
    }

    @Test
    void aRequestWithoutTeamNameIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> new ReplacementRequest(null, 1L));
    }

    @Test
    void theStandardGeneratorProducesAValidPlayer() {
        ReplacementPlayerGenerator standard = ReplacementPlayerGenerator.standard();
        Player retired = playerOf("Retired Player", Role.FORWARD, 35);

        Player replacement = standard.replace(retired, rosterOf(TEAM_STRENGTH, 6), List.of(), request(3L));

        assertThat(replacement.role()).isEqualTo(Role.FORWARD);
        assertThat(replacement.name()).isNotEqualTo(retired.name());
    }

    @Test
    void replaceRoleGivesAYoungsterOfTheRequestedRole() {
        List<Player> survivors = rosterOf(TEAM_STRENGTH, 8);

        for (Role role : Role.values()) {
            Player youngster = generator.replaceRole(role, survivors, List.of(), request(4L));

            assertThat(youngster.role()).isEqualTo(role);
            assertThat(youngster.age()).isBetween(profile.minimumAge(), profile.maximumAge());
        }
    }

    @Test
    void replaceRoleGivesTheSamePlayerAsReplaceWhenTheRetiredNameIsAlreadyTaken() {
        Player retired = playerOf("Retired Player", Role.DEFENDER, 35);
        List<Player> remaining = rosterOf(TEAM_STRENGTH, 8);
        List<String> takenWithRetired = List.of("Another Taken", retired.name());

        for (long seed = 0; seed < SEEDS; seed++) {
            Player replaced = generator.replace(retired, remaining, List.of("Another Taken"), request(seed));
            Player forRole = generator.replaceRole(Role.DEFENDER, remaining, takenWithRetired, request(seed));

            assertThat(forRole).isEqualTo(replaced);
        }
    }

    @Test
    void replaceRoleChoosesANameFreeFromTheSurvivorsAndTheTakenNames() {
        NameCatalog small = new NameCatalog(
                List.of("Valdoria"), List.of("Dragons"), List.of("Marco"), List.of("Abbadessa", "Bellini", "Conti",
                        "Dorigo"));
        ReplacementPlayerGenerator smallGenerator = generatorWith(small);
        List<Player> survivors = List.of(playerOf("Marco Bellini", Role.FORWARD, 25));
        List<String> takenNames = List.of("Marco Conti", "Marco Abbadessa");

        for (long seed = 0; seed < SEEDS; seed++) {
            Player youngster = smallGenerator.replaceRole(Role.MIDFIELDER, survivors, takenNames, request(seed));

            assertThat(youngster.name()).isEqualTo("Marco Dorigo");
        }
    }

    @Test
    void replaceRoleWorksWithoutSurvivorsAndIsDeterministic() {
        Player first = generator.replaceRole(Role.GOALKEEPER, List.of(), List.of(), request(9L));
        Player second = generator.replaceRole(Role.GOALKEEPER, List.of(), List.of(), request(9L));

        assertThat(second).isEqualTo(first);
        assertThat(attributeValuesOf(first)).allMatch(ReplacementPlayerGeneratorTest::isInScale);
    }

    @Test
    void replaceRoleRejectsMissingArguments() {
        List<Player> survivors = rosterOf(TEAM_STRENGTH, 4);

        assertThatNullPointerException()
                .isThrownBy(() -> generator.replaceRole(null, survivors, List.of(), request(1L)));
        assertThatNullPointerException()
                .isThrownBy(() -> generator.replaceRole(Role.FORWARD, null, List.of(), request(1L)));
        assertThatNullPointerException()
                .isThrownBy(() -> generator.replaceRole(Role.FORWARD, survivors, null, request(1L)));
        assertThatNullPointerException()
                .isThrownBy(() -> generator.replaceRole(Role.FORWARD, survivors, List.of(), null));
    }

    @ParameterizedTest
    @MethodSource("rolesAndStrengths")
    void youngsterAtHasTheRequestedRoleAgeAndAStrengthWithinTheIndividualVariation(Role role, int strength) {
        PlayerStrengthMeter meter = PlayerStrengthMeter.standard();

        double strengthSum = 0;
        for (long seed = 0; seed < SEEDS; seed++) {
            Player youngster = generator.youngsterAt(role, 17, strength, List.of(), request(seed));

            assertThat(youngster.role()).isEqualTo(role);
            assertThat(youngster.age()).isEqualTo(17);
            assertThat(meter.strengthOf(youngster))
                    .isCloseTo(strength, within((double) profile.individualVariation()));
            strengthSum += meter.strengthOf(youngster);
        }
        assertThat(strengthSum / SEEDS).isCloseTo(strength, within(MEAN_STRENGTH_TOLERANCE));
    }

    @Test
    void youngsterAtChoosesANameOutsideTheTakenNames() {
        NameCatalog small = new NameCatalog(
                List.of("Valdoria"), List.of("Dragons"), List.of("Marco"), List.of("Abbadessa", "Bellini", "Conti",
                        "Dorigo"));
        ReplacementPlayerGenerator smallGenerator = generatorWith(small);
        List<String> takenNames = List.of("Marco Abbadessa", "Marco Bellini", "Marco Conti");

        for (long seed = 0; seed < SEEDS; seed++) {
            Player youngster = smallGenerator.youngsterAt(Role.FORWARD, 18, 50, takenNames, request(seed));

            assertThat(youngster.name()).isEqualTo("Marco Dorigo");
        }
    }

    @Test
    void youngsterAtGivesTheSamePlayerForTheSameSeedAndTheTraitsOfTheTraitsGenerator() {
        Player first = generator.youngsterAt(Role.DEFENDER, 17, 55, List.of(), request(31L));
        Player second = generator.youngsterAt(Role.DEFENDER, 17, 55, List.of(), request(31L));

        assertThat(second).isEqualTo(first);
        assertThat(first.traits()).isEqualTo(traitsGenerator.traitsFor(31L, TEAM, first.name()));
    }

    @Test
    void youngsterAtRejectsAnAgeOutOfRangeAndMissingArguments() {
        ReplacementRequest request = request(1L);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> generator.youngsterAt(Role.FORWARD, Player.MAX_AGE + 1, 50, List.of(), request));
        assertThatNullPointerException()
                .isThrownBy(() -> generator.youngsterAt(null, 17, 50, List.of(), request));
        assertThatNullPointerException()
                .isThrownBy(() -> generator.youngsterAt(Role.FORWARD, 17, 50, null, request));
        assertThatNullPointerException()
                .isThrownBy(() -> generator.youngsterAt(Role.FORWARD, 17, 50, List.of(), null));
    }

    private static Stream<Arguments> rolesAndStrengths() {
        return Stream.of(Role.values())
                .flatMap(role -> Stream.of(45, 60, 75).map(strength -> Arguments.of(role, strength)));
    }

    private ReplacementPlayerGenerator generatorWith(NameCatalog catalog) {
        NameSelector selector = new NameSelector(catalog, new MatchRandom(1L));
        return new ReplacementPlayerGenerator(profile, roleProfiles, traitsGenerator, selector);
    }

    private ReplacementPlayerGenerator generatorWithDiscount(int levelDiscount) {
        ReplacementProfile discountedProfile = new ReplacementProfile(profile.fallbackStrength(),
                profile.minimumAge(), profile.maximumAge(), profile.individualVariation(), levelDiscount,
                profile.ageProfile());
        NameSelector selector = new NameSelector(standardCatalog, new MatchRandom(1L));
        return new ReplacementPlayerGenerator(discountedProfile, roleProfiles, traitsGenerator, selector);
    }

    private ReplacementRequest request(long seed) {
        return new ReplacementRequest(TEAM, seed);
    }

    private Player playerOf(String name, Role role, int age) {
        PlayerAttributes attributes = roleProfiles.typicalAttributesOf(role, TEAM_STRENGTH);
        return new Player(name, role, age, attributes);
    }

    private List<Player> rosterOf(int strength, int size) {
        List<Role> roles = List.of(Role.GOALKEEPER, Role.DEFENDER, Role.MIDFIELDER, Role.FORWARD);
        List<Player> players = new ArrayList<>();
        for (int index = 0; index < size; index++) {
            Role role = roles.get(index % roles.size());
            PlayerAttributes attributes = roleProfiles.typicalAttributesOf(role, strength);
            players.add(new Player("Remaining " + index, role, PEAK_AGE, attributes));
        }
        return players;
    }

    private List<Player> rosterWithoutGoalkeepers() {
        List<Role> roles = List.of(Role.DEFENDER, Role.MIDFIELDER, Role.FORWARD);
        List<Player> players = new ArrayList<>();
        for (int index = 0; index < 9; index++) {
            Role role = roles.get(index % roles.size());
            PlayerAttributes attributes = roleProfiles.typicalAttributesOf(role, TEAM_STRENGTH);
            players.add(new Player("Outfield " + index, role, PEAK_AGE, attributes));
        }
        return players;
    }

    private int ageShiftAgainstPeakRoster(int age) {
        int rosterPenalty = profile.ageProfile().penaltyOf(PEAK_AGE);
        int penalty = profile.ageProfile().penaltyOf(age);
        return (int) Math.round((double) rosterPenalty - penalty);
    }

    private double meanPenaltyOfAllGenerationAges() {
        AgeProfile ageProfile = profile.ageProfile();
        return IntStream.rangeClosed(ageProfile.minimumAge(), ageProfile.maximumAge())
                .map(ageProfile::penaltyOf)
                .average()
                .orElseThrow();
    }

    private static double attributeAverageOf(Player player) {
        return attributeValuesOf(player).stream()
                .limit(8)
                .mapToInt(Integer::intValue)
                .average()
                .orElseThrow();
    }

    private static List<Integer> attributeValuesOf(Player player) {
        PlayerAttributes attributes = player.attributes();
        return List.of(attributes.passing(), attributes.dribbling(), attributes.shooting(), attributes.tackling(),
                attributes.positioning(), attributes.pace(), attributes.aerial(), attributes.goalkeeping(),
                attributes.stamina());
    }

    private static boolean isInScale(int value) {
        return value >= PlayerAttributes.MIN_VALUE && value <= PlayerAttributes.MAX_VALUE;
    }
}

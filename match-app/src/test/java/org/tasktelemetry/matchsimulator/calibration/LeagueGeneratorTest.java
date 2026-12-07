package org.tasktelemetry.matchsimulator.calibration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.coach.config.FormationCatalog;
import org.tasktelemetry.matchsimulator.coach.lineup.FeasibleFormations;
import org.tasktelemetry.matchsimulator.coach.squad.CoachProfile;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.AttributeOffsets;
import org.tasktelemetry.matchsimulator.league.generation.RoleProfiles;

class LeagueGeneratorTest {

    private static final List<Integer> EXPECTED_STRENGTHS = List.of(55, 56, 58, 59, 60, 62, 63, 64, 66, 67, 68, 69,
            71, 72, 73, 75, 76, 77, 79, 80);

    private static final List<List<Integer>> WEAKEST_SQUAD_ATTRIBUTES_OF_SEED_7 = List.of(
            List.of(55, 48, 50, 49, 61, 52, 62, 73),
            List.of(49, 44, 38, 61, 57, 46, 59, 39),
            List.of(52, 47, 41, 64, 59, 52, 56, 36),
            List.of(55, 51, 50, 66, 66, 55, 65, 43),
            List.of(49, 47, 41, 64, 58, 53, 56, 40),
            List.of(61, 54, 52, 51, 56, 51, 47, 24),
            List.of(69, 65, 58, 65, 60, 58, 51, 31),
            List.of(67, 62, 54, 59, 58, 53, 46, 31),
            List.of(69, 65, 57, 59, 62, 56, 53, 30),
            List.of(58, 65, 67, 44, 57, 66, 62, 32),
            List.of(55, 63, 65, 37, 53, 65, 61, 33),
            List.of(57, 54, 52, 52, 64, 53, 63, 76),
            List.of(52, 44, 45, 60, 59, 54, 63, 42),
            List.of(53, 53, 49, 67, 65, 59, 67, 45),
            List.of(66, 59, 58, 58, 58, 61, 55, 33),
            List.of(72, 63, 58, 62, 64, 57, 56, 34),
            List.of(56, 66, 70, 40, 59, 64, 61, 32),
            List.of(58, 65, 70, 45, 60, 64, 58, 35)
);

    private static final List<List<Integer>> STRONGEST_SQUAD_ATTRIBUTES_OF_SEED_7 = List.of(
            List.of(76, 77, 78, 76, 93, 74, 84, 100),
            List.of(77, 74, 69, 87, 87, 76, 89, 64),
            List.of(78, 74, 77, 95, 92, 79, 87, 69),
            List.of(82, 77, 72, 93, 93, 81, 87, 69),
            List.of(81, 78, 77, 91, 90, 85, 90, 72),
            List.of(90, 86, 79, 84, 80, 77, 75, 53),
            List.of(92, 85, 82, 83, 85, 82, 78, 57),
            List.of(85, 84, 75, 82, 76, 77, 71, 53),
            List.of(91, 83, 77, 79, 78, 80, 74, 55),
            List.of(83, 93, 91, 65, 86, 87, 89, 55),
            List.of(84, 89, 96, 70, 86, 88, 84, 60),
            List.of(73, 68, 71, 73, 87, 74, 83, 92),
            List.of(78, 74, 73, 91, 90, 80, 87, 66),
            List.of(79, 79, 74, 91, 89, 81, 91, 70),
            List.of(93, 90, 80, 86, 89, 82, 80, 58),
            List.of(86, 78, 76, 78, 77, 77, 68, 49),
            List.of(81, 90, 90, 69, 82, 88, 84, 57),
            List.of(87, 94, 95, 68, 84, 93, 84, 60)
);

    private static final AgeProfile NO_AGE_EFFECT = new AgeProfile(17, 36, 26, 31, 0, 0);

    private final BenchConfig config = BenchConfig.defaults();
    private final RoleProfiles profiles = RoleProfiles.defaults();
    private final LeagueGenerator generator = new LeagueGenerator(config, profiles);
    private final LeagueGenerator noAgeEffectGenerator = new LeagueGenerator(config, profiles, NO_AGE_EFFECT);

    @Test
    void theStrengthsAreTheIntegersOfTheSpecification() {
        List<Integer> strengths = IntStream.range(0, config.teamCount()).mapToObj(generator::strengthOf).toList();

        assertThat(strengths).isEqualTo(EXPECTED_STRENGTHS);
    }

    @Test
    void everySquadHasEighteenPlayersWithTwoGoalkeepersSixDefendersSixMidfieldersAndFourForwards() {
        List<Squad> squads = generator.generate(7L);

        assertThat(squads).hasSize(20);
        for (Squad squad : squads) {
            assertThat(squad.players()).hasSize(18);
            assertThat(countOf(squad.players(), Role.GOALKEEPER)).isEqualTo(2);
            assertThat(countOf(squad.players(), Role.DEFENDER)).isEqualTo(6);
            assertThat(countOf(squad.players(), Role.MIDFIELDER)).isEqualTo(6);
            assertThat(countOf(squad.players(), Role.FORWARD)).isEqualTo(4);
        }
    }

    @Test
    void everyFormationOfTheCatalogIsFeasibleWithEverySquad() {
        FormationCatalog catalog = CoachConfig.defaults().formations();
        FeasibleFormations feasibleFormations = new FeasibleFormations(catalog);

        for (Squad squad : generator.generate(7L)) {
            assertThat(feasibleFormations.amongPlayers(squad.players())).isEqualTo(catalog.formations());
        }
    }

    @Test
    void everySquadHasACoachWithTheNeutralTacticalReadingAndAGeneratedName() {
        List<Squad> squads = generator.generate(7L);

        assertThat(config.coachTacticalReading()).isEqualTo(50);
        for (int index = 0; index < squads.size(); index++) {
            CoachProfile coach = squads.get(index).coach();
            assertThat(coach.attributes().tacticalReading()).isEqualTo(config.coachTacticalReading());
            assertThat(coach.name()).isEqualTo(generator.coachNameOf(index));
        }
        assertThat(squads.stream().map(squad -> squad.coach().name()).distinct().count()).isEqualTo(20);
    }

    @Test
    void theTacticalReadingOfTheCoachesComesFromTheConfiguration() {
        BenchConfig sharpCoaches = new BenchConfig(4, 55, 80, 2, 42L, 3, 3.0, 80);
        LeagueGenerator sharpGenerator = new LeagueGenerator(sharpCoaches, profiles);

        List<Squad> squads = sharpGenerator.generate(7L);

        assertThat(squads).allSatisfy(squad -> assertThat(squad.coach().attributes().tacticalReading()).isEqualTo(80));
    }

    @Test
    void theOffsetsOfEveryProfileAddUpToZero() {
        for (Role role : Role.values()) {
            AttributeOffsets offsets = profiles.offsetsOf(role);
            int sum = offsets.passing() + offsets.dribbling() + offsets.shooting() + offsets.tackling()
                    + offsets.positioning() + offsets.pace() + offsets.aerial() + offsets.goalkeeping();

            assertThat(sum).as("sum of the offsets of %s", role).isZero();
        }
    }

    @Test
    void theDefaultStaminaOffsetsCoverEveryRoleAndAreNotAllTheSame() {
        List<Integer> offsets = Arrays.stream(Role.values()).map(profiles::staminaOffsetOf).toList();

        assertThat(profiles.staminaOffsetByRole()).containsOnlyKeys(Role.values());
        assertThat(offsets.stream().distinct().count()).isGreaterThan(1);
        assertThat(offsets).containsExactly(0, 0, 8, -4);
    }

    @Test
    void theStaminaOfEveryPlayerIsTheStrengthOfTheSquadPlusTheOffsetOfTheRole() {
        BenchConfig strengthSeventy = new BenchConfig(2, 70, 71, 1, 42L, 3, 3.0, 50);
        LeagueGenerator seventyGenerator = new LeagueGenerator(strengthSeventy, profiles, NO_AGE_EFFECT);

        Squad squad = seventyGenerator.generateSquad(0, 70, new MatchRandom(7L));

        Map<Role, Integer> staminaByRole = new EnumMap<>(Role.class);
        for (Player player : squad.players()) {
            staminaByRole.put(player.role(), player.attributes().stamina());
        }
        assertThat(squad.players()).allSatisfy(player -> assertThat(player.attributes().stamina())
                .isEqualTo(staminaByRole.get(player.role())));
        assertThat(staminaByRole).containsEntry(Role.GOALKEEPER, 70).containsEntry(Role.DEFENDER, 70)
                .containsEntry(Role.MIDFIELDER, 78).containsEntry(Role.FORWARD, 66);
    }

    @Test
    void theDefaultStaminaStaysInTheScaleFromTheWeakestForwardToTheStrongestMidfielder() {
        List<Squad> squads = noAgeEffectGenerator.generate(11L);
        List<Integer> staminas = squads.stream()
                .flatMap(squad -> squad.players().stream())
                .map(player -> player.attributes().stamina())
                .toList();

        assertThat(staminas).allMatch(stamina -> stamina >= 51 && stamina <= 88);
    }

    @Test
    void aStaminaOffsetThatTakesAStrengthOfTheBenchOutOfTheScaleIsRejectedNamingRoleStrengthAndValue() {
        Map<Role, Integer> staminaOffsets = new EnumMap<>(profiles.staminaOffsetByRole());
        staminaOffsets.put(Role.MIDFIELDER, 21);
        RoleProfiles tooHigh = new RoleProfiles(profiles.offsetsByRole(), staminaOffsets);

        assertThatThrownBy(() -> new LeagueGenerator(config, tooHigh))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("MIDFIELDER")
                .hasMessageContaining("strength 80")
                .hasMessageContaining("was 101");
    }

    @Test
    void aStaminaOffsetThatTakesTheWeakestStrengthBelowTheScaleIsRejected() {
        Map<Role, Integer> staminaOffsets = new EnumMap<>(profiles.staminaOffsetByRole());
        staminaOffsets.put(Role.FORWARD, -55);
        RoleProfiles tooLow = new RoleProfiles(profiles.offsetsByRole(), staminaOffsets);

        assertThatThrownBy(() -> new LeagueGenerator(config, tooLow))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("FORWARD")
                .hasMessageContaining("strength 55")
                .hasMessageContaining("was 0");
    }

    @Test
    void roleProfilesWithoutAStaminaOffsetForSomeRoleAreRejected() {
        Map<Role, Integer> staminaOffsets = new EnumMap<>(profiles.staminaOffsetByRole());
        staminaOffsets.remove(Role.DEFENDER);

        assertThatThrownBy(() -> new RoleProfiles(profiles.offsetsByRole(), staminaOffsets))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("DEFENDER");
    }

    @Test
    void aProfileWhoseOffsetsDoNotAddUpToZeroIsRejected() {
        assertThatThrownBy(() -> new AttributeOffsets(1, 0, 0, 0, 0, 0, 0, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("add up to zero");
    }

    @Test
    void everyAttributeStaysWithinTheVariationAroundStrengthPlusOffset() {
        for (long seed = 1; seed <= 20; seed++) {
            List<Squad> squads = noAgeEffectGenerator.generate(seed);
            for (int index = 0; index < squads.size(); index++) {
                assertVariationWithinBound(squads.get(index), noAgeEffectGenerator.strengthOf(index));
            }
        }
    }

    @Test
    void everyAttributeIsInTheScaleWithoutAnyClippingAtTheWeakestAndStrongestStrength() {
        List<Squad> squads = noAgeEffectGenerator.generate(11L);
        Squad weakest = squads.get(0);
        Squad strongest = squads.get(squads.size() - 1);

        for (Squad squad : List.of(weakest, strongest)) {
            for (Player player : squad.players()) {
                assertThat(attributeValues(player.attributes()))
                        .allMatch(value -> value >= PlayerAttributes.MIN_VALUE && value <= PlayerAttributes.MAX_VALUE);
            }
        }
        assertThat(generator.strengthOf(0)).isEqualTo(55);
        assertThat(generator.strengthOf(19)).isEqualTo(80);
    }

    @Test
    void theEightAttributesOfTheWeakestAndStrongestSquadAreTheOnesFixedWithTheAgeOfTheStart() {
        List<Squad> squads = generator.generate(7L);

        assertThat(attributeRows(squads.get(0))).isEqualTo(WEAKEST_SQUAD_ATTRIBUTES_OF_SEED_7);
        assertThat(attributeRows(squads.get(squads.size() - 1))).isEqualTo(STRONGEST_SQUAD_ATTRIBUTES_OF_SEED_7);
    }

    @Test
    void theSameSeedGivesTheSameLeagueAndAnotherSeedADifferentOne() {
        assertThat(generator.generate(5L)).isEqualTo(generator.generate(5L));
        assertThat(generator.generate(5L)).isNotEqualTo(generator.generate(6L));
    }

    private void assertVariationWithinBound(Squad squad, int strength) {
        int bound = config.individualVariation();
        for (Player player : squad.players()) {
            AttributeOffsets offsets = profiles.offsetsOf(player.role());
            List<Integer> centres = attributeValues(offsets, strength);
            List<Integer> values = attributeValues(player.attributes());
            for (int position = 0; position < values.size(); position++) {
                int deviation = values.get(position) - centres.get(position);
                assertThat(Math.abs(deviation)).as("%s attribute %d", player.name(), position).isLessThanOrEqualTo(bound);
            }
        }
    }

    private List<Integer> attributeValues(AttributeOffsets offsets, int strength) {
        return List.of(strength + offsets.passing(), strength + offsets.dribbling(),
                strength + offsets.shooting(), strength + offsets.tackling(), strength + offsets.positioning(),
                strength + offsets.pace(), strength + offsets.aerial(), strength + offsets.goalkeeping());
    }

    private List<Integer> attributeValues(PlayerAttributes attributes) {
        return List.of(attributes.passing(), attributes.dribbling(), attributes.shooting(), attributes.tackling(),
                attributes.positioning(), attributes.pace(), attributes.aerial(), attributes.goalkeeping());
    }

    private List<List<Integer>> attributeRows(Squad squad) {
        return squad.players().stream().map(player -> attributeValues(player.attributes())).toList();
    }

    private long countOf(List<Player> players, Role role) {
        return players.stream().filter(player -> player.role() == role).count();
    }
}

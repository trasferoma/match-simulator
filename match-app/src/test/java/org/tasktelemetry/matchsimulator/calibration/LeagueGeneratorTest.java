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
            List.of(51, 47, 51, 52, 64, 52, 61, 70),
            List.of(49, 41, 38, 61, 61, 52, 59, 35),
            List.of(52, 43, 44, 58, 58, 50, 58, 39),
            List.of(54, 50, 47, 67, 65, 58, 68, 44),
            List.of(52, 42, 45, 58, 62, 50, 57, 41),
            List.of(59, 58, 49, 55, 52, 51, 47, 26),
            List.of(73, 62, 56, 59, 59, 62, 57, 35),
            List.of(67, 60, 51, 54, 59, 55, 51, 29),
            List.of(67, 64, 54, 61, 58, 57, 50, 30),
            List.of(60, 65, 70, 44, 58, 65, 61, 33),
            List.of(53, 61, 69, 43, 59, 65, 60, 31),
            List.of(54, 50, 52, 53, 67, 54, 60, 76),
            List.of(48, 43, 46, 65, 64, 51, 63, 41),
            List.of(55, 49, 51, 69, 67, 54, 61, 46),
            List.of(66, 60, 59, 63, 61, 61, 52, 33),
            List.of(70, 66, 55, 64, 62, 56, 52, 34),
            List.of(56, 67, 68, 43, 58, 65, 60, 35),
            List.of(61, 68, 68, 40, 61, 64, 62, 29),
            List.of(54, 49, 46, 63, 66, 53, 67, 41),
            List.of(51, 49, 42, 64, 65, 52, 58, 41),
            List.of(62, 57, 46, 50, 54, 49, 45, 27));

    private static final List<List<Integer>> STRONGEST_SQUAD_ATTRIBUTES_OF_SEED_7 = List.of(
            List.of(76, 79, 73, 74, 91, 78, 85, 100),
            List.of(82, 77, 75, 90, 93, 79, 87, 66),
            List.of(78, 75, 72, 92, 91, 78, 92, 68),
            List.of(74, 69, 66, 84, 88, 79, 84, 66),
            List.of(82, 77, 76, 94, 89, 80, 89, 70),
            List.of(94, 89, 83, 87, 81, 79, 76, 53),
            List.of(93, 90, 79, 84, 84, 84, 77, 56),
            List.of(95, 88, 83, 82, 84, 84, 79, 55),
            List.of(89, 81, 77, 84, 83, 80, 73, 54),
            List.of(75, 82, 87, 57, 76, 83, 80, 48),
            List.of(83, 89, 97, 67, 81, 92, 83, 55),
            List.of(76, 77, 77, 77, 89, 75, 84, 96),
            List.of(76, 73, 66, 89, 85, 75, 87, 63),
            List.of(74, 69, 69, 85, 84, 79, 88, 67),
            List.of(96, 88, 84, 88, 88, 82, 76, 55),
            List.of(89, 82, 77, 81, 79, 75, 73, 47),
            List.of(86, 91, 94, 67, 82, 87, 85, 58),
            List.of(80, 89, 89, 64, 80, 88, 84, 53),
            List.of(82, 75, 73, 91, 89, 82, 90, 68),
            List.of(82, 78, 71, 95, 90, 81, 92, 72),
            List.of(91, 85, 82, 83, 84, 86, 75, 61));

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
    void everySquadHasTwentyOnePlayersWithTwoGoalkeepersEightDefendersSevenMidfieldersAndFourForwards() {
        List<Squad> squads = generator.generate(7L);

        assertThat(squads).hasSize(20);
        for (Squad squad : squads) {
            assertThat(squad.players()).hasSize(21);
            assertThat(countOf(squad.players(), Role.GOALKEEPER)).isEqualTo(2);
            assertThat(countOf(squad.players(), Role.DEFENDER)).isEqualTo(8);
            assertThat(countOf(squad.players(), Role.MIDFIELDER)).isEqualTo(7);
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

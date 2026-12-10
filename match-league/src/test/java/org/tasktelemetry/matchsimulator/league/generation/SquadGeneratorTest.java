package org.tasktelemetry.matchsimulator.league.generation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.generation.TalentProfile.TalentRule;

class SquadGeneratorTest {

    private static final int VARIATION = 3;
    private static final List<Role> EXPECTED_ROLES = List.of(
            Role.GOALKEEPER,
            Role.DEFENDER, Role.DEFENDER, Role.DEFENDER, Role.DEFENDER,
            Role.MIDFIELDER, Role.MIDFIELDER, Role.MIDFIELDER, Role.MIDFIELDER,
            Role.FORWARD, Role.FORWARD,
            Role.GOALKEEPER,
            Role.DEFENDER, Role.DEFENDER,
            Role.MIDFIELDER, Role.MIDFIELDER,
            Role.FORWARD, Role.FORWARD,
            Role.DEFENDER, Role.DEFENDER,
            Role.MIDFIELDER);

    private final AgeProfile noAgeEffect = new AgeProfile(17, 36, 26, 31, 0, 0);
    private final RoleProfiles profiles = RoleProfiles.defaults();
    private final SquadGenerator generator = new SquadGenerator(VARIATION, profiles, noAgeEffect);

    @Test
    void theRosterHasTheRolesInTheFixedOrderAndTheNamesOfTheSpecification() {
        SquadSpecification specification = specification(60);

        Squad squad = generator.generate(specification, new MatchRandom(7L));

        List<Role> roles = squad.players().stream().map(Player::role).toList();
        List<String> names = squad.players().stream().map(Player::name).toList();
        assertThat(squad.players()).hasSize(SquadGenerator.ROSTER_SIZE);
        assertThat(roles).isEqualTo(EXPECTED_ROLES);
        assertThat(names).isEqualTo(specification.playerNames());
        assertThat(squad.name()).isEqualTo("Rovers");
        assertThat(squad.coach().name()).isEqualTo("Mister");
        assertThat(squad.coach().attributes().tacticalReading()).isEqualTo(65);
    }

    @Test
    void everyPlayerDrawsTheEightAttributesInTheFixedOrderAroundStrengthPlusOffset() {
        SquadSpecification specification = specification(60);

        Squad squad = generator.generate(specification, new MatchRandom(7L));

        MatchRandom replay = new MatchRandom(7L);
        new RosterAgeSelector(noAgeEffect).select(SquadGenerator.ROSTER_SIZE, replay);
        for (Player player : squad.players()) {
            AttributeOffsets offsets = profiles.offsetsOf(player.role());
            PlayerAttributes attributes = player.attributes();
            assertThat(attributes.passing()).isEqualTo(60 + offsets.passing() + draw(replay));
            assertThat(attributes.dribbling()).isEqualTo(60 + offsets.dribbling() + draw(replay));
            assertThat(attributes.shooting()).isEqualTo(60 + offsets.shooting() + draw(replay));
            assertThat(attributes.tackling()).isEqualTo(60 + offsets.tackling() + draw(replay));
            assertThat(attributes.positioning()).isEqualTo(60 + offsets.positioning() + draw(replay));
            assertThat(attributes.pace()).isEqualTo(60 + offsets.pace() + draw(replay));
            assertThat(attributes.aerial()).isEqualTo(60 + offsets.aerial() + draw(replay));
            assertThat(attributes.goalkeeping()).isEqualTo(60 + offsets.goalkeeping() + draw(replay));
        }
    }

    @Test
    void theStaminaIsTheStrengthPlusTheOffsetOfTheRole() {
        Squad squad = generator.generate(specification(70), new MatchRandom(7L));

        Map<Role, Integer> staminaByRole = new EnumMap<>(Role.class);
        for (Player player : squad.players()) {
            staminaByRole.put(player.role(), player.attributes().stamina());
        }
        assertThat(staminaByRole).containsEntry(Role.GOALKEEPER, 70).containsEntry(Role.DEFENDER, 70)
                .containsEntry(Role.MIDFIELDER, 78).containsEntry(Role.FORWARD, 66);
    }

    @Test
    void theSameSeedGivesTheSameSquadAndTwoSquadsFromOneGeneratorDiffer() {
        SquadSpecification specification = specification(60);

        Squad first = generator.generate(specification, new MatchRandom(7L));
        Squad again = generator.generate(specification, new MatchRandom(7L));

        MatchRandom shared = new MatchRandom(7L);
        Squad firstOfShared = generator.generate(specification, shared);
        Squad secondOfShared = generator.generate(specification, shared);
        assertThat(again).isEqualTo(first);
        assertThat(firstOfShared).isEqualTo(first);
        assertThat(secondOfShared).isNotEqualTo(first);
    }

    @Test
    void aRosterWithTheWrongNumberOfNamesIsRejected() {
        List<String> oneNameShort = playerNames().subList(0, SquadGenerator.ROSTER_SIZE - 1);

        assertThatThrownBy(() -> new SquadSpecification("Rovers", "Mister", 65, oneNameShort, 60))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(String.valueOf(SquadGenerator.ROSTER_SIZE))
                .hasMessageContaining(String.valueOf(SquadGenerator.ROSTER_SIZE - 1));
    }

    @Test
    void aRosterWithDuplicateNamesIsRejected() {
        List<String> names = new ArrayList<>(playerNames());
        names.set(5, names.get(0));

        assertThatThrownBy(() -> new SquadSpecification("Rovers", "Mister", 65, names, 60))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("distinct");
    }

    @Test
    void aStrengthThatTakesTheStaminaOutOfTheScaleIsRejectedNamingRoleAndValue() {
        Map<Role, Integer> staminaOffsets = new EnumMap<>(profiles.staminaOffsetByRole());
        staminaOffsets.put(Role.MIDFIELDER, 41);
        RoleProfiles tooTiring = new RoleProfiles(profiles.offsetsByRole(), staminaOffsets);
        SquadGenerator tiringGenerator = new SquadGenerator(VARIATION, tooTiring, noAgeEffect);

        assertThatThrownBy(() -> tiringGenerator.requireStrengthInScale(60))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("stamina of MIDFIELDER at strength 60")
                .hasMessageContaining("was 101");
        assertThatThrownBy(() -> tiringGenerator.generate(specification(60), new MatchRandom(7L)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("was 101");
    }

    @Test
    void aStrengthThatTakesAnAttributeOutOfTheScaleIsRejectedNamingRoleAttributeAndValue() {
        assertThatThrownBy(() -> generator.requireStrengthInScale(85))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("goalkeeping of GOALKEEPER at strength 85")
                .hasMessageContaining("was 105");
        assertThatThrownBy(() -> generator.requireStrengthInScale(20))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("goalkeeping of")
                .hasMessageContaining("at strength 20")
                .hasMessageContaining("was -7");
    }

    @Test
    void aStrengthWhoseIndividualVariationCanLeaveTheScaleIsRejectedBeforeAnyDraw() {
        assertThatThrownBy(() -> generator.requireStrengthInScale(81))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("goalkeeping of GOALKEEPER at strength 81")
                .hasMessageContaining("was 101");
    }

    @Test
    void aStrengthInTheScaleForEveryRoleIsAccepted() {
        generator.requireStrengthInScale(55);
        generator.requireStrengthInScale(80);
    }

    @Test
    void aSpecificationWithoutTalentsGivesTheSameRosterWhateverTheTalentProfileOfTheGenerator() {
        SquadGenerator withTalentProfile = new SquadGenerator(VARIATION, profiles, noAgeEffect, TalentProfile.defaults());

        Squad withoutTalents = generator.generate(specification(60), new MatchRandom(7L));
        Squad withProfile = withTalentProfile.generate(specification(60), new MatchRandom(7L));

        assertThat(withProfile).isEqualTo(withoutTalents);
    }

    @Test
    void theTalentShiftReachesAllNineAttributesAndComesAfterTheAgesAndBeforeTheAttributes() {
        TalentProfile talentProfile = TalentProfile.defaults();
        TalentRule exactlyOneTalent = new TalentRule(1, 1, 15);
        SquadGenerator talentGenerator = new SquadGenerator(VARIATION, profiles, noAgeEffect, talentProfile);
        SquadSpecification specification = new SquadSpecification(
                "Rovers", "Mister", 65, playerNames(), 50, exactlyOneTalent);

        Squad squad = talentGenerator.generate(specification, new MatchRandom(7L));

        MatchRandom replay = new MatchRandom(7L);
        List<Integer> ages = new RosterAgeSelector(noAgeEffect).select(SquadGenerator.ROSTER_SIZE, replay);
        List<Integer> deviations = new TalentAssigner(talentProfile).deviationsOf(exactlyOneTalent, ages, replay);
        assertThat(deviations).contains(15);
        for (int position = 0; position < SquadGenerator.ROSTER_SIZE; position++) {
            Player player = squad.players().get(position);
            AttributeOffsets offsets = profiles.offsetsOf(player.role());
            int deviation = deviations.get(position);
            PlayerAttributes attributes = player.attributes();
            assertThat(attributes.passing()).isEqualTo(50 + offsets.passing() + deviation + draw(replay));
            assertThat(attributes.dribbling()).isEqualTo(50 + offsets.dribbling() + deviation + draw(replay));
            assertThat(attributes.shooting()).isEqualTo(50 + offsets.shooting() + deviation + draw(replay));
            assertThat(attributes.tackling()).isEqualTo(50 + offsets.tackling() + deviation + draw(replay));
            assertThat(attributes.positioning()).isEqualTo(50 + offsets.positioning() + deviation + draw(replay));
            assertThat(attributes.pace()).isEqualTo(50 + offsets.pace() + deviation + draw(replay));
            assertThat(attributes.aerial()).isEqualTo(50 + offsets.aerial() + deviation + draw(replay));
            assertThat(attributes.goalkeeping()).isEqualTo(50 + offsets.goalkeeping() + deviation + draw(replay));
            assertThat(attributes.stamina()).isEqualTo(50 + profiles.staminaOffsetOf(player.role()) + deviation);
        }
    }

    @Test
    void aTalentCanTakeAnAttributeOutOfTheScaleSoTheGuardNamesTheValueWithTheRule() {
        TalentRule oneOrTwoTalents = new TalentRule(1, 2, 15);

        generator.requireStrengthInScale(66);
        assertThatThrownBy(() -> generator.requireStrengthInScale(66, oneOrTwoTalents))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("goalkeeping of GOALKEEPER at strength 66")
                .hasMessageContaining("was 101");
    }

    @Test
    void theCompensationCanTakeAnAttributeBelowTheScaleSoTheGuardNamesTheValueWithTheRule() {
        TalentRule oneOrTwoTalents = new TalentRule(1, 2, 15);

        generator.requireStrengthInScale(29);
        assertThatThrownBy(() -> generator.requireStrengthInScale(29, oneOrTwoTalents))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at strength 29")
                .hasMessageContaining("was 0");
    }

    private int draw(MatchRandom random) {
        return random.nextIntInclusive(-VARIATION, VARIATION);
    }

    private SquadSpecification specification(int strength) {
        return new SquadSpecification("Rovers", "Mister", 65, playerNames(), strength);
    }

    private List<String> playerNames() {
        return IntStream.rangeClosed(1, SquadGenerator.ROSTER_SIZE)
                .mapToObj(position -> "Rovers P" + position)
                .toList();
    }
}

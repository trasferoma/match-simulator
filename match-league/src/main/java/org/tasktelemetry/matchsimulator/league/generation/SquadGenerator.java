package org.tasktelemetry.matchsimulator.league.generation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.coach.squad.CoachAttributes;
import org.tasktelemetry.matchsimulator.coach.squad.CoachProfile;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.generation.TalentProfile.TalentRule;

public final class SquadGenerator {

    private static final List<Role> ROSTER_ROLES = List.of(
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

    public static final int ROSTER_SIZE = ROSTER_ROLES.size();

    private static final TalentProfile NO_TALENTS = TalentProfile.none();
    private static final TalentRule NO_TALENT_RULE = TalentRule.none();

    private final int individualVariation;
    private final RoleProfiles profiles;
    private final AgeProfile ageProfile;
    private final RosterAgeSelector ageSelector;
    private final TalentAssigner talentAssigner;

    public SquadGenerator(int individualVariation, RoleProfiles profiles, AgeProfile ageProfile) {
        this(individualVariation, profiles, ageProfile, NO_TALENTS);
    }

    public SquadGenerator(
            int individualVariation, RoleProfiles profiles, AgeProfile ageProfile, TalentProfile talents) {
        if (individualVariation < 0) {
            throw new IllegalArgumentException("individual variation must not be negative, was " + individualVariation);
        }
        this.individualVariation = individualVariation;
        this.profiles = Objects.requireNonNull(profiles, "role profiles must not be null");
        this.ageProfile = Objects.requireNonNull(ageProfile, "age profile must not be null");
        this.ageSelector = new RosterAgeSelector(ageProfile);
        this.talentAssigner = new TalentAssigner(talents);
    }

    public Squad generate(SquadSpecification specification, MatchRandom random) {
        Objects.requireNonNull(specification, "specification must not be null");
        Objects.requireNonNull(random, "random must not be null");
        requireStrengthInScale(specification.strength(), specification.talentRule());
        List<Player> players = generatePlayers(specification, random);
        CoachProfile coach = generateCoach(specification);
        return new Squad(specification.squadName(), coach, players);
    }

    public void requireStrengthInScale(int strength) {
        requireStrengthInScale(strength, NO_TALENT_RULE);
    }

    public void requireStrengthInScale(int strength, TalentRule talentRule) {
        for (Role role : Role.values()) {
            requireAttributesInScale(role, strength, talentRule);
            int stamina = staminaOf(role, strength);
            int lowestStamina = stamina - talentRule.maximumCompensation();
            int highestStamina = stamina + talentRule.talentBonus();
            requireInScale("stamina", role, strength, lowestStamina);
            requireInScale("stamina", role, strength, highestStamina);
        }
    }

    private CoachProfile generateCoach(SquadSpecification specification) {
        CoachAttributes attributes = new CoachAttributes(specification.coachTacticalReading());
        return new CoachProfile(specification.coachName(), attributes);
    }

    private List<Player> generatePlayers(SquadSpecification specification, MatchRandom random) {
        List<Integer> ages = ageSelector.select(ROSTER_SIZE, random);
        List<Integer> ageShifts = ageProfile.shiftsOf(ages);
        List<Integer> talentShifts = talentAssigner.deviationsOf(specification.talentRule(), ages, random);
        List<Player> players = new ArrayList<>();
        for (int position = 0; position < ROSTER_ROLES.size(); position++) {
            Role role = ROSTER_ROLES.get(position);
            String playerName = specification.playerNames().get(position);
            int individualShift = ageShifts.get(position) + talentShifts.get(position);
            PlayerAttributes attributes = generateAttributes(
                    role, specification.strength(), individualShift, random);
            int age = ages.get(position);
            Player player = new Player(playerName, role, age, attributes);
            players.add(player);
        }
        return players;
    }

    private PlayerAttributes generateAttributes(Role role, int strength, int individualShift, MatchRandom random) {
        AttributeOffsets offsets = profiles.offsetsOf(role);
        int passing = rate(strength, offsets.passing(), individualShift, random);
        int dribbling = rate(strength, offsets.dribbling(), individualShift, random);
        int shooting = rate(strength, offsets.shooting(), individualShift, random);
        int tackling = rate(strength, offsets.tackling(), individualShift, random);
        int positioning = rate(strength, offsets.positioning(), individualShift, random);
        int pace = rate(strength, offsets.pace(), individualShift, random);
        int aerial = rate(strength, offsets.aerial(), individualShift, random);
        int goalkeeping = rate(strength, offsets.goalkeeping(), individualShift, random);
        int baseStamina = staminaOf(role, strength);
        int stamina = clipToScale(baseStamina + individualShift);
        return new PlayerAttributes(passing, dribbling, shooting, tackling, positioning, pace, aerial, goalkeeping,
                stamina);
    }

    private int staminaOf(Role role, int strength) {
        return strength + profiles.staminaOffsetOf(role);
    }

    private int rate(int strength, int offset, int individualShift, MatchRandom random) {
        int variation = drawVariation(random);
        return clipToScale(strength + offset + variation + individualShift);
    }

    private int clipToScale(int value) {
        int atLeastMinimum = Math.max(value, PlayerAttributes.MIN_VALUE);
        return Math.min(atLeastMinimum, PlayerAttributes.MAX_VALUE);
    }

    private int drawVariation(MatchRandom random) {
        return random.nextIntInclusive(-individualVariation, individualVariation);
    }

    private void requireAttributesInScale(Role role, int strength, TalentRule talentRule) {
        AttributeOffsets offsets = profiles.offsetsOf(role);
        requireDrawnAttributeInScale("passing", role, strength, offsets.passing(), talentRule);
        requireDrawnAttributeInScale("dribbling", role, strength, offsets.dribbling(), talentRule);
        requireDrawnAttributeInScale("shooting", role, strength, offsets.shooting(), talentRule);
        requireDrawnAttributeInScale("tackling", role, strength, offsets.tackling(), talentRule);
        requireDrawnAttributeInScale("positioning", role, strength, offsets.positioning(), talentRule);
        requireDrawnAttributeInScale("pace", role, strength, offsets.pace(), talentRule);
        requireDrawnAttributeInScale("aerial", role, strength, offsets.aerial(), talentRule);
        requireDrawnAttributeInScale("goalkeeping", role, strength, offsets.goalkeeping(), talentRule);
    }

    private void requireDrawnAttributeInScale(
            String attribute, Role role, int strength, int offset, TalentRule talentRule) {
        int center = strength + offset;
        int lowest = center - individualVariation - talentRule.maximumCompensation();
        int highest = center + individualVariation + talentRule.talentBonus();
        requireInScale(attribute, role, strength, lowest);
        requireInScale(attribute, role, strength, highest);
    }

    private void requireInScale(String attribute, Role role, int strength, int value) {
        boolean isInScale = value >= PlayerAttributes.MIN_VALUE && value <= PlayerAttributes.MAX_VALUE;
        if (!isInScale) {
            throw new IllegalArgumentException(attribute + " of " + role + " at strength " + strength
                    + " must be between " + PlayerAttributes.MIN_VALUE + " and " + PlayerAttributes.MAX_VALUE
                    + ", was " + value);
        }
    }
}

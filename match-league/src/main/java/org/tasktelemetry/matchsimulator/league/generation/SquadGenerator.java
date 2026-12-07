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

public final class SquadGenerator {

    public static final int ROSTER_SIZE = 18;

    private static final List<Role> ROSTER_ROLES = List.of(
            Role.GOALKEEPER,
            Role.DEFENDER, Role.DEFENDER, Role.DEFENDER, Role.DEFENDER,
            Role.MIDFIELDER, Role.MIDFIELDER, Role.MIDFIELDER, Role.MIDFIELDER,
            Role.FORWARD, Role.FORWARD,
            Role.GOALKEEPER,
            Role.DEFENDER, Role.DEFENDER,
            Role.MIDFIELDER, Role.MIDFIELDER,
            Role.FORWARD, Role.FORWARD);

    private final int individualVariation;
    private final RoleProfiles profiles;

    public SquadGenerator(int individualVariation, RoleProfiles profiles) {
        if (individualVariation < 0) {
            throw new IllegalArgumentException("individual variation must not be negative, was " + individualVariation);
        }
        this.individualVariation = individualVariation;
        this.profiles = Objects.requireNonNull(profiles, "role profiles must not be null");
    }

    public Squad generate(SquadSpecification specification, MatchRandom random) {
        Objects.requireNonNull(specification, "specification must not be null");
        Objects.requireNonNull(random, "random must not be null");
        requireStrengthInScale(specification.strength());
        List<Player> players = generatePlayers(specification, random);
        CoachProfile coach = generateCoach(specification);
        return new Squad(specification.squadName(), coach, players);
    }

    public void requireStrengthInScale(int strength) {
        for (Role role : Role.values()) {
            requireAttributesInScale(role, strength);
            int stamina = staminaOf(role, strength);
            requireInScale("stamina", role, strength, stamina);
        }
    }

    private CoachProfile generateCoach(SquadSpecification specification) {
        CoachAttributes attributes = new CoachAttributes(specification.coachTacticalReading());
        return new CoachProfile(specification.coachName(), attributes);
    }

    private List<Player> generatePlayers(SquadSpecification specification, MatchRandom random) {
        List<Player> players = new ArrayList<>();
        for (int position = 0; position < ROSTER_ROLES.size(); position++) {
            Role role = ROSTER_ROLES.get(position);
            String playerName = specification.playerNames().get(position);
            PlayerAttributes attributes = generateAttributes(role, specification.strength(), random);
            Player player = new Player(playerName, role, attributes);
            players.add(player);
        }
        return players;
    }

    private PlayerAttributes generateAttributes(Role role, int strength, MatchRandom random) {
        AttributeOffsets offsets = profiles.offsetsOf(role);
        int passing = rate(strength, offsets.passing(), random);
        int dribbling = rate(strength, offsets.dribbling(), random);
        int shooting = rate(strength, offsets.shooting(), random);
        int tackling = rate(strength, offsets.tackling(), random);
        int positioning = rate(strength, offsets.positioning(), random);
        int pace = rate(strength, offsets.pace(), random);
        int aerial = rate(strength, offsets.aerial(), random);
        int goalkeeping = rate(strength, offsets.goalkeeping(), random);
        int stamina = staminaOf(role, strength);
        return new PlayerAttributes(passing, dribbling, shooting, tackling, positioning, pace, aerial, goalkeeping,
                stamina);
    }

    private int staminaOf(Role role, int strength) {
        return strength + profiles.staminaOffsetOf(role);
    }

    private int rate(int strength, int offset, MatchRandom random) {
        int variation = drawVariation(random);
        return strength + offset + variation;
    }

    private int drawVariation(MatchRandom random) {
        return random.nextIntInclusive(-individualVariation, individualVariation);
    }

    private void requireAttributesInScale(Role role, int strength) {
        AttributeOffsets offsets = profiles.offsetsOf(role);
        requireDrawnAttributeInScale("passing", role, strength, offsets.passing());
        requireDrawnAttributeInScale("dribbling", role, strength, offsets.dribbling());
        requireDrawnAttributeInScale("shooting", role, strength, offsets.shooting());
        requireDrawnAttributeInScale("tackling", role, strength, offsets.tackling());
        requireDrawnAttributeInScale("positioning", role, strength, offsets.positioning());
        requireDrawnAttributeInScale("pace", role, strength, offsets.pace());
        requireDrawnAttributeInScale("aerial", role, strength, offsets.aerial());
        requireDrawnAttributeInScale("goalkeeping", role, strength, offsets.goalkeeping());
    }

    private void requireDrawnAttributeInScale(String attribute, Role role, int strength, int offset) {
        int center = strength + offset;
        requireInScale(attribute, role, strength, center - individualVariation);
        requireInScale(attribute, role, strength, center + individualVariation);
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

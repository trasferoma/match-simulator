package org.tasktelemetry.matchsimulator.dugout;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public final class StarRater {

    public static final int MAX_STARS = 5;

    private final RoleSkills roleSkills;
    private final StarScale scale;

    public StarRater() {
        this.roleSkills = new RoleSkills();
        this.scale = StarScale.fullRange();
    }

    public StarRater(StarScale scale) {
        this.roleSkills = new RoleSkills();
        this.scale = Objects.requireNonNull(scale, "scale must not be null");
    }

    public StarRater(RoleSkills roleSkills, StarScale scale) {
        this.roleSkills = Objects.requireNonNull(roleSkills, "role skills must not be null");
        this.scale = Objects.requireNonNull(scale, "scale must not be null");
    }

    public int starsOf(Player player) {
        double rating = ratingOf(player);
        return scale.starsFor(rating);
    }

    public double ratingOf(Player player) {
        Objects.requireNonNull(player, "player must not be null");
        return ratingOf(player.role(), player.attributes());
    }

    public double ratingOf(Role role, PlayerAttributes attributes) {
        Objects.requireNonNull(attributes, "attributes must not be null");
        List<Skill> keySkills = roleSkills.keySkillsOf(role);
        return keySkills.stream()
                .mapToInt(skill -> skill.valueIn(attributes))
                .average()
                .orElseThrow();
    }
}

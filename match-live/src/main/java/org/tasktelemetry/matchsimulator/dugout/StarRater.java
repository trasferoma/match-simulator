package org.tasktelemetry.matchsimulator.dugout;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;

public final class StarRater {

    public static final int MAX_STARS = 5;

    private static final int BAND_WIDTH = PlayerAttributes.MAX_VALUE / MAX_STARS;

    private final RoleSkills roleSkills;

    public StarRater() {
        RoleSkills standardRoleSkills = new RoleSkills();
        this.roleSkills = standardRoleSkills;
    }

    public StarRater(RoleSkills roleSkills) {
        this.roleSkills = Objects.requireNonNull(roleSkills, "role skills must not be null");
    }

    public int starsOf(Player player) {
        double average = averageOfKeySkills(player);
        long roundedAverage = Math.round(average);
        return (int) (roundedAverage - PlayerAttributes.MIN_VALUE) / BAND_WIDTH + 1;
    }

    private double averageOfKeySkills(Player player) {
        PlayerAttributes attributes = player.attributes();
        List<Skill> keySkills = roleSkills.keySkillsOf(player.role());
        return keySkills.stream()
                .mapToInt(skill -> skill.valueIn(attributes))
                .average()
                .orElseThrow();
    }
}

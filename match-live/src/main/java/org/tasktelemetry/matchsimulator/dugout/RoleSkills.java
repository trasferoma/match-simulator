package org.tasktelemetry.matchsimulator.dugout;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Role;

public final class RoleSkills {

    private static final List<Skill> GOALKEEPER_SKILLS = List.of(
            Skill.GOALKEEPING, Skill.POSITIONING, Skill.AERIAL);
    private static final List<Skill> DEFENDER_SKILLS = List.of(
            Skill.TACKLING, Skill.POSITIONING, Skill.AERIAL, Skill.PACE);
    private static final List<Skill> MIDFIELDER_SKILLS = List.of(
            Skill.PASSING, Skill.DRIBBLING, Skill.TACKLING, Skill.POSITIONING, Skill.STAMINA);
    private static final List<Skill> FORWARD_SKILLS = List.of(
            Skill.SHOOTING, Skill.DRIBBLING, Skill.PACE, Skill.POSITIONING);

    private static final Map<Role, List<Skill>> KEY_SKILLS_BY_ROLE = Map.of(
            Role.GOALKEEPER, GOALKEEPER_SKILLS,
            Role.DEFENDER, DEFENDER_SKILLS,
            Role.MIDFIELDER, MIDFIELDER_SKILLS,
            Role.FORWARD, FORWARD_SKILLS);

    public List<Skill> keySkillsOf(Role role) {
        Objects.requireNonNull(role, "role must not be null");
        return KEY_SKILLS_BY_ROLE.get(role);
    }

    public boolean isKeySkill(Role role, Skill skill) {
        Objects.requireNonNull(skill, "skill must not be null");
        List<Skill> keySkills = keySkillsOf(role);
        return keySkills.contains(skill);
    }
}

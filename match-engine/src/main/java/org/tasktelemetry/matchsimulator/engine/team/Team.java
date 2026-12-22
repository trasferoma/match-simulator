package org.tasktelemetry.matchsimulator.engine.team;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public record Team(String name, PlayStyle style, List<Player> starters, List<Player> bench,
        Map<Player, Role> startingSectors, double strengthFactor) {

    public static final int STARTERS_COUNT = 11;
    public static final double NEUTRAL_STRENGTH_FACTOR = 1.0;

    public Team {
        Objects.requireNonNull(name, "team name must not be null");
        Objects.requireNonNull(style, "team style must not be null");
        Objects.requireNonNull(starters, "team starters must not be null");
        Objects.requireNonNull(bench, "team bench must not be null");
        Objects.requireNonNull(startingSectors, "team starting sectors must not be null");
        requireNameNotBlank(name);
        requireValidStrengthFactor(strengthFactor);
        starters = List.copyOf(starters);
        bench = List.copyOf(bench);
        Map<Player, Role> sectorsCopy = new LinkedHashMap<>(startingSectors);
        startingSectors = Collections.unmodifiableMap(sectorsCopy);
        requireStartersCount(starters);
        requireStartingSectorsOfStarters(starters, startingSectors);
        requireExactlyOneGoalkeeper(starters, startingSectors);
        requireAtLeastOne(starters, startingSectors, Role.DEFENDER);
        requireAtLeastOne(starters, startingSectors, Role.MIDFIELDER);
        requireAtLeastOne(starters, startingSectors, Role.FORWARD);
        requireUniqueNames(starters, bench);
    }

    public Team(String name, PlayStyle style, List<Player> starters, List<Player> bench,
            Map<Player, Role> startingSectors) {
        this(name, style, starters, bench, startingSectors, NEUTRAL_STRENGTH_FACTOR);
    }

    public Team(String name, PlayStyle style, List<Player> starters, List<Player> bench) {
        this(name, style, starters, bench, new LinkedHashMap<>());
    }

    public Team withStrengthFactor(double factor) {
        return new Team(name, style, starters, bench, startingSectors, factor);
    }

    public Role sectorOfStarter(Player starter) {
        Objects.requireNonNull(starter, "starter must not be null");
        if (!starters.contains(starter)) {
            throw new IllegalArgumentException(starter.name() + " is not a starter of " + name);
        }
        return sectorOf(starter, startingSectors);
    }

    private static Role sectorOf(Player starter, Map<Player, Role> startingSectors) {
        return startingSectors.getOrDefault(starter, starter.role());
    }

    private static void requireStartingSectorsOfStarters(List<Player> starters, Map<Player, Role> startingSectors) {
        for (Map.Entry<Player, Role> entry : startingSectors.entrySet()) {
            Player player = entry.getKey();
            Role sector = Objects.requireNonNull(entry.getValue(), "starting sector must not be null");
            if (!starters.contains(player)) {
                String message = "a starting sector is given for " + player.name() + ", who is not a starter";
                throw new TeamRuleViolation(TeamRule.STARTING_SECTOR_NOT_A_STARTER, message, player.name());
            }
            if (sector == player.role()) {
                String message = "the starting sector of " + player.name() + " is already its role";
                throw new TeamRuleViolation(TeamRule.STARTING_SECTOR_REDUNDANT, message, player.name());
            }
        }
    }

    private static void requireValidStrengthFactor(double strengthFactor) {
        if (!Double.isFinite(strengthFactor) || strengthFactor <= 0.0) {
            throw new IllegalArgumentException("team strength factor must be finite and greater than zero, found "
                    + strengthFactor);
        }
    }

    private static void requireNameNotBlank(String name) {
        if (name.isBlank()) {
            throw new TeamRuleViolation(TeamRule.TEAM_NAME_BLANK, "team name must not be blank");
        }
    }

    private static void requireStartersCount(List<Player> starters) {
        if (starters.size() != STARTERS_COUNT) {
            String message = "a team must have exactly " + STARTERS_COUNT + " starters, found " + starters.size();
            throw new TeamRuleViolation(TeamRule.STARTERS_COUNT, message, STARTERS_COUNT, starters.size());
        }
    }

    private static void requireExactlyOneGoalkeeper(List<Player> starters, Map<Player, Role> startingSectors) {
        long goalkeepers = countOf(starters, startingSectors, Role.GOALKEEPER);
        if (goalkeepers != 1) {
            String message = "a team must have exactly one goalkeeper among the starters, found " + goalkeepers;
            throw new TeamRuleViolation(TeamRule.ONE_GOALKEEPER, message, goalkeepers);
        }
    }

    private static void requireAtLeastOne(List<Player> starters, Map<Player, Role> startingSectors, Role role) {
        if (countOf(starters, startingSectors, role) == 0) {
            String roleName = role.name().toLowerCase(Locale.ROOT);
            String message = "a team must have at least one " + roleName + " among the starters";
            throw new TeamRuleViolation(TeamRule.ROLE_MISSING, message, role);
        }
    }

    private static void requireUniqueNames(List<Player> starters, List<Player> bench) {
        List<Player> squad = new ArrayList<>(starters);
        squad.addAll(bench);
        Set<String> seenNames = new LinkedHashSet<>();
        for (Player player : squad) {
            if (!seenNames.add(player.name())) {
                String message = "player names must be unique among starters and bench, repeated: " + player.name();
                throw new TeamRuleViolation(TeamRule.PLAYER_NAME_REPEATED, message, player.name());
            }
        }
    }

    private static long countOf(List<Player> starters, Map<Player, Role> startingSectors, Role sector) {
        return starters.stream()
                .filter(starter -> sectorOf(starter, startingSectors) == sector)
                .count();
    }
}

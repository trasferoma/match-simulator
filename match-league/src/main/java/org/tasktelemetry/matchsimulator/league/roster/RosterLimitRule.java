package org.tasktelemetry.matchsimulator.league.roster;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.market.ListingOutcome;
import org.tasktelemetry.matchsimulator.league.market.PurchaseOutcome;

public final class RosterLimitRule {

    private static final List<Role> ROLES = List.of(Role.values());

    private final RosterLimitsProfile profile;

    private RosterLimitRule(RosterLimitsProfile profile) {
        this.profile = profile;
    }

    public static RosterLimitRule of(RosterLimitsProfile profile) {
        Objects.requireNonNull(profile, "roster limits profile must not be null");
        return new RosterLimitRule(profile);
    }

    public Optional<ListingOutcome> exitRefusal(Squad squad, List<String> leavingNames) {
        Objects.requireNonNull(squad, "squad must not be null");
        Objects.requireNonNull(leavingNames, "leaving names must not be null");
        List<Player> leaving = findLeavingPlayers(squad, leavingNames);
        if (leaving.isEmpty()) {
            return Optional.empty();
        }
        if (findRoleShortAfterExit(squad, leaving).isPresent()) {
            return Optional.of(ListingOutcome.BELOW_ROLE_MINIMUM);
        }
        if (isBelowTotalMinimumAfterExit(squad, leaving)) {
            return Optional.of(ListingOutcome.BELOW_ROSTER_MINIMUM);
        }
        return Optional.empty();
    }

    public Optional<Role> refusedRole(Squad squad, List<String> leavingNames) {
        Objects.requireNonNull(squad, "squad must not be null");
        Objects.requireNonNull(leavingNames, "leaving names must not be null");
        List<Player> leaving = findLeavingPlayers(squad, leavingNames);
        return findRoleShortAfterExit(squad, leaving);
    }

    public Optional<PurchaseOutcome> entryRefusal(Squad squad) {
        if (isAtMaximum(squad)) {
            return Optional.of(PurchaseOutcome.ROSTER_FULL);
        }
        return Optional.empty();
    }

    public boolean isAtMaximum(Squad squad) {
        Objects.requireNonNull(squad, "squad must not be null");
        return squad.players().size() >= profile.maximumPlayers();
    }

    public boolean isBelowMinimum(Squad squad) {
        Objects.requireNonNull(squad, "squad must not be null");
        boolean belowTotalMinimum = squad.players().size() < profile.minimumPlayers();
        return belowTotalMinimum || findFirstRoleBelowMinimum(squad).isPresent();
    }

    public Optional<Role> roleToRestore(Squad squad) {
        Objects.requireNonNull(squad, "squad must not be null");
        Optional<Role> roleBelowMinimum = findFirstRoleBelowMinimum(squad);
        if (roleBelowMinimum.isPresent()) {
            return roleBelowMinimum;
        }
        if (squad.players().size() >= profile.minimumPlayers()) {
            return Optional.empty();
        }
        Role farthestRole = findRoleFarthestFromTarget(squad);
        return Optional.of(farthestRole);
    }

    public int replacementsNeeded(Squad squad) {
        Objects.requireNonNull(squad, "squad must not be null");
        int missingInRoles = ROLES.stream()
                .mapToInt(role -> missingToMinimum(squad, role))
                .sum();
        int missingInTotal = profile.minimumPlayers() - squad.players().size();
        return Math.max(missingInRoles, missingInTotal);
    }

    public List<Role> rolesUnderTarget(Squad squad) {
        Objects.requireNonNull(squad, "squad must not be null");
        return ROLES.stream()
                .filter(role -> missingToTarget(squad, role) > 0)
                .toList();
    }

    public int surplusOverMinimum(Squad squad, Role role) {
        Objects.requireNonNull(squad, "squad must not be null");
        Objects.requireNonNull(role, "role must not be null");
        int surplus = countOf(squad.players(), role) - profile.minimumByRole().get(role);
        return Math.max(surplus, 0);
    }

    public int surplusOverTarget(Squad squad, Role role) {
        Objects.requireNonNull(squad, "squad must not be null");
        Objects.requireNonNull(role, "role must not be null");
        int surplus = countOf(squad.players(), role) - profile.targetByRole().get(role);
        return Math.max(surplus, 0);
    }

    private List<Player> findLeavingPlayers(Squad squad, List<String> leavingNames) {
        return leavingNames.stream()
                .distinct()
                .map(name -> findPlayerNamed(squad, name))
                .toList();
    }

    private Player findPlayerNamed(Squad squad, String name) {
        return squad.players().stream()
                .filter(player -> player.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "player " + name + " is not in the squad " + squad.name()));
    }

    private boolean isBelowTotalMinimumAfterExit(Squad squad, List<Player> leaving) {
        int remaining = squad.players().size() - leaving.size();
        return remaining < profile.minimumPlayers();
    }

    private Optional<Role> findRoleShortAfterExit(Squad squad, List<Player> leaving) {
        return ROLES.stream()
                .filter(role -> isShortAfterExit(squad, leaving, role))
                .findFirst();
    }

    private boolean isShortAfterExit(Squad squad, List<Player> leaving, Role role) {
        int leavingInRole = countOf(leaving, role);
        int remainingInRole = countOf(squad.players(), role) - leavingInRole;
        return leavingInRole > 0 && remainingInRole < profile.minimumByRole().get(role);
    }

    private Optional<Role> findFirstRoleBelowMinimum(Squad squad) {
        return ROLES.stream()
                .filter(role -> missingToMinimum(squad, role) > 0)
                .findFirst();
    }

    private Role findRoleFarthestFromTarget(Squad squad) {
        Role farthest = ROLES.get(0);
        for (Role role : ROLES) {
            if (missingToTarget(squad, role) > missingToTarget(squad, farthest)) {
                farthest = role;
            }
        }
        return farthest;
    }

    private int missingToMinimum(Squad squad, Role role) {
        int missing = profile.minimumByRole().get(role) - countOf(squad.players(), role);
        return Math.max(missing, 0);
    }

    private int missingToTarget(Squad squad, Role role) {
        return profile.targetByRole().get(role) - countOf(squad.players(), role);
    }

    private int countOf(List<Player> players, Role role) {
        return (int) players.stream()
                .filter(player -> player.role() == role)
                .count();
    }
}

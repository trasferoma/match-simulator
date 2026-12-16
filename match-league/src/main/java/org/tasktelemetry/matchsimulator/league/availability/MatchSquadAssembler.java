package org.tasktelemetry.matchsimulator.league.availability;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.league.generation.PrimaveraGenerator;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.seed.MatchSeedDeriver;

public final class MatchSquadAssembler {

    private static final Role RESERVE_FILLER_ROLE = Role.MIDFIELDER;

    private final AvailabilityRules rules;
    private final PrimaveraGenerator generator;
    private final MatchSeedDeriver seeds;
    private final CoachConfig config;

    public MatchSquadAssembler(
            AvailabilityRules rules, PrimaveraGenerator generator, MatchSeedDeriver seeds, CoachConfig config) {
        this.rules = Objects.requireNonNull(rules, "availability rules must not be null");
        this.generator = Objects.requireNonNull(generator, "primavera generator must not be null");
        this.seeds = Objects.requireNonNull(seeds, "match seed deriver must not be null");
        this.config = Objects.requireNonNull(config, "coach configuration must not be null");
    }

    public MatchSquad assemble(LeagueTeam team, Absences absences, int round, long matchSeed) {
        Objects.requireNonNull(team, "team must not be null");
        Squad roster = team.squad();
        List<Player> unavailable = findUnavailable(team, absences, round);
        List<Player> available = availablePlayers(roster, unavailable);
        int missingPlayers = countMissingPlayers(available);
        if (missingPlayers <= 0) {
            List<Player> noYouth = List.of();
            return new MatchSquad(roster, unavailable, noYouth);
        }
        List<Player> youth = generateYouth(roster, available, missingPlayers, round, matchSeed);
        Squad squadWithYouth = addYouth(roster, youth);
        return new MatchSquad(squadWithYouth, unavailable, youth);
    }

    private List<Player> findUnavailable(LeagueTeam team, Absences absences, int round) {
        return rules.unavailableOf(team, absences, round);
    }

    private List<Player> availablePlayers(Squad roster, List<Player> unavailable) {
        return roster.players().stream()
                .filter(player -> !unavailable.contains(player))
                .toList();
    }

    private int countMissingPlayers(List<Player> available) {
        int selectablePlayersNeeded = Team.STARTERS_COUNT + config.maximumBenchSize();
        int missingForTheSquad = selectablePlayersNeeded - available.size();
        int missingGoalkeepers = countMissingGoalkeepers(available);
        return Math.max(missingForTheSquad, missingGoalkeepers);
    }

    private int countMissingGoalkeepers(List<Player> available) {
        boolean hasGoalkeeper = available.stream()
                .anyMatch(player -> player.role() == Role.GOALKEEPER);
        return hasGoalkeeper ? 0 : 1;
    }

    private List<Player> generateYouth(
            Squad roster, List<Player> available, int missingPlayers, int round, long matchSeed) {
        List<Role> roles = rolesToFill(available, missingPlayers);
        List<String> takenNames = namesOf(roster);
        long youthSeed = deriveYouthSeed(roster, matchSeed);
        return generatePrimavera(roles, round, takenNames, youthSeed);
    }

    private long deriveYouthSeed(Squad roster, long matchSeed) {
        return seeds.youthSeedOf(matchSeed, roster.name());
    }

    private List<Player> generatePrimavera(List<Role> roles, int round, List<String> takenNames, long youthSeed) {
        return generator.generate(roles, round, takenNames, youthSeed);
    }

    private List<Role> rolesToFill(List<Player> available, int missingPlayers) {
        Comparator<List<Role>> byFewestMissingRoles = Comparator.comparingInt(List::size);
        List<Role> missingRoles = config.formations().formations().stream()
                .map(formation -> missingRolesOf(formation, available))
                .min(byFewestMissingRoles)
                .orElseThrow();
        int rolesFromTheFormation = Math.min(missingRoles.size(), missingPlayers);
        List<Role> formationRoles = missingRoles.subList(0, rolesFromTheFormation);
        int reserveSpots = missingPlayers - rolesFromTheFormation;
        List<Role> reserveRoles = Collections.nCopies(reserveSpots, RESERVE_FILLER_ROLE);
        List<Role> roles = new ArrayList<>(formationRoles);
        roles.addAll(reserveRoles);
        return roles;
    }

    private List<Role> missingRolesOf(Formation formation, List<Player> available) {
        List<Role> missingRoles = new ArrayList<>();
        for (Role role : Role.values()) {
            long availableInRole = available.stream()
                    .filter(player -> player.role() == role)
                    .count();
            int neededInRole = formation.playersIn(role);
            long missingInRole = Math.max(0, neededInRole - availableInRole);
            for (long index = 0; index < missingInRole; index++) {
                missingRoles.add(role);
            }
        }
        return missingRoles;
    }

    private List<String> namesOf(Squad roster) {
        return roster.players().stream()
                .map(Player::name)
                .toList();
    }

    private Squad addYouth(Squad roster, List<Player> youth) {
        List<Player> players = new ArrayList<>(roster.players());
        players.addAll(youth);
        return new Squad(roster.name(), roster.coach(), players);
    }
}

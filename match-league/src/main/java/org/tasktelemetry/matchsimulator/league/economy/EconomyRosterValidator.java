package org.tasktelemetry.matchsimulator.league.economy;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

public final class EconomyRosterValidator {

    public void requireCoherent(League league, LeagueEconomy economy) {
        Objects.requireNonNull(league, "league must not be null");
        Objects.requireNonNull(economy, "economy must not be null");
        Map<String, LeagueTeam> teamsByName = indexTeamsByName(league);
        requireContractsOfRosterPlayers(teamsByName, economy.contracts());
        requireAccountsOfLeagueTeams(teamsByName, economy);
        if (economy.isOpen()) {
            requireAccountForEveryTeam(teamsByName, economy);
            requireContractForEveryRosterPlayer(teamsByName, economy.contracts());
        }
    }

    private static Map<String, LeagueTeam> indexTeamsByName(League league) {
        Map<String, LeagueTeam> teamsByName = new LinkedHashMap<>();
        for (LeagueGroup group : league.groups()) {
            for (LeagueTeam team : group.teams()) {
                teamsByName.put(team.name(), team);
            }
        }
        return teamsByName;
    }

    private static void requireContractsOfRosterPlayers(Map<String, LeagueTeam> teamsByName,
            ContractBook contracts) {
        Set<PlayerKey> contractedPlayers = contracts.entries().keySet();
        for (PlayerKey key : contractedPlayers) {
            LeagueTeam team = teamsByName.get(key.teamName());
            if (team == null) {
                throw new IllegalArgumentException("contract names an unknown team: " + key.teamName());
            }
            if (!isInTheRoster(team, key.playerName())) {
                throw new IllegalArgumentException("contract names a player who is not in the roster of "
                        + key.teamName() + ": " + key.playerName());
            }
        }
    }

    private static void requireAccountsOfLeagueTeams(Map<String, LeagueTeam> teamsByName,
            LeagueEconomy economy) {
        Set<String> accountedTeams = economy.accounts().keySet();
        for (String teamName : accountedTeams) {
            if (!teamsByName.containsKey(teamName)) {
                throw new IllegalArgumentException("account names an unknown team: " + teamName);
            }
        }
    }

    private static void requireAccountForEveryTeam(Map<String, LeagueTeam> teamsByName, LeagueEconomy economy) {
        Set<String> accountedTeams = economy.accounts().keySet();
        for (String teamName : teamsByName.keySet()) {
            if (!accountedTeams.contains(teamName)) {
                throw new IllegalArgumentException("the economy is open but team " + teamName + " has no account");
            }
        }
    }

    private static void requireContractForEveryRosterPlayer(Map<String, LeagueTeam> teamsByName,
            ContractBook contracts) {
        for (LeagueTeam team : teamsByName.values()) {
            for (Player player : team.squad().players()) {
                requireContractOf(contracts, team.name(), player);
            }
        }
    }

    private static void requireContractOf(ContractBook contracts, String teamName, Player player) {
        PlayerKey key = new PlayerKey(teamName, player.name());
        if (contracts.contractOf(key).isEmpty()) {
            throw new IllegalArgumentException("the economy is open but the roster player of " + teamName
                    + " has no contract: " + player.name());
        }
    }

    private static boolean isInTheRoster(LeagueTeam team, String playerName) {
        return team.squad().players().stream()
                .anyMatch(player -> player.name().equals(playerName));
    }
}

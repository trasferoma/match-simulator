package org.tasktelemetry.matchsimulator.league.economy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;

public final class EconomyRosterValidator {

    public void requireCoherent(League league, LeagueEconomy economy) {
        Objects.requireNonNull(league, "league must not be null");
        Objects.requireNonNull(economy, "economy must not be null");
        Map<String, LeagueTeam> teamsByName = indexTeamsByName(league);
        requireContractsOfRosterPlayers(league, economy);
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

    private static void requireContractsOfRosterPlayers(League league, LeagueEconomy economy) {
        Set<PlayerId> contractedPlayers = economy.contracts().entries().keySet();
        for (PlayerId id : contractedPlayers) {
            Optional<String> teamName = league.teamNameOf(id);
            if (teamName.isEmpty()) {
                throw new IllegalArgumentException("contract names a player who is not in any roster: "
                        + id.value());
            }
            if (!economy.accounts().containsKey(teamName.get())) {
                throw new IllegalArgumentException("team " + teamName.get() + " has contracts but no account");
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
            List<PlayerId> ids = team.playerIds();
            for (int position = 0; position < ids.size(); position++) {
                requireContractOf(contracts, team, position);
            }
        }
    }

    private static void requireContractOf(ContractBook contracts, LeagueTeam team, int position) {
        PlayerId id = team.playerIds().get(position);
        if (contracts.contractOf(id).isEmpty()) {
            String playerName = team.squad().players().get(position).name();
            throw new IllegalArgumentException("the economy is open but the roster player of " + team.name()
                    + " has no contract: " + playerName);
        }
    }
}

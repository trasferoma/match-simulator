package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.market.TransferExecutor;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.roster.RosterLimitRule;
import org.tasktelemetry.matchsimulator.league.roster.RosterLimitsProfile;

public final class SeasonObserver {

    private static final int ONE = 1;

    private final RosterLimitRule rosterRule;
    private final RosterLimitsProfile limits;
    private final TransferExecutor executor;
    private final Map<String, Integer> openingBalances;
    private final int startFreeAgents;
    private final int startListings;
    private final Map<String, ClubTally> tallies;
    private final List<ChargedTransfer> transfers = new ArrayList<>();
    private Set<PlayerId> listedBefore;
    private int newListings;

    private SeasonObserver(RosterLimitRule rosterRule, RosterLimitsProfile limits, TransferExecutor executor,
            Map<String, Integer> openingBalances, TransferMarket startMarket, List<String> teamNames) {
        this.rosterRule = rosterRule;
        this.limits = limits;
        this.executor = executor;
        this.openingBalances = openingBalances;
        this.startFreeAgents = startMarket.freeAgents().size();
        this.startListings = startMarket.listings().size();
        this.listedBefore = PlayerIdSetUtility.ofListings(startMarket);
        this.tallies = talliesOf(teamNames);
    }

    public static SeasonObserver start(Season season, MarketProfile profile, TransferExecutor executor) {
        RosterLimitsProfile limits = profile.roster();
        RosterLimitRule rosterRule = RosterLimitRule.of(limits);
        List<LeagueTeam> teams = teamsOf(season.league());
        Map<String, Integer> balances = balancesOf(season, teams);
        List<String> teamNames = namesOf(teams);
        TransferMarket startMarket = season.market();
        SeasonObserver observer = new SeasonObserver(rosterRule, limits, executor, balances, startMarket,
                teamNames);
        observer.observeRosters(season);
        return observer;
    }

    public void afterRound(Season season) {
        observeRosters(season);
        countNewListings(season);
        recordTransfers(season);
    }

    public SeasonObservation result() {
        Map<String, ClubRosterFigures> rosters = new LinkedHashMap<>();
        for (Map.Entry<String, ClubTally> entry : tallies.entrySet()) {
            ClubRosterFigures figures = entry.getValue().figures();
            rosters.put(entry.getKey(), figures);
        }
        return new SeasonObservation(openingBalances, startFreeAgents, startListings, newListings, transfers,
                rosters);
    }

    private void observeRosters(Season season) {
        for (LeagueTeam team : teamsOf(season.league())) {
            ClubTally tally = tallies.get(team.name());
            tally.observe(team.squad());
        }
    }

    private void countNewListings(Season season) {
        Set<PlayerId> listedNow = PlayerIdSetUtility.ofListings(season.market());
        Set<PlayerId> appeared = PlayerIdSetUtility.difference(listedNow, listedBefore);
        newListings += appeared.size();
        listedBefore = listedNow;
    }

    private void recordTransfers(Season season) {
        List<Transfer> roundTransfers = season.market().lastTransfers();
        for (Transfer transfer : roundTransfers) {
            int remainingSalary = executor.remainingSalaryOf(season, transfer.id());
            ChargedTransfer charged = new ChargedTransfer(transfer, remainingSalary);
            transfers.add(charged);
        }
    }

    private static List<String> namesOf(List<LeagueTeam> teams) {
        return teams.stream()
                .map(LeagueTeam::name)
                .toList();
    }

    private static Map<String, Integer> balancesOf(Season season, List<LeagueTeam> teams) {
        Map<String, Integer> balances = new LinkedHashMap<>();
        for (LeagueTeam team : teams) {
            String teamName = team.name();
            ClubAccount account = season.economy().account(teamName);
            balances.put(teamName, account.balanceThousands());
        }
        return balances;
    }

    private Map<String, ClubTally> talliesOf(List<String> teamNames) {
        Map<String, ClubTally> created = new LinkedHashMap<>();
        for (String teamName : teamNames) {
            ClubTally tally = new ClubTally();
            created.put(teamName, tally);
        }
        return created;
    }

    private static List<LeagueTeam> teamsOf(League league) {
        return league.groups().stream()
                .map(LeagueGroup::teams)
                .flatMap(List::stream)
                .toList();
    }

    private final class ClubTally {

        private final List<Integer> sizes = new ArrayList<>();
        private final Map<Role, Integer> belowMinimumByRole = new EnumMap<>(Role.class);
        private final Map<Role, Integer> underTargetByRole = new EnumMap<>(Role.class);
        private final List<Integer> recoveries = new ArrayList<>();
        private int belowMinimumSnapshots;
        private int spellLength;

        private void observe(Squad squad) {
            int size = squad.players().size();
            sizes.add(size);
            countRolesBelowMinimum(squad);
            countRolesUnderTarget(squad);
            trackTheMinimum(squad);
        }

        private ClubRosterFigures figures() {
            int unrecoveredSpells = spellLength > 0 ? ONE : 0;
            return new ClubRosterFigures(sizes, belowMinimumSnapshots, belowMinimumByRole, underTargetByRole,
                    recoveries, unrecoveredSpells);
        }

        private void countRolesBelowMinimum(Squad squad) {
            for (Role role : Role.values()) {
                int minimum = limits.minimumByRole().get(role);
                if (countOf(squad, role) < minimum) {
                    belowMinimumByRole.merge(role, ONE, Integer::sum);
                }
            }
        }

        private void countRolesUnderTarget(Squad squad) {
            for (Role role : rosterRule.rolesUnderTarget(squad)) {
                underTargetByRole.merge(role, ONE, Integer::sum);
            }
        }

        private void trackTheMinimum(Squad squad) {
            if (rosterRule.isBelowMinimum(squad)) {
                belowMinimumSnapshots++;
                spellLength++;
                return;
            }
            if (spellLength > 0) {
                recoveries.add(spellLength);
                spellLength = 0;
            }
        }

        private int countOf(Squad squad, Role role) {
            return (int) squad.players().stream()
                    .filter(player -> player.role() == role)
                    .count();
        }
    }
}

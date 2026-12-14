package org.tasktelemetry.matchsimulator.league.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.ClubSize;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;

class SeasonEconomyTest {

    @Test
    void everyConstructorAndStartedBeginWithoutEconomy() {
        League league = league();
        LeagueEconomy none = LeagueEconomy.none();

        assertThat(new Season(league).economy()).isEqualTo(none);
        assertThat(new Season(league, List.of()).economy()).isEqualTo(none);
        assertThat(new Season(league, List.of(), Absences.none()).economy()).isEqualTo(none);
        assertThat(new Season(league, List.of(), Absences.none(), Cup.none()).economy()).isEqualTo(none);
        assertThat(new Season(league, List.of(), Absences.none(), Cup.none(), 2, RatingLedger.EMPTY).economy())
                .isEqualTo(none);
        assertThat(Season.started(league).economy()).isEqualTo(none);
        assertThat(Season.started(league, 3).economy()).isEqualTo(none);
        assertThat(Season.started(league, 3, ManagementApproval.opening()).economy()).isEqualTo(none);
        assertThat(Season.started(league).economy().isOpen()).isFalse();
    }

    @Test
    void aCoherentEconomyIsRecordedAndReturned() {
        League league = league();
        Season season = Season.started(league);
        LeagueEconomy economy = completeEconomy(league, null);

        season.recordEconomy(economy);

        assertThat(season.economy()).isEqualTo(economy);
        assertThat(season.economy().isOpen()).isTrue();
    }

    @Test
    void anEmptyEconomyCanBeRecordedAgain() {
        Season season = Season.started(league());
        season.recordEconomy(completeEconomy(league(), null));

        season.recordEconomy(LeagueEconomy.none());

        assertThat(season.economy().isOpen()).isFalse();
    }

    @Test
    void aNullEconomyIsRefused() {
        Season season = Season.started(league());

        assertThatNullPointerException().isThrownBy(() -> season.recordEconomy(null))
                .withMessageContaining("economy must not be null");
    }

    @Test
    void aContractOfAPlayerOutsideTheRosterIsRefused() {
        League league = league();
        Season season = Season.started(league);
        PlayerKey stranger = new PlayerKey("a1", "nobody");
        ContractBook contracts = contractsOfAllRosters(league).with(stranger, new PlayerContract(500, 2));
        LeagueEconomy economy = LeagueEconomy.of(contracts, accountsOfAllTeams(league));

        assertThatThrownBy(() -> season.recordEconomy(economy))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not in the roster of a1")
                .hasMessageContaining("nobody");
        assertThat(season.economy().isOpen()).isFalse();
    }

    @Test
    void aContractOfAnUnknownTeamIsRefused() {
        League league = league();
        Season season = Season.started(league);
        PlayerKey outsider = new PlayerKey("zz", "someone");
        ContractBook contracts = contractsOfAllRosters(league).with(outsider, new PlayerContract(500, 2));
        Map<String, ClubAccount> accounts = accountsOfAllTeams(league);
        accounts.put("zz", account());
        LeagueEconomy economy = LeagueEconomy.of(contracts, accounts);

        assertThatThrownBy(() -> season.recordEconomy(economy))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unknown team")
                .hasMessageContaining("zz");
    }

    @Test
    void anAccountOfAnUnknownTeamIsRefused() {
        League league = league();
        Season season = Season.started(league);
        Map<String, ClubAccount> accounts = accountsOfAllTeams(league);
        accounts.put("zz", account());
        LeagueEconomy economy = LeagueEconomy.of(contractsOfAllRosters(league), accounts);

        assertThatThrownBy(() -> season.recordEconomy(economy))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("account names an unknown team")
                .hasMessageContaining("zz");
    }

    @Test
    void aRosterPlayerWithoutContractIsRefusedWhenTheEconomyIsOpen() {
        League league = league();
        Season season = Season.started(league);
        PlayerKey withoutContract = firstPlayerOf(league, "b2");
        LeagueEconomy economy = completeEconomy(league, withoutContract);

        assertThatThrownBy(() -> season.recordEconomy(economy))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("has no contract")
                .hasMessageContaining(withoutContract.playerName());
    }

    @Test
    void aLeagueTeamWithoutAccountIsRefusedWhenTheEconomyIsOpen() {
        League league = league();
        Season season = Season.started(league);
        Map<String, ClubAccount> accounts = accountsOfAllTeams(league);
        accounts.remove("a3");
        ContractBook contracts = contractsOfAllRosters(league);
        ContractBook withoutTeam = withoutTeamContracts(league, contracts, "a3");
        LeagueEconomy economy = LeagueEconomy.of(withoutTeam, accounts);

        assertThatThrownBy(() -> season.recordEconomy(economy))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("team a3 has no account");
    }

    @Test
    void aRefusedEconomyLeavesThePreviousOneInPlace() {
        League league = league();
        Season season = Season.started(league);
        LeagueEconomy valid = completeEconomy(league, null);
        season.recordEconomy(valid);
        LeagueEconomy incomplete = completeEconomy(league, firstPlayerOf(league, "a1"));

        assertThatThrownBy(() -> season.recordEconomy(incomplete))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(season.economy()).isEqualTo(valid);
    }

    @Test
    void twoSeasonsDoNotShareTheEconomy() {
        League league = league();
        Season recording = Season.started(league);
        Season other = Season.started(league);

        recording.recordEconomy(completeEconomy(league, null));

        assertThat(recording.economy().isOpen()).isTrue();
        assertThat(other.economy().isOpen()).isFalse();
    }

    private static ContractBook withoutTeamContracts(League league, ContractBook contracts, String teamName) {
        ContractBook remaining = contracts;
        for (Player player : league.teamNamed(teamName).squad().players()) {
            remaining = remaining.without(new PlayerKey(teamName, player.name()));
        }
        return remaining;
    }

    private static PlayerKey firstPlayerOf(League league, String teamName) {
        Player first = league.teamNamed(teamName).squad().players().getFirst();
        return new PlayerKey(teamName, first.name());
    }

    private static LeagueEconomy completeEconomy(League league, PlayerKey excluded) {
        ContractBook contracts = contractsOfAllRosters(league);
        ContractBook contractsWithoutExcluded = excluded == null ? contracts : contracts.without(excluded);
        return LeagueEconomy.of(contractsWithoutExcluded, accountsOfAllTeams(league));
    }

    private static ContractBook contractsOfAllRosters(League league) {
        Map<PlayerKey, PlayerContract> contracts = new LinkedHashMap<>();
        for (LeagueGroup group : league.groups()) {
            for (LeagueTeam team : group.teams()) {
                for (Player player : team.squad().players()) {
                    contracts.put(new PlayerKey(team.name(), player.name()), new PlayerContract(300, 2));
                }
            }
        }
        return ContractBook.of(contracts);
    }

    private static Map<String, ClubAccount> accountsOfAllTeams(League league) {
        Map<String, ClubAccount> accounts = new LinkedHashMap<>();
        for (LeagueGroup group : league.groups()) {
            for (LeagueTeam team : group.teams()) {
                accounts.put(team.name(), account());
            }
        }
        return accounts;
    }

    private static ClubAccount account() {
        return new ClubAccount(ClubSize.MEDIUM, 1000, List.of());
    }

    private static League league() {
        LeagueGroup first = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        LeagueGroup second = TestSquads.groupOfFour("B", 1, "b1", "b2", "b3", "b4");
        return new League(7L, List.of(first, second), null);
    }
}

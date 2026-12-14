package org.tasktelemetry.matchsimulator.league.economy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

class LeagueEconomyTest {

    private static ClubAccount account(int balance) {
        return new ClubAccount(ClubSize.MEDIUM, balance, List.of());
    }

    private static ContractBook oneContractFor(String team) {
        Map<PlayerKey, PlayerContract> entries = new LinkedHashMap<>();
        entries.put(new PlayerKey(team, "Rossi"), new PlayerContract(400, 2));
        return ContractBook.of(entries);
    }

    @Test
    void noneHasNeitherContractsNorAccountsAndIsNotOpen() {
        LeagueEconomy none = LeagueEconomy.none();

        assertThat(none.isOpen()).isFalse();
        assertThat(none.contracts().entries()).isEmpty();
        assertThat(none.accounts()).isEmpty();
    }

    @Test
    void anEconomyWithAtLeastOneAccountIsOpen() {
        Map<String, ClubAccount> accounts = new LinkedHashMap<>();
        accounts.put("Reds", account(100));

        LeagueEconomy economy = LeagueEconomy.of(ContractBook.EMPTY, accounts);

        assertThat(economy.isOpen()).isTrue();
        assertThat(economy.account("Reds").balanceThousands()).isEqualTo(100);
    }

    @Test
    void theAccountsAreOrderedByTeamName() {
        Map<String, ClubAccount> accounts = new LinkedHashMap<>();
        accounts.put("Reds", account(1));
        accounts.put("Blues", account(2));

        LeagueEconomy economy = LeagueEconomy.of(ContractBook.EMPTY, accounts);

        assertThat(economy.accounts().keySet()).containsExactly("Blues", "Reds");
    }

    @Test
    void everyTeamWithContractsMustHaveAnAccount() {
        Map<String, ClubAccount> accounts = new LinkedHashMap<>();
        accounts.put("Blues", account(2));
        ContractBook contracts = oneContractFor("Reds");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> LeagueEconomy.of(contracts, accounts))
                .withMessageContaining("team Reds has contracts but no account");
    }

    @Test
    void anAccountNameMustNotBeBlank() {
        Map<String, ClubAccount> accounts = new LinkedHashMap<>();
        accounts.put(" ", account(2));

        assertThatIllegalArgumentException()
                .isThrownBy(() -> LeagueEconomy.of(ContractBook.EMPTY, accounts))
                .withMessageContaining("must not be blank");
    }

    @Test
    void theAccountOfAnUnknownTeamIsRefused() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LeagueEconomy.none().account("Reds"))
                .withMessageContaining("no account for team Reds");
    }

    @Test
    void withAccountReplacesOneAccountAndLeavesTheOriginalUntouched() {
        Map<String, ClubAccount> accounts = new LinkedHashMap<>();
        accounts.put("Reds", account(100));
        LeagueEconomy economy = LeagueEconomy.of(ContractBook.EMPTY, accounts);

        LeagueEconomy updated = economy.withAccount("Reds", account(250));

        assertThat(updated.account("Reds").balanceThousands()).isEqualTo(250);
        assertThat(economy.account("Reds").balanceThousands()).isEqualTo(100);
    }

    @Test
    void withContractsKeepsTheAccountsAndChecksThatEveryTeamHasOne() {
        Map<String, ClubAccount> accounts = new LinkedHashMap<>();
        accounts.put("Reds", account(100));
        LeagueEconomy economy = LeagueEconomy.of(ContractBook.EMPTY, accounts);
        ContractBook redsContracts = oneContractFor("Reds");
        ContractBook bluesContracts = oneContractFor("Blues");

        LeagueEconomy updated = economy.withContracts(redsContracts);

        assertThat(updated.contracts()).isEqualTo(redsContracts);
        assertThat(updated.account("Reds").balanceThousands()).isEqualTo(100);
        assertThatIllegalArgumentException()
                .isThrownBy(() -> economy.withContracts(bluesContracts))
                .withMessageContaining("team Blues has contracts but no account");
    }

    @Test
    void twoEconomiesWithTheSameContentAreEqual() {
        Map<String, ClubAccount> accounts = new LinkedHashMap<>();
        accounts.put("Reds", account(100));

        LeagueEconomy first = LeagueEconomy.of(ContractBook.EMPTY, accounts);
        LeagueEconomy second = LeagueEconomy.of(ContractBook.EMPTY, accounts);

        assertThat(first).isEqualTo(second);
        assertThat(first).hasSameHashCodeAs(second);
        assertThat(first).isNotEqualTo(LeagueEconomy.none());
    }
}

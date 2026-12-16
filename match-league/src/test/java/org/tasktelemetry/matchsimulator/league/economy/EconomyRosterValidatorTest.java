package org.tasktelemetry.matchsimulator.league.economy;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;

class EconomyRosterValidatorTest {

    private final EconomyRosterValidator validator = new EconomyRosterValidator();
    private final League league = EconomySeasons.twoSeries(EconomySeasons.ALPHA);

    @Test
    void everyTeamWithContractsMustHaveAnAccount() {
        PlayerId bravoPlayer = league.idOf(EconomySeasons.BRAVO, firstPlayerOf(EconomySeasons.BRAVO));
        LeagueEconomy economy = economyWithContractOf(bravoPlayer, EconomySeasons.ALPHA);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> validator.requireCoherent(league, economy))
                .withMessageContaining("team " + EconomySeasons.BRAVO + " has contracts but no account");
    }

    @Test
    void aContractMustBelongToAPlayerOfAnyRoster() {
        PlayerId stranger = PlayerId.of(league.nextPlayerId() + 1);
        LeagueEconomy economy = economyWithContractOf(stranger, EconomySeasons.ALPHA);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> validator.requireCoherent(league, economy))
                .withMessageContaining("contract names a player who is not in any roster: " + stranger.value());
    }

    private String firstPlayerOf(String teamName) {
        return league.teamNamed(teamName).squad().players().get(0).name();
    }

    private LeagueEconomy economyWithContractOf(PlayerId id, String accountTeam) {
        Map<PlayerId, PlayerContract> entries = new LinkedHashMap<>();
        entries.put(id, new PlayerContract(400, 2));
        ContractBook contracts = ContractBook.of(entries);
        ClubAccount account = new ClubAccount(ClubSize.MEDIUM, 100, List.of());
        return LeagueEconomy.of(contracts, Map.of(accountTeam, account));
    }
}

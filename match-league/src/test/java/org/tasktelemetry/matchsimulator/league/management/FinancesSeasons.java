package org.tasktelemetry.matchsimulator.league.management;

import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.ALPHA;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.BRAVO;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.CHARLIE;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.DELTA;

import java.util.List;

import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.league.economy.AgreedRenewal;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.FirstSeasonEconomyBuilder;
import org.tasktelemetry.matchsimulator.league.economy.InitialContractGenerator;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.PreferredTermRule;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.presentation.StarScaleDeriver;

final class FinancesSeasons {

    private static final int FIRST_SEASON = 1;
    private static final List<String> TABLE = List.of(ALPHA, BRAVO, CHARLIE, DELTA);

    private FinancesSeasons() {
    }

    static Season afterRoundsWithBalance(int closedRounds, int balanceThousands) {
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        Season season = ManagementSeasons.afterRounds(league, closedRounds, TABLE);
        LeagueEconomy economy = economyOf(league);
        season.recordEconomy(economy);
        forceBalance(season, balanceThousands);
        return season;
    }

    static void forceBalance(Season season, int balanceThousands) {
        LeagueEconomy economy = season.economy();
        ClubAccount opened = economy.account(ALPHA);
        List<FinancialMovement> noMovements = List.of();
        ClubAccount forced = new ClubAccount(opened.size(), balanceThousands, noMovements);
        LeagueEconomy withForcedBalance = economy.withAccount(ALPHA, forced);
        season.recordEconomy(withForcedBalance);
    }

    static void forcePayroll(Season season, int salaryThousandsOfEachPlayer) {
        LeagueEconomy economy = season.economy();
        ContractBook book = economy.contracts();
        for (PlayerId id : book.entries().keySet()) {
            PlayerContract current = book.entries().get(id);
            PlayerContract forced = new PlayerContract(salaryThousandsOfEachPlayer, current.yearsLeft());
            book = book.with(id, forced);
        }
        LeagueEconomy withForcedPayroll = economy.withContracts(book);
        season.recordEconomy(withForcedPayroll);
    }

    static void agreeRenewalOfAnExpiringPlayer(Season season, int renewalSalaryThousands) {
        LeagueEconomy economy = season.economy();
        ContractBook book = economy.contracts();
        PlayerId id = firstPlayerOfAlpha(season, book);
        PlayerContract expiring = new PlayerContract(100, PlayerContract.EXPIRING_YEARS);
        ContractBook withExpiring = book.with(id, expiring);
        AgreedRenewal renewal = new AgreedRenewal(renewalSalaryThousands, 1);
        ContractBook withRenewal = withExpiring.withRenewal(id, renewal);
        season.recordEconomy(economy.withContracts(withRenewal));
    }

    private static PlayerId firstPlayerOfAlpha(Season season, ContractBook book) {
        List<PlayerId> alphaIds = season.league().teamNamed(ALPHA).playerIds();
        return book.entries().keySet().stream()
                .filter(alphaIds::contains)
                .findFirst()
                .orElseThrow();
    }

    static Season afterRoundsWithoutEconomy(int closedRounds) {
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        return ManagementSeasons.afterRounds(league, closedRounds, TABLE);
    }

    private static LeagueEconomy economyOf(League league) {
        EconomyProfile profile = EconomyProfile.defaults();
        StarScaleDeriver scaleDeriver = StarScaleDeriver.standard();
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        StarScale scale = scaleDeriver.derive(leagueProfile);
        PlayerValuer valuer = PlayerValuer.of(profile.value(), scale);
        PreferredTermRule termRule = PreferredTermRule.of(profile.term(), valuer);
        InitialContractGenerator generator = InitialContractGenerator.of(profile, valuer, termRule);
        FirstSeasonEconomyBuilder builder = FirstSeasonEconomyBuilder.of(profile, generator);
        return builder.build(league, league.seed(), FIRST_SEASON);
    }
}

package org.tasktelemetry.matchsimulator.league.save;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.InitialContractGenerator;
import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.FirstSeasonEconomyBuilder;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.MovementCause;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.PreferredTermRule;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.market.FirstMarketBuilder;
import org.tasktelemetry.matchsimulator.league.market.FirstMarketBuilder.FirstMarket;
import org.tasktelemetry.matchsimulator.league.market.MarketChange;
import org.tasktelemetry.matchsimulator.league.market.MarketPlayerGenerator;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.presentation.StarScaleDeriver;
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter;

final class OldSaveEconomyOpener {

    private final FirstSeasonEconomyBuilder economyBuilder;
    private final FirstMarketBuilder marketBuilder;

    OldSaveEconomyOpener(FirstSeasonEconomyBuilder economyBuilder, FirstMarketBuilder marketBuilder) {
        this.economyBuilder = Objects.requireNonNull(economyBuilder, "economy builder must not be null");
        this.marketBuilder = Objects.requireNonNull(marketBuilder, "market builder must not be null");
    }

    static OldSaveEconomyOpener standard() {
        FirstSeasonEconomyBuilder economyBuilder = FirstSeasonStarter.standardEconomyBuilder();
        FirstMarketBuilder marketBuilder = standardMarketBuilder();
        return new OldSaveEconomyOpener(economyBuilder, marketBuilder);
    }

    private static FirstMarketBuilder standardMarketBuilder() {
        EconomyProfile economyProfile = EconomyProfile.defaults();
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        StarScaleDeriver scaleDeriver = StarScaleDeriver.standard();
        StarScale scale = scaleDeriver.derive(leagueProfile);
        PlayerValuer valuer = PlayerValuer.of(economyProfile.value(), scale);
        PreferredTermRule termRule = PreferredTermRule.of(economyProfile.term(), valuer);
        InitialContractGenerator contractGenerator = InitialContractGenerator.of(economyProfile, valuer, termRule);
        MarketProfile marketProfile = MarketProfile.defaults();
        MarketPlayerGenerator playerGenerator = MarketPlayerGenerator.of(marketProfile.size(), leagueProfile,
                contractGenerator);
        return FirstMarketBuilder.of(marketProfile, playerGenerator);
    }

    LeagueEconomy open(Season season) {
        League league = season.league();
        LeagueEconomy generated = economyBuilder.build(league, league.seed(), season.seasonNumber());
        String userTeam = league.userTeamName();
        ClubAccount generatedAccount = generated.account(userTeam);
        ClubAccount openedAccount = withOpeningAdjustment(generatedAccount, season.closedRoundCount());
        return generated.withAccount(userTeam, openedAccount);
    }

    MarketChange openMarket(Season season) {
        League league = season.league();
        FirstMarket firstMarket = marketBuilder.build(league, league.seed());
        List<Transfer> noTransfers = List.of();
        return new MarketChange(firstMarket.league(), season.economy(), firstMarket.market(),
                season.negotiations(), season.missedRounds(), noTransfers);
    }

    private ClubAccount withOpeningAdjustment(ClubAccount generated, int closedRounds) {
        int balance = generated.balanceThousands();
        List<String> noArguments = List.of();
        FinancialMovement adjustment = new FinancialMovement(MovementCause.OPENING_ADJUSTMENT, balance, balance,
                closedRounds, noArguments);
        List<FinancialMovement> onlyTheAdjustment = List.of(adjustment);
        return new ClubAccount(generated.size(), balance, onlyTheAdjustment);
    }
}

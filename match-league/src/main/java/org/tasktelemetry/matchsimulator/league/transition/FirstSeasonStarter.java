package org.tasktelemetry.matchsimulator.league.transition;

import java.util.Objects;
import java.util.function.Function;

import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.FirstSeasonEconomyBuilder;
import org.tasktelemetry.matchsimulator.league.economy.InitialContractGenerator;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.PreferredTermRule;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.management.ExpectedPositionRanker;
import org.tasktelemetry.matchsimulator.league.management.ExpectedPositions;
import org.tasktelemetry.matchsimulator.league.market.FirstMarketBuilder;
import org.tasktelemetry.matchsimulator.league.market.FirstMarketBuilder.FirstMarket;
import org.tasktelemetry.matchsimulator.league.market.MarketPlayerGenerator;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.presentation.StarScaleDeriver;

public final class FirstSeasonStarter {

    private final FirstSeasonEconomyBuilder economyBuilder;
    private final Function<League, FirstMarket> marketOpening;
    private final ExpectedPositionRanker positionRanker = ExpectedPositionRanker.standard();

    public FirstSeasonStarter(FirstSeasonEconomyBuilder economyBuilder) {
        this.economyBuilder = Objects.requireNonNull(economyBuilder, "economy builder must not be null");
        this.marketOpening = FirstSeasonStarter::withoutMarket;
    }

    public FirstSeasonStarter(FirstSeasonEconomyBuilder economyBuilder, FirstMarketBuilder marketBuilder) {
        this.economyBuilder = Objects.requireNonNull(economyBuilder, "economy builder must not be null");
        this.marketOpening = openingWith(marketBuilder);
    }

    public static FirstSeasonStarter standard() {
        MarketProfile marketProfile = MarketProfile.defaults();
        return standard(marketProfile);
    }

    public static FirstSeasonStarter standard(MarketProfile marketProfile) {
        Objects.requireNonNull(marketProfile, "market profile must not be null");
        FirstSeasonEconomyBuilder economyBuilder = standardEconomyBuilder();
        FirstMarketBuilder marketBuilder = standardMarketBuilder(marketProfile);
        return new FirstSeasonStarter(economyBuilder, marketBuilder);
    }

    public static FirstSeasonStarter standardWithoutMarket() {
        FirstSeasonEconomyBuilder economyBuilder = standardEconomyBuilder();
        return new FirstSeasonStarter(economyBuilder);
    }

    public static FirstSeasonEconomyBuilder standardEconomyBuilder() {
        EconomyProfile profile = EconomyProfile.defaults();
        InitialContractGenerator contractGenerator = standardContractGenerator(profile);
        return FirstSeasonEconomyBuilder.of(profile, contractGenerator);
    }

    public Season start(League league) {
        FirstMarket firstMarket = marketOpening.apply(league);
        League openedLeague = firstMarket.league();
        Season season = Season.started(openedLeague);
        LeagueEconomy economy = economyBuilder.build(openedLeague, openedLeague.seed(), season.seasonNumber());
        season.recordEconomy(economy);
        season.recordMarket(firstMarket.market());
        ExpectedPositions expectedPositions = positionRanker.expectedPositionsOf(openedLeague);
        season.recordExpectedPositions(expectedPositions);
        return season;
    }

    private static InitialContractGenerator standardContractGenerator(EconomyProfile profile) {
        StarScaleDeriver scaleDeriver = StarScaleDeriver.standard();
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        StarScale scale = scaleDeriver.derive(leagueProfile);
        PlayerValuer valuer = PlayerValuer.of(profile.value(), scale);
        PreferredTermRule termRule = PreferredTermRule.of(profile.term(), valuer);
        return InitialContractGenerator.of(profile, valuer, termRule);
    }

    private static FirstMarketBuilder standardMarketBuilder(MarketProfile marketProfile) {
        EconomyProfile economyProfile = EconomyProfile.defaults();
        InitialContractGenerator contractGenerator = standardContractGenerator(economyProfile);
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        MarketPlayerGenerator playerGenerator = MarketPlayerGenerator.of(marketProfile.size(), leagueProfile,
                contractGenerator);
        return FirstMarketBuilder.of(marketProfile, playerGenerator);
    }

    private static Function<League, FirstMarket> openingWith(FirstMarketBuilder marketBuilder) {
        Objects.requireNonNull(marketBuilder, "market builder must not be null");
        return league -> marketBuilder.build(league, league.seed());
    }

    private static FirstMarket withoutMarket(League league) {
        Objects.requireNonNull(league, "league must not be null");
        TransferMarket closedMarket = TransferMarket.none();
        return new FirstMarket(league, closedMarket);
    }
}

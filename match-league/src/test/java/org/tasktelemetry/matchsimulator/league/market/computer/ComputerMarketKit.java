package org.tasktelemetry.matchsimulator.league.market.computer;

import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.market.TransferDesk;
import org.tasktelemetry.matchsimulator.league.market.TransferExecutor;
import org.tasktelemetry.matchsimulator.league.market.TransferPriceRule;
import org.tasktelemetry.matchsimulator.league.roster.RosterLimitRule;

record ComputerMarketKit(TransferExecutor executor, TransferPriceRule priceRule, RosterLimitRule rosterRule,
        ComputerTransferPolicy policy, MarketTurnSchedule schedule, ComputerMarketRound round,
        TransferDesk desk) {

    static ComputerMarketKit standard() {
        return of(ComputerSeasons.marketWithPriceMultiplier(1.0));
    }

    static ComputerMarketKit of(MarketProfile market) {
        TransferExecutor executor = ComputerSeasons.executor(market);
        return of(market, executor);
    }

    static ComputerMarketKit of(MarketProfile market, TransferExecutor roundExecutor) {
        TransferExecutor policyExecutor = ComputerSeasons.executor(market);
        PlayerValuer valuer = ComputerSeasons.valuer();
        TransferPriceRule priceRule = ComputerSeasons.priceRule(market);
        RosterLimitRule rosterRule = RosterLimitRule.of(market.roster());
        ComputerTransferPolicy policy = ComputerTransferPolicy.of(market, valuer, priceRule, rosterRule,
                ComputerSeasons.starRater(), policyExecutor);
        MarketTurnSchedule schedule = MarketTurnSchedule.of(market.computer());
        ComputerMarketRound round = ComputerMarketRound.of(schedule, policy, roundExecutor, rosterRule);
        TransferDesk desk = TransferDesk.of(roundExecutor, rosterRule, market.price());
        return new ComputerMarketKit(roundExecutor, priceRule, rosterRule, policy, schedule, round, desk);
    }
}

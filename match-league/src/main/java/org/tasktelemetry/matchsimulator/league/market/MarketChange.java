package org.tasktelemetry.matchsimulator.league.market;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.availability.MissedRoundsLedger;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.SeasonNegotiations;
import org.tasktelemetry.matchsimulator.league.model.League;

public record MarketChange(League league, LeagueEconomy economy, TransferMarket market,
        SeasonNegotiations negotiations, MissedRoundsLedger missedRounds, List<Transfer> transfers) {

    public MarketChange {
        Objects.requireNonNull(league, "market change league must not be null");
        Objects.requireNonNull(economy, "market change economy must not be null");
        Objects.requireNonNull(market, "market change market must not be null");
        Objects.requireNonNull(negotiations, "market change negotiations must not be null");
        Objects.requireNonNull(missedRounds, "market change missed rounds must not be null");
        Objects.requireNonNull(transfers, "market change transfers must not be null");
        transfers = List.copyOf(transfers);
    }
}

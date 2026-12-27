package org.tasktelemetry.matchsimulator.league.records;

import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;

public record CountedTransfer(int closedRounds, PlayerId id, Optional<String> sellerTeam, String buyerTeam,
        int priceThousands) {

    public CountedTransfer {
        Objects.requireNonNull(id, "counted transfer id must not be null");
        Objects.requireNonNull(sellerTeam, "counted transfer seller team must not be null");
        Objects.requireNonNull(buyerTeam, "counted transfer buyer team must not be null");
        if (closedRounds < 0) {
            throw new IllegalArgumentException("counted transfer closed rounds must not be negative, was "
                    + closedRounds);
        }
    }

    public static CountedTransfer of(int closedRounds, Transfer transfer) {
        Objects.requireNonNull(transfer, "transfer must not be null");
        return new CountedTransfer(closedRounds, transfer.id(), transfer.sellerTeam(), transfer.buyerTeam(),
                transfer.priceThousands());
    }
}

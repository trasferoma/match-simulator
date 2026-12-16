package org.tasktelemetry.matchsimulator.league.market;

import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.model.PlayerId;

public record Transfer(PlayerId id, String playerName, Optional<String> sellerTeam, String buyerTeam,
        int priceThousands, TransferReason reason) {

    public Transfer {
        Objects.requireNonNull(id, "transfer id must not be null");
        Objects.requireNonNull(playerName, "transfer player name must not be null");
        Objects.requireNonNull(sellerTeam, "transfer seller team must not be null");
        Objects.requireNonNull(buyerTeam, "transfer buyer team must not be null");
        Objects.requireNonNull(reason, "transfer reason must not be null");
        requireBuyerDifferentFromSeller(sellerTeam, buyerTeam);
        requirePositivePrice(priceThousands);
    }

    private static void requireBuyerDifferentFromSeller(Optional<String> sellerTeam, String buyerTeam) {
        boolean sameClub = sellerTeam.filter(buyerTeam::equals).isPresent();
        if (sameClub) {
            throw new IllegalArgumentException("transfer buyer must differ from the seller, both are " + buyerTeam);
        }
    }

    private static void requirePositivePrice(int priceThousands) {
        if (priceThousands <= 0) {
            throw new IllegalArgumentException("transfer price must be positive, found " + priceThousands);
        }
    }
}

package org.tasktelemetry.matchsimulator.league.market;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.availability.MissedRoundsLedger;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.SeasonNegotiations;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;

class MarketTypesTest {

    private static final PlayerAttributes ATTRIBUTES = new PlayerAttributes(50, 50, 50, 50, 50, 50, 50, 50, 50);
    private static final PlayerId ID = PlayerId.of(5);

    private static Player player() {
        return new Player("Rossi", Role.MIDFIELDER, 24, ATTRIBUTES);
    }

    @Test
    void aListingAcceptsEveryPercentFromThirtyToOneHundredInStepsOfTen() {
        for (int percent = 30; percent <= 100; percent += 10) {
            SaleListing listing = new SaleListing(ID, "Reds", percent, 0);

            assertThat(listing.percent()).isEqualTo(percent);
        }
    }

    @Test
    void aListingRefusesAPercentOutsideTheBoundsOrOffTheStep() {
        for (int percent : new int[] {0, 20, 25, 35, 105, 110, -10}) {
            assertThatIllegalArgumentException()
                    .as("percent " + percent)
                    .isThrownBy(() -> new SaleListing(ID, "Reds", percent, 0))
                    .withMessageContaining("found " + percent);
        }
    }

    @Test
    void aListingRefusesNegativeRoundsAndMissingParts() {
        assertThatIllegalArgumentException().isThrownBy(() -> new SaleListing(ID, "Reds", 100, -1))
                .withMessageContaining("found -1");
        assertThatNullPointerException().isThrownBy(() -> new SaleListing(null, "Reds", 100, 0));
        assertThatNullPointerException().isThrownBy(() -> new SaleListing(ID, null, 100, 0));
    }

    @Test
    void aFreeAgentNeedsAPositiveReferenceSalaryAndNonNegativeUnsoldSeasons() {
        assertThatIllegalArgumentException().isThrownBy(() -> new FreeAgent(ID, player(), 0, 0))
                .withMessageContaining("reference salary must be positive, found 0");
        assertThatIllegalArgumentException().isThrownBy(() -> new FreeAgent(ID, player(), -5, 0))
                .withMessageContaining("found -5");
        assertThatIllegalArgumentException().isThrownBy(() -> new FreeAgent(ID, player(), 100, -1))
                .withMessageContaining("unsold seasons must not be negative, found -1");
        assertThatNullPointerException().isThrownBy(() -> new FreeAgent(ID, null, 100, 0));
        assertThat(new FreeAgent(ID, player(), 1, 0).unsoldSeasons()).isZero();
    }

    @Test
    void aTransferNeedsABuyerDifferentFromTheSellerAndAPositivePrice() {
        Optional<String> reds = Optional.of("Reds");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Transfer(ID, "Rossi", reds, "Reds", 800, TransferReason.BARGAIN))
                .withMessageContaining("buyer must differ from the seller");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Transfer(ID, "Rossi", reds, "Blues", 0, TransferReason.BARGAIN))
                .withMessageContaining("price must be positive, found 0");
        assertThatNullPointerException()
                .isThrownBy(() -> new Transfer(ID, "Rossi", null, "Blues", 800, TransferReason.BARGAIN));
    }

    @Test
    void aTransferFromAFreeAgentHasNoSellerAndAnyBuyer() {
        Transfer transfer = new Transfer(ID, "Rossi", Optional.empty(), "Reds", 26, TransferReason.USER_PURCHASE);

        assertThat(transfer.sellerTeam()).isEmpty();
        assertThat(transfer.buyerTeam()).isEqualTo("Reds");
    }

    @Test
    void aQuoteTotalIsThePricePlusTheRemainingSalary() {
        PurchaseQuote quote = new PurchaseQuote(800, 720, 2, 360, 1160, Optional.empty());

        assertThat(quote.totalThousands()).isEqualTo(quote.priceThousands() + quote.remainingSalaryThousands());
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PurchaseQuote(800, 720, 2, 360, 1000, Optional.empty()))
                .withMessageContaining("expected 1160, found 1000");
    }

    @Test
    void aRefusedQuoteCarriesTheReasonButNeverThePurchaseItself() {
        Optional<PurchaseOutcome> refusal = Optional.of(PurchaseOutcome.NOT_ENOUGH_MONEY);
        PurchaseQuote refused = new PurchaseQuote(800, 720, 2, 360, 1160, refusal);

        assertThat(refused.refusal()).contains(PurchaseOutcome.NOT_ENOUGH_MONEY);
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PurchaseQuote(0, 0, 0, 0, 0, Optional.of(PurchaseOutcome.BOUGHT)))
                .withMessageContaining("must not be BOUGHT");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PurchaseQuote(-1, 0, 0, 0, -1, Optional.empty()))
                .withMessageContaining("quote price must not be negative");
    }

    @Test
    void aQuoteWithoutAPlayerOnTheMarketIsAllZerosWithItsRefusal() {
        Optional<PurchaseOutcome> refusal = Optional.of(PurchaseOutcome.NOT_ON_MARKET);

        PurchaseQuote quote = new PurchaseQuote(0, 0, 0, 0, 0, refusal);

        assertThat(quote.refusal()).contains(PurchaseOutcome.NOT_ON_MARKET);
    }

    @Test
    void aMarketChangeKeepsADefensiveCopyOfTheTransfers() {
        Transfer transfer = new Transfer(ID, "Rossi", Optional.of("Reds"), "Blues", 800, TransferReason.BARGAIN);
        List<Transfer> transfers = new ArrayList<>(List.of(transfer));

        MarketChange change = changeWith(transfers);
        transfers.clear();

        assertThat(change.transfers()).containsExactly(transfer);
        assertThatThrownBy(() -> change.transfers().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void aMarketChangeRefusesMissingParts() {
        League league = league();
        SeasonNegotiations negotiations = SeasonNegotiations.none();
        LeagueEconomy economy = LeagueEconomy.none();
        TransferMarket market = TransferMarket.none();
        MissedRoundsLedger missedRounds = MissedRoundsLedger.EMPTY;
        List<Transfer> noTransfers = List.of();

        assertThatNullPointerException().isThrownBy(
                () -> new MarketChange(null, economy, market, negotiations, missedRounds, noTransfers));
        assertThatNullPointerException().isThrownBy(
                () -> new MarketChange(league, null, market, negotiations, missedRounds, noTransfers));
        assertThatNullPointerException().isThrownBy(
                () -> new MarketChange(league, economy, null, negotiations, missedRounds, noTransfers));
        assertThatNullPointerException().isThrownBy(
                () -> new MarketChange(league, economy, market, null, missedRounds, noTransfers));
        assertThatNullPointerException().isThrownBy(
                () -> new MarketChange(league, economy, market, negotiations, null, noTransfers));
        assertThatNullPointerException().isThrownBy(
                () -> new MarketChange(league, economy, market, negotiations, missedRounds, null));
    }

    private static MarketChange changeWith(List<Transfer> transfers) {
        League league = league();
        LeagueEconomy economy = LeagueEconomy.none();
        TransferMarket market = TransferMarket.none();
        SeasonNegotiations negotiations = SeasonNegotiations.none();
        return new MarketChange(league, economy, market, negotiations, MissedRoundsLedger.EMPTY, transfers);
    }

    private static League league() {
        LeagueGroup group = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        return new League(7L, List.of(group), "a1");
    }
}

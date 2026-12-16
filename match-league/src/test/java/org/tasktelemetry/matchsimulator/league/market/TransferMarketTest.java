package org.tasktelemetry.matchsimulator.league.market;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;

class TransferMarketTest {

    private static final PlayerAttributes ATTRIBUTES = new PlayerAttributes(50, 50, 50, 50, 50, 50, 50, 50, 50);

    private static FreeAgent freeAgent(int id) {
        Player player = new Player("Free " + id, Role.DEFENDER, 25, ATTRIBUTES);
        return new FreeAgent(PlayerId.of(id), player, 100, 0);
    }

    private static SaleListing listing(int id, String team) {
        return new SaleListing(PlayerId.of(id), team, 100, 0);
    }

    private static Transfer transfer(int id) {
        return new Transfer(PlayerId.of(id), "Rossi", Optional.of("Reds"), "Blues", 800, TransferReason.BARGAIN);
    }

    private static TransferMarket marketWithTwoOfEach() {
        List<FreeAgent> freeAgents = List.of(freeAgent(9), freeAgent(2));
        List<SaleListing> listings = List.of(listing(7, "Reds"), listing(4, "Blues"));
        List<Transfer> transfers = List.of(transfer(5));
        return TransferMarket.of(freeAgents, listings, transfers);
    }

    @Test
    void theMarketOfALeagueWithoutEconomyIsEmptyAndNotOpen() {
        TransferMarket market = TransferMarket.none();

        assertThat(market.isOpen()).isFalse();
        assertThat(market.freeAgents()).isEmpty();
        assertThat(market.listings()).isEmpty();
        assertThat(market.lastTransfers()).isEmpty();
    }

    @Test
    void aMarketBuiltWithoutAnyoneIsOpen() {
        TransferMarket market = TransferMarket.of(List.of(), List.of(), List.of());

        assertThat(market.isOpen()).isTrue();
    }

    @Test
    void freeAgentsAndListingsAreOrderedByPlayerIdWhateverTheInputOrder() {
        TransferMarket market = marketWithTwoOfEach();

        assertThat(market.freeAgents()).extracting(agent -> agent.id().value()).containsExactly(2, 9);
        assertThat(market.listings()).extracting(listing -> listing.id().value()).containsExactly(4, 7);
    }

    @Test
    void aPlayerIsOnTheMarketAtMostOnceAcrossFreeAgentsAndListings() {
        List<FreeAgent> freeAgents = List.of(freeAgent(2));
        List<SaleListing> listingOfTheSamePlayer = List.of(listing(2, "Reds"));
        List<FreeAgent> twiceAsFreeAgent = List.of(freeAgent(2), freeAgent(2));
        List<SaleListing> twiceListed = List.of(listing(3, "Reds"), listing(3, "Blues"));

        assertThatIllegalArgumentException()
                .isThrownBy(() -> TransferMarket.of(freeAgents, listingOfTheSamePlayer, List.of()))
                .withMessageContaining("player 2 is already on the market");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> TransferMarket.of(twiceAsFreeAgent, List.of(), List.of()))
                .withMessageContaining("player 2");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> TransferMarket.of(List.of(), twiceListed, List.of()))
                .withMessageContaining("player 3");
    }

    @Test
    void addingAPlayerAlreadyOnTheMarketIsRefused() {
        TransferMarket market = marketWithTwoOfEach();

        assertThatIllegalArgumentException().isThrownBy(() -> market.withFreeAgent(freeAgent(4)));
        assertThatIllegalArgumentException().isThrownBy(() -> market.withListing(listing(2, "Reds")));
        assertThatIllegalArgumentException().isThrownBy(() -> market.withFreeAgent(freeAgent(2)));
    }

    @Test
    void theLookupsFindAPlayerByIdAmongFreeAgentsAndListings() {
        TransferMarket market = marketWithTwoOfEach();

        assertThat(market.freeAgentOf(PlayerId.of(9))).contains(freeAgent(9));
        assertThat(market.freeAgentOf(PlayerId.of(4))).isEmpty();
        assertThat(market.listingOf(PlayerId.of(4))).contains(listing(4, "Blues"));
        assertThat(market.listingOf(PlayerId.of(9))).isEmpty();
        assertThat(market.contains(PlayerId.of(9))).isTrue();
        assertThat(market.contains(PlayerId.of(7))).isTrue();
        assertThat(market.contains(PlayerId.of(5))).isFalse();
    }

    @Test
    void theChangeMethodsReturnCopiesAndLeaveTheOriginalAlone() {
        TransferMarket market = marketWithTwoOfEach();

        TransferMarket withAnotherFreeAgent = market.withFreeAgent(freeAgent(1));
        TransferMarket withoutFreeAgent = market.withoutFreeAgent(PlayerId.of(9));
        TransferMarket withAnotherListing = market.withListing(listing(3, "Reds"));
        TransferMarket withoutListing = market.withoutListing(PlayerId.of(4));
        TransferMarket withOtherTransfers = market.withLastTransfers(List.of());

        assertThat(market.freeAgents()).hasSize(2);
        assertThat(market.listings()).hasSize(2);
        assertThat(market.lastTransfers()).hasSize(1);
        assertThat(withAnotherFreeAgent.freeAgents()).extracting(agent -> agent.id().value())
                .containsExactly(1, 2, 9);
        assertThat(withoutFreeAgent.freeAgents()).extracting(agent -> agent.id().value()).containsExactly(2);
        assertThat(withAnotherListing.listings()).extracting(listing -> listing.id().value())
                .containsExactly(3, 4, 7);
        assertThat(withoutListing.listings()).extracting(listing -> listing.id().value()).containsExactly(7);
        assertThat(withOtherTransfers.lastTransfers()).isEmpty();
        assertThat(withOtherTransfers.freeAgents()).hasSize(2);
    }

    @Test
    void removingSomeoneNotOnTheMarketChangesNothing() {
        TransferMarket market = marketWithTwoOfEach();

        TransferMarket unchanged = market.withoutFreeAgent(PlayerId.of(99)).withoutListing(PlayerId.of(99));

        assertThat(unchanged.freeAgents()).hasSize(2);
        assertThat(unchanged.listings()).hasSize(2);
        assertThat(unchanged.isOpen()).isTrue();
    }

    @Test
    void afterARoundEveryListingHasOneMoreRoundAndNothingElseChanges() {
        List<SaleListing> listings = List.of(new SaleListing(PlayerId.of(4), "Blues", 60, 3),
                new SaleListing(PlayerId.of(7), "Reds", 100, 0));
        TransferMarket market = TransferMarket.of(List.of(freeAgent(2)), listings, List.of(transfer(5)));

        TransferMarket later = market.afterRound();

        assertThat(later.listings()).extracting(SaleListing::listedRounds).containsExactly(4, 1);
        assertThat(later.listings()).extracting(SaleListing::percent).containsExactly(60, 100);
        assertThat(later.freeAgents()).isEqualTo(market.freeAgents());
        assertThat(later.lastTransfers()).isEqualTo(market.lastTransfers());
        assertThat(market.listings()).extracting(SaleListing::listedRounds).containsExactly(3, 0);
    }

    @Test
    void theMarketOfALeagueWithoutEconomyCannotChange() {
        TransferMarket none = TransferMarket.none();

        assertThatIllegalStateException().isThrownBy(() -> none.withFreeAgent(freeAgent(1)));
        assertThatIllegalStateException().isThrownBy(() -> none.withListing(listing(1, "Reds")));
        assertThatIllegalStateException().isThrownBy(() -> none.withLastTransfers(List.of()));
        assertThatIllegalStateException().isThrownBy(none::afterRound);
        assertThat(none.withoutFreeAgent(PlayerId.of(1)).isOpen()).isFalse();
    }

    @Test
    void theListsCannotBeChangedFromOutsideAndTheInputIsCopied() {
        List<FreeAgent> input = new ArrayList<>(List.of(freeAgent(2)));
        TransferMarket market = TransferMarket.of(input, List.of(), List.of());

        input.clear();

        assertThat(market.freeAgents()).hasSize(1);
        assertThatThrownBy(() -> market.freeAgents().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> market.listings().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> market.lastTransfers().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void missingPartsAreRefused() {
        assertThatNullPointerException().isThrownBy(() -> TransferMarket.of(null, List.of(), List.of()));
        assertThatNullPointerException().isThrownBy(() -> TransferMarket.of(List.of(), null, List.of()));
        assertThatNullPointerException().isThrownBy(() -> TransferMarket.of(List.of(), List.of(), null));
        assertThatNullPointerException().isThrownBy(() -> marketWithTwoOfEach().freeAgentOf(null));
        assertThatNullPointerException().isThrownBy(() -> marketWithTwoOfEach().withListing(null));
    }
}

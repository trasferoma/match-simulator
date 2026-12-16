package org.tasktelemetry.matchsimulator.league.market;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.tasktelemetry.matchsimulator.league.market.MarketSeasons.BRAVO;
import static org.tasktelemetry.matchsimulator.league.market.MarketSeasons.OTHER_BALANCE;
import static org.tasktelemetry.matchsimulator.league.market.MarketSeasons.SALARY;
import static org.tasktelemetry.matchsimulator.league.market.MarketSeasons.USER;
import static org.tasktelemetry.matchsimulator.league.market.MarketSeasons.balanceOf;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.MovementCause;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;

class TransferDeskTest {

    private static final int MID_SEASON_ROUNDS = 3;
    private static final int RICH = 5000;
    private static final int PRICE = 800;
    private static final int REMAINING_SALARY = 360;
    private static final int TOTAL = PRICE + REMAINING_SALARY;
    private static final int FREE_AGENT_PRICE = 400;
    private static final int MAXIMUM_ROSTER = 25;

    private final TransferDesk desk = MarketSeasons.desk();

    @Test
    void buyingAListedPlayerOfTheComputerMidSeasonPaysThePriceAndTheSalaryOfTheRemainingRounds() {
        Season season = standardSeason(MID_SEASON_ROUNDS, RICH);
        PlayerId id = listedByBravo(season, 1);

        PurchaseOutcome outcome = desk.buy(season, id);

        assertThat(outcome).isEqualTo(PurchaseOutcome.BOUGHT);
        assertThat(balanceOf(season, USER)).isEqualTo(RICH - TOTAL);
        assertThat(balanceOf(season, BRAVO)).isEqualTo(OTHER_BALANCE + PRICE);
        assertThat(season.league().teamNameOf(id)).contains(USER);
        assertThat(season.market().listingOf(id)).isEmpty();
    }

    @Test
    void theBuyerTakesTheContractAtTheRequestWithThePreferredTermAndTheSellerKeepsNoRefund() {
        Season season = standardSeason(MID_SEASON_ROUNDS, RICH);
        PlayerId id = listedByBravo(season, 1);

        desk.buy(season, id);

        PlayerContract contract = season.economy().contracts().contractOf(id).orElseThrow();
        assertThat(contract.salaryThousands()).isEqualTo(SALARY);
        assertThat(contract.yearsLeft()).isEqualTo(3);
        assertThat(season.economy().account(BRAVO).movements()).isEmpty();
        assertThat(balanceOf(season, BRAVO)).isEqualTo(OTHER_BALANCE + PRICE);
    }

    @Test
    void theUserRegisterShowsThePurchaseAndTheSalaryWithPlayerAndCounterpart() {
        Season season = standardSeason(MID_SEASON_ROUNDS, RICH);
        PlayerId id = listedByBravo(season, 1);
        String name = MarketSeasons.nameOf(BRAVO, Role.DEFENDER, 1);

        desk.buy(season, id);

        List<FinancialMovement> movements = season.economy().account(USER).movements();
        assertThat(movements).extracting(FinancialMovement::cause)
                .containsExactly(MovementCause.TRANSFER_PURCHASE, MovementCause.TRANSFER_SALARY);
        assertThat(movements).extracting(FinancialMovement::amountThousands)
                .containsExactly(-PRICE, -REMAINING_SALARY);
        assertThat(movements.get(0).arguments()).containsExactly(name, BRAVO);
        assertThat(movements.get(1).arguments()).containsExactly(name);
        assertThat(movements.get(1).balanceAfterThousands()).isEqualTo(RICH - TOTAL);
        assertThat(movements.get(0).closedRounds()).isEqualTo(MID_SEASON_ROUNDS);
    }

    @Test
    void buyingAFreeAgentTakesTheMoneyOutOfTheGame() {
        League league = MarketSeasons.standardLeague();
        Season season = MarketSeasons.season(league, MID_SEASON_ROUNDS, RICH);
        PlayerId id = MarketSeasons.freeAgentId(league, 1);
        MarketSeasons.addFreeAgent(season, id, freeAgentPlayer("Free Agent"), SALARY);
        int moneyBefore = totalMoneyOf(season);

        PurchaseOutcome outcome = desk.buy(season, id);

        assertThat(outcome).isEqualTo(PurchaseOutcome.BOUGHT);
        assertThat(balanceOf(season, USER)).isEqualTo(RICH - FREE_AGENT_PRICE - REMAINING_SALARY);
        assertThat(balanceOf(season, BRAVO)).isEqualTo(OTHER_BALANCE);
        assertThat(totalMoneyOf(season)).isEqualTo(moneyBefore - FREE_AGENT_PRICE - REMAINING_SALARY);
        assertThat(season.market().freeAgentOf(id)).isEmpty();
        assertThat(season.league().teamNameOf(id)).contains(USER);
        FinancialMovement purchase = season.economy().account(USER).movements().getFirst();
        assertThat(purchase.arguments()).containsExactly("Free Agent");
    }

    @Test
    void beforeTheSeasonStartsTheWholeAnnualSalaryIsPaid() {
        Season season = standardSeason(0, RICH);
        PlayerId id = listedByBravo(season, 1);

        PurchaseQuote quote = desk.quoteOf(season, id);
        desk.buy(season, id);

        assertThat(quote.remainingSalaryThousands()).isEqualTo(SALARY);
        assertThat(balanceOf(season, USER)).isEqualTo(RICH - PRICE - SALARY);
    }

    @Test
    void theQuoteGivesTheSameAmountsThatThePurchaseCharges() {
        Season season = standardSeason(MID_SEASON_ROUNDS, RICH);
        PlayerId id = listedByBravo(season, 1);

        PurchaseQuote quote = desk.quoteOf(season, id);
        desk.buy(season, id);

        assertThat(quote.refusal()).isEmpty();
        assertThat(quote.priceThousands()).isEqualTo(PRICE);
        assertThat(quote.salaryThousands()).isEqualTo(SALARY);
        assertThat(quote.years()).isEqualTo(3);
        assertThat(quote.remainingSalaryThousands()).isEqualTo(REMAINING_SALARY);
        assertThat(quote.totalThousands()).isEqualTo(TOTAL);
        assertThat(RICH - balanceOf(season, USER)).isEqualTo(quote.totalThousands());
    }

    @Test
    void theQuoteOfARefusedPurchaseCarriesTheAmountsAndTheRefusal() {
        Season season = standardSeason(MID_SEASON_ROUNDS, TOTAL - 1);
        PlayerId id = listedByBravo(season, 1);

        PurchaseQuote quote = desk.quoteOf(season, id);

        assertThat(quote.refusal()).contains(PurchaseOutcome.NOT_ENOUGH_MONEY);
        assertThat(quote.totalThousands()).isEqualTo(TOTAL);
    }

    @Test
    void theQuoteOfAPlayerNotOnTheMarketHasNoAmounts() {
        Season season = standardSeason(MID_SEASON_ROUNDS, RICH);
        PlayerId notListed = season.league().idOf(BRAVO, MarketSeasons.nameOf(BRAVO, Role.DEFENDER, 1));

        PurchaseQuote quote = desk.quoteOf(season, notListed);

        assertThat(quote.refusal()).contains(PurchaseOutcome.NOT_ON_MARKET);
        assertThat(quote.totalThousands()).isZero();
        assertThat(quote.priceThousands()).isZero();
    }

    @Test
    void aPurchaseThatLeavesTheBalanceExactlyAtZeroIsAllowed() {
        Season season = standardSeason(MID_SEASON_ROUNDS, TOTAL);
        PlayerId id = listedByBravo(season, 1);

        PurchaseOutcome outcome = desk.buy(season, id);

        assertThat(outcome).isEqualTo(PurchaseOutcome.BOUGHT);
        assertThat(balanceOf(season, USER)).isZero();
    }

    @Test
    void aPurchaseOneThousandAboveTheBalanceIsRefusedForMoney() {
        Season season = standardSeason(MID_SEASON_ROUNDS, TOTAL - 1);
        PlayerId id = listedByBravo(season, 1);

        assertRefusedWithoutChange(season, id, PurchaseOutcome.NOT_ENOUGH_MONEY);
    }

    @Test
    void afterTheLastRoundThePurchaseIsRefusedAsMarketClosed() {
        Season season = standardSeason(MarketSeasons.ROUNDS, RICH);
        PlayerId id = listedByBravo(season, 1);

        assertThat(season.isOver()).isTrue();
        assertRefusedWithoutChange(season, id, PurchaseOutcome.MARKET_CLOSED);
    }

    @Test
    void theClosedMarketIsRefusedBeforeEveryOtherRefusal() {
        Season season = standardSeason(MarketSeasons.ROUNDS, 0);
        PlayerId id = listedByBravo(season, 1);

        assertRefusedWithoutChange(season, id, PurchaseOutcome.MARKET_CLOSED);
    }

    @Test
    void aSeasonWithoutEconomyRefusesWithNoEconomy() {
        League league = MarketSeasons.standardLeague();
        Season season = MarketSeasons.seasonWithoutEconomy(league);
        PlayerId anyone = league.idOf(BRAVO, MarketSeasons.nameOf(BRAVO, Role.DEFENDER, 1));

        assertRefusedWithoutChange(season, anyone, PurchaseOutcome.NO_ECONOMY);
    }

    @Test
    void aSeasonWithEconomyButWithoutMarketRefusesWithNoEconomy() {
        League league = MarketSeasons.standardLeague();
        Season season = MarketSeasons.season(league, MID_SEASON_ROUNDS, RICH);
        PlayerId anyone = league.idOf(BRAVO, MarketSeasons.nameOf(BRAVO, Role.DEFENDER, 1));
        season.recordMarket(TransferMarket.none());

        assertRefusedWithoutChange(season, anyone, PurchaseOutcome.NO_ECONOMY);
    }

    @Test
    void aPlayerThatIsNotOnTheMarketIsRefused() {
        Season season = standardSeason(MID_SEASON_ROUNDS, RICH);
        PlayerId notListed = season.league().idOf(BRAVO, MarketSeasons.nameOf(BRAVO, Role.DEFENDER, 1));

        assertRefusedWithoutChange(season, notListed, PurchaseOutcome.NOT_ON_MARKET);
    }

    @Test
    void aPlayerOfTheUserListedByTheUserCannotBeBoughtBackByTheUser() {
        Season season = standardSeason(MID_SEASON_ROUNDS, RICH);
        PlayerId own = season.league().idOf(USER, MarketSeasons.nameOf(USER, Role.FORWARD, 1));
        MarketSeasons.list(season, own, USER, 100);

        assertRefusedWithoutChange(season, own, PurchaseOutcome.OWN_PLAYER);
    }

    @Test
    void aFullRosterRefusesThePurchase() {
        Squad full = MarketSeasons.squad(USER, 2, 9, 8, 6);
        League league = MarketSeasons.league(full, MarketSeasons.minimumSquad(BRAVO));
        Season season = MarketSeasons.season(league, MID_SEASON_ROUNDS, RICH);
        PlayerId id = listedByBravo(season, 1);

        assertThat(full.players()).hasSize(MAXIMUM_ROSTER);
        assertRefusedWithoutChange(season, id, PurchaseOutcome.ROSTER_FULL);
    }

    @Test
    void aNameAlreadyInTheUserRosterRefusesThePurchase() {
        League league = MarketSeasons.standardLeague();
        Season season = MarketSeasons.season(league, MID_SEASON_ROUNDS, RICH);
        PlayerId id = MarketSeasons.freeAgentId(league, 1);
        String takenName = MarketSeasons.nameOf(USER, Role.DEFENDER, 1);
        MarketSeasons.addFreeAgent(season, id, freeAgentPlayer(takenName), SALARY);

        assertRefusedWithoutChange(season, id, PurchaseOutcome.NAME_TAKEN);
    }

    @Test
    void theRefusalChecksComeInTheOrderOfTheSpecification() {
        Squad full = MarketSeasons.squad(USER, 2, 9, 8, 6);
        League league = MarketSeasons.league(full, MarketSeasons.minimumSquad(BRAVO));
        Season season = MarketSeasons.season(league, MID_SEASON_ROUNDS, 0);
        PlayerId id = MarketSeasons.freeAgentId(league, 1);
        MarketSeasons.addFreeAgent(season, id, freeAgentPlayer(MarketSeasons.nameOf(USER, Role.DEFENDER, 1)),
                SALARY);

        assertThat(desk.quoteOf(season, id).refusal()).contains(PurchaseOutcome.ROSTER_FULL);
    }

    @Test
    void aPlayerOfTheComputerClubCanBeBoughtEvenIfTheSellerFallsBelowTheMinimum() {
        League league = MarketSeasons.standardLeague();
        Season season = MarketSeasons.season(league, MID_SEASON_ROUNDS, RICH);
        PlayerId id = listedByBravo(season, 1);
        Squad bravoBefore = season.league().teamNamed(BRAVO).squad();

        PurchaseOutcome outcome = desk.buy(season, id);

        Squad bravoAfter = season.league().teamNamed(BRAVO).squad();
        assertThat(bravoBefore.players()).hasSize(18);
        assertThat(outcome).isEqualTo(PurchaseOutcome.BOUGHT);
        assertThat(bravoAfter.players()).hasSize(17);
        assertThat(MarketSeasons.rosterRule().isBelowMinimum(bravoAfter)).isTrue();
    }

    @Test
    void everyPercentFromThirtyToOneHundredInStepsOfTenCanBeListed() {
        for (int percent = 30; percent <= 100; percent += 10) {
            Season season = seasonWithUserRosterOf21();
            PlayerId id = userForward(season, 1);

            ListingOutcome outcome = desk.list(season, id, percent);

            assertThat(outcome).as("percent " + percent).isEqualTo(ListingOutcome.LISTED);
            assertThat(season.market().listingOf(id)).contains(new SaleListing(id, USER, percent, 0));
        }
    }

    @Test
    void percentsOutsideTheOfferedRangeOrOffTheStepAreRefused() {
        for (int percent : List.of(25, 105, 35)) {
            Season season = seasonWithUserRosterOf21();
            PlayerId id = userForward(season, 1);
            TransferMarket marketBefore = season.market();

            ListingOutcome outcome = desk.list(season, id, percent);

            assertThat(outcome).as("percent " + percent).isEqualTo(ListingOutcome.PERCENT_NOT_ALLOWED);
            assertThat(season.market()).isSameAs(marketBefore);
        }
    }

    @Test
    void aPlayerAlreadyListedCannotBeListedAgain() {
        Season season = seasonWithUserRosterOf21();
        PlayerId id = userForward(season, 1);
        desk.list(season, id, 100);
        TransferMarket marketBefore = season.market();

        ListingOutcome outcome = desk.list(season, id, 60);

        assertThat(outcome).isEqualTo(ListingOutcome.ALREADY_LISTED);
        assertThat(season.market()).isSameAs(marketBefore);
    }

    @Test
    void aListingThatWouldTakeTheRosterBelowTheMinimumIsRefusedCountingTheOnesAlreadyListed() {
        Squad nineteen = MarketSeasons.squad(USER, 2, 6, 6, 5);
        League league = MarketSeasons.league(nineteen, MarketSeasons.minimumSquad(BRAVO));
        Season season = MarketSeasons.season(league, MID_SEASON_ROUNDS, RICH);
        PlayerId first = userForward(season, 1);
        PlayerId second = userForward(season, 2);

        ListingOutcome firstOutcome = desk.list(season, first, 100);
        TransferMarket marketAfterTheFirst = season.market();
        ListingOutcome secondOutcome = desk.list(season, second, 100);

        assertThat(firstOutcome).isEqualTo(ListingOutcome.LISTED);
        assertThat(secondOutcome).isEqualTo(ListingOutcome.BELOW_ROSTER_MINIMUM);
        assertThat(season.market()).isSameAs(marketAfterTheFirst);
    }

    @Test
    void aListingThatWouldTakeARoleBelowItsMinimumIsRefusedCountingTheOnesAlreadyListed() {
        Season season = seasonWithUserRosterOf21();
        PlayerId goalkeeper = season.league().idOf(USER, MarketSeasons.nameOf(USER, Role.GOALKEEPER, 1));
        PlayerId firstForward = userForward(season, 1);
        PlayerId secondForward = userForward(season, 2);
        PlayerId thirdForward = userForward(season, 3);

        assertThat(desk.list(season, goalkeeper, 100)).isEqualTo(ListingOutcome.BELOW_ROLE_MINIMUM);
        assertThat(desk.list(season, firstForward, 100)).isEqualTo(ListingOutcome.LISTED);
        assertThat(desk.list(season, secondForward, 100)).isEqualTo(ListingOutcome.BELOW_ROLE_MINIMUM);
        assertThat(desk.list(season, thirdForward, 100)).isEqualTo(ListingOutcome.BELOW_ROLE_MINIMUM);
        assertThat(season.market().listings()).hasSize(1);
    }

    @Test
    void aPlayerOfAnotherClubCannotBeListedThroughTheDesk() {
        Season season = standardSeason(MID_SEASON_ROUNDS, RICH);
        PlayerId ofBravo = season.league().idOf(BRAVO, MarketSeasons.nameOf(BRAVO, Role.DEFENDER, 1));

        assertThatIllegalArgumentException()
                .isThrownBy(() -> desk.list(season, ofBravo, 100))
                .withMessageContaining("is not in the roster of the user team")
                .withMessageContaining(String.valueOf(ofBravo.value()));
    }

    @Test
    void aSeasonWithoutEconomyCannotListNorWithdraw() {
        League league = MarketSeasons.standardLeague();
        Season season = MarketSeasons.seasonWithoutEconomy(league);
        PlayerId own = league.idOf(USER, MarketSeasons.nameOf(USER, Role.FORWARD, 1));

        assertThat(desk.list(season, own, 100)).isEqualTo(ListingOutcome.NO_ECONOMY);
        assertThat(desk.withdraw(season, own)).isEqualTo(ListingOutcome.NO_ECONOMY);
    }

    @Test
    void aListedPlayerCanBeWithdrawnAtAnyTimeAndStaysInTheRoster() {
        Season season = seasonWithUserRosterOf21();
        PlayerId id = userForward(season, 1);
        desk.list(season, id, 60);

        ListingOutcome outcome = desk.withdraw(season, id);

        assertThat(outcome).isEqualTo(ListingOutcome.WITHDRAWN);
        assertThat(season.market().listingOf(id)).isEmpty();
        assertThat(season.league().teamNameOf(id)).contains(USER);
    }

    @Test
    void aPlayerNotListedByTheUserCannotBeWithdrawn() {
        Season season = standardSeason(MID_SEASON_ROUNDS, RICH);
        PlayerId own = userForward(season, 1);
        PlayerId listedByTheComputer = listedByBravo(season, 1);
        TransferMarket marketBefore = season.market();

        assertThat(desk.withdraw(season, own)).isEqualTo(ListingOutcome.NOT_LISTED);
        assertThat(desk.withdraw(season, listedByTheComputer)).isEqualTo(ListingOutcome.NOT_LISTED);
        assertThat(season.market()).isSameAs(marketBefore);
    }

    @Test
    void afterTheLastRoundPurchaseListingAndWithdrawalAnswerMarketClosedAndChangeNothing() {
        League league = MarketSeasons.standardLeague();
        Season season = MarketSeasons.season(league, MarketSeasons.ROUNDS, RICH);
        PlayerId bought = MarketSeasons.freeAgentId(league, 1);
        MarketSeasons.addFreeAgent(season, bought, freeAgentPlayer("Free Agent"), SALARY);
        PlayerId listed = userForward(season, 1);
        MarketSeasons.list(season, listed, USER, 100);
        PlayerId notListed = userForward(season, 2);
        League leagueBefore = season.league();
        LeagueEconomy economyBefore = season.economy();
        TransferMarket marketBefore = season.market();

        assertThat(desk.buy(season, bought)).isEqualTo(PurchaseOutcome.MARKET_CLOSED);
        assertThat(desk.list(season, notListed, 100)).isEqualTo(ListingOutcome.MARKET_CLOSED);
        assertThat(desk.withdraw(season, listed)).isEqualTo(ListingOutcome.MARKET_CLOSED);

        assertThat(season.league()).isSameAs(leagueBefore);
        assertThat(season.economy()).isSameAs(economyBefore);
        assertThat(season.market()).isSameAs(marketBefore);
        assertThat(season.market().listingOf(listed)).isPresent();
    }

    @Test
    void nullArgumentsAreRefused() {
        Season season = standardSeason(MID_SEASON_ROUNDS, RICH);
        PlayerId id = userForward(season, 1);

        assertThatNullPointerException().isThrownBy(() -> desk.buy(null, id))
                .withMessageContaining("season must not be null");
        assertThatNullPointerException().isThrownBy(() -> desk.quoteOf(season, null))
                .withMessageContaining("player id must not be null");
        assertThatNullPointerException().isThrownBy(() -> desk.list(season, null, 100))
                .withMessageContaining("player id must not be null");
        assertThatNullPointerException().isThrownBy(() -> desk.withdraw(null, id))
                .withMessageContaining("season must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> TransferDesk.of(null, MarketSeasons.rosterRule(),
                        MarketProfile.defaults().price()))
                .withMessageContaining("transfer executor must not be null");
    }

    private void assertRefusedWithoutChange(Season season, PlayerId id, PurchaseOutcome expected) {
        League leagueBefore = season.league();
        LeagueEconomy economyBefore = season.economy();
        TransferMarket marketBefore = season.market();
        Optional<PurchaseOutcome> quoted = desk.quoteOf(season, id).refusal();

        PurchaseOutcome outcome = desk.buy(season, id);

        assertThat(outcome).isEqualTo(expected);
        assertThat(quoted).contains(expected);
        assertThat(season.league()).isSameAs(leagueBefore);
        assertThat(season.economy()).isSameAs(economyBefore);
        assertThat(season.market()).isSameAs(marketBefore);
    }

    private static Season standardSeason(int closedRounds, int userBalance) {
        League league = MarketSeasons.standardLeague();
        return MarketSeasons.season(league, closedRounds, userBalance);
    }

    private static Season seasonWithUserRosterOf21() {
        Squad twentyOne = MarketSeasons.squad(USER, 2, 8, 7, 4);
        League league = MarketSeasons.league(twentyOne, MarketSeasons.minimumSquad(BRAVO));
        return MarketSeasons.season(league, MID_SEASON_ROUNDS, RICH);
    }

    private static PlayerId listedByBravo(Season season, int defenderNumber) {
        String name = MarketSeasons.nameOf(BRAVO, Role.DEFENDER, defenderNumber);
        PlayerId id = season.league().idOf(BRAVO, name);
        MarketSeasons.list(season, id, BRAVO, 100);
        return id;
    }

    private static PlayerId userForward(Season season, int number) {
        String name = MarketSeasons.nameOf(USER, Role.FORWARD, number);
        return season.league().idOf(USER, name);
    }

    private static Player freeAgentPlayer(String name) {
        return MarketSeasons.playerOf(name, Role.MIDFIELDER, MarketSeasons.VETERAN_AGE);
    }

    private static int totalMoneyOf(Season season) {
        return season.economy().accounts().values().stream()
                .mapToInt(ClubAccount::balanceThousands)
                .sum();
    }
}

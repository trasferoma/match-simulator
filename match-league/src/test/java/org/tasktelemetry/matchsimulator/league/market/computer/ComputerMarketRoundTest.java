package org.tasktelemetry.matchsimulator.league.market.computer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.ADULT_AGE;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.BRAVO;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.CHARLIE;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.DEFAULT_BALANCE;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.DELTA;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.FIVE_STARS_LEVEL;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.FLOOR_LEVEL;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.ROUNDS;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.SALARY;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.THREE_STARS_LEVEL;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.USER;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.balanceOf;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.nameOf;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.MovementCause;
import org.tasktelemetry.matchsimulator.league.market.MarketChange;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.market.PurchaseOutcome;
import org.tasktelemetry.matchsimulator.league.market.SaleListing;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.market.TransferExecutor;
import org.tasktelemetry.matchsimulator.league.market.TransferReason;
import org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.ClubFinances;
import org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.Roster;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;

class ComputerMarketRoundTest {

    private static final int IN_THE_FIRST_ROUND = 1;
    private static final int BEFORE_THE_FIRST_ROUND = 0;
    private static final int RICHER_BALANCE = 8000;
    private static final int POORER_BALANCE = 5000;
    private static final int BARGAIN_PERCENT = 60;
    private static final int FULL_PRICE = 100;
    private static final int OLD_LISTING_ROUNDS = 2;
    private static final int SEASON_OPENING_BALANCE = 2950;
    private static final int OPENING_PAYROLL = 2000;
    private static final int OPENING_REQUEST = 200;
    private static final int FREE_AGENT_PRICE = 300;
    private static final int SIXTEEN_PLAYERS_SALARY = 125;
    private static final int TWENTY_PLAYERS_SALARY = 100;
    private static final double PRICE_MULTIPLIER_OF_THE_STRICT_ROUND = 5.0;

    private final ComputerMarketKit kit = ComputerMarketKit.standard();
    private final ComputerMarketRound round = kit.round();

    @Test
    void twoClubsOnTheSamePlayerTheRicherOneWinsAndTheOtherDoesNotBuy() {
        ComputerMarketRound everyRound = ComputerMarketKit.of(ComputerSeasons.marketWithTurnEvery(1)).round();
        Season season = conflictSeason(List.of(USER, BRAVO, CHARLIE, DELTA), POORER_BALANCE, RICHER_BALANCE);

        MarketChange change = everyRound.afterRound(season);

        assertThat(change.transfers()).extracting(Transfer::buyerTeam).containsExactly(CHARLIE);
        assertThat(season.league().teamNamed(BRAVO).squad().players()).hasSize(21);
        assertThat(season.league().teamNamed(CHARLIE).squad().players()).hasSize(22);
    }

    @Test
    void withTheSameBalanceTheFirstNameWinsTheConflict() {
        ComputerMarketRound everyRound = ComputerMarketKit.of(ComputerSeasons.marketWithTurnEvery(1)).round();
        Season season = conflictSeason(List.of(USER, BRAVO, CHARLIE, DELTA), POORER_BALANCE, POORER_BALANCE);

        MarketChange change = everyRound.afterRound(season);

        assertThat(change.transfers()).extracting(Transfer::buyerTeam).containsExactly(BRAVO);
    }

    @Test
    void theOrderOfTheClubsInTheLeagueDoesNotChangeTheOutcome() {
        ComputerMarketRound everyRound = ComputerMarketKit.of(ComputerSeasons.marketWithTurnEvery(1)).round();
        Season inOrder = conflictSeason(List.of(USER, BRAVO, CHARLIE, DELTA), POORER_BALANCE, RICHER_BALANCE);
        Season shuffled = conflictSeason(List.of(USER, DELTA, CHARLIE, BRAVO), POORER_BALANCE, RICHER_BALANCE);

        MarketChange inOrderChange = everyRound.afterRound(inOrder);
        MarketChange shuffledChange = everyRound.afterRound(shuffled);

        assertThat(summaryOf(inOrderChange)).isEqualTo(summaryOf(shuffledChange));
        assertThat(balanceOf(inOrder, CHARLIE)).isEqualTo(balanceOf(shuffled, CHARLIE));
        assertThat(balanceOf(inOrder, BRAVO)).isEqualTo(balanceOf(shuffled, BRAVO));
    }

    @Test
    void aNewUserBargainIsBoughtByAClubOutOfTurnAndTheUserIsPaid() {
        Season season = bargainSeason(IN_THE_FIRST_ROUND);
        PlayerId bargain = season.league().idOf(USER, nameOf(USER, Role.DEFENDER, 1));
        ComputerSeasons.list(season, bargain, USER, BARGAIN_PERCENT);
        int userBalanceBefore = balanceOf(season, USER);

        MarketChange change = round.afterRound(season);

        assertThat(kit.schedule().movesAfter(season, IN_THE_FIRST_ROUND)).doesNotContain(BRAVO);
        assertThat(change.transfers()).hasSize(1);
        Transfer transfer = change.transfers().getFirst();
        assertThat(transfer.buyerTeam()).isEqualTo(BRAVO);
        assertThat(transfer.reason()).isEqualTo(TransferReason.OUT_OF_TURN_BARGAIN);
        assertThat(season.league().teamNameOf(bargain)).contains(BRAVO);
        assertThat(season.market().listingOf(bargain)).isEmpty();
        assertThat(balanceOf(season, USER)).isEqualTo(userBalanceBefore + transfer.priceThousands());
        List<FinancialMovement> movements = season.economy().account(USER).movements();
        assertThat(movements).extracting(FinancialMovement::cause).contains(MovementCause.TRANSFER_SALE);
    }

    @Test
    void aClubInTurnBuysABargainAsAnOrdinaryBargain() {
        Season season = bargainSeason(IN_THE_FIRST_ROUND);
        ComputerMarketRound everyRound = ComputerMarketKit.of(ComputerSeasons.marketWithTurnEvery(1)).round();
        PlayerId bargain = season.league().idOf(USER, nameOf(USER, Role.DEFENDER, 1));
        ComputerSeasons.list(season, bargain, USER, BARGAIN_PERCENT);

        MarketChange change = everyRound.afterRound(season);

        assertThat(change.transfers()).extracting(Transfer::reason).containsExactly(TransferReason.BARGAIN);
    }

    @Test
    void aMoveThatNoLongerHoldsWhenItIsExecutedIsSkipped() {
        MarketProfile pricier = ComputerSeasons.marketWithPriceMultiplier(PRICE_MULTIPLIER_OF_THE_STRICT_ROUND);
        TransferExecutor pricierExecutor = ComputerSeasons.executor(pricier);
        MarketProfile everyRoundTurn = ComputerSeasons.marketWithTurnEvery(1);
        ComputerMarketRound strictRound = ComputerMarketKit.of(everyRoundTurn, pricierExecutor).round();
        Season season = conflictSeason(List.of(USER, BRAVO, CHARLIE, DELTA), POORER_BALANCE, 1000);
        int bravoBalance = balanceOf(season, BRAVO);

        MarketChange change = strictRound.afterRound(season);

        assertThat(change.transfers()).isEmpty();
        assertThat(balanceOf(season, BRAVO)).isEqualTo(bravoBalance);
        assertThat(season.league().teamNamed(BRAVO).squad().players()).hasSize(21);
    }

    @Test
    void afterTheLastRoundNobodyBuysAndTheListingsDoNotGetOlder() {
        Season season = bargainSeason(ROUNDS);
        PlayerId bargain = season.league().idOf(USER, nameOf(USER, Role.DEFENDER, 1));
        ComputerSeasons.list(season, bargain, USER, BARGAIN_PERCENT);
        List<SaleListing> listingsBefore = season.market().listings();

        MarketChange change = round.afterRound(season);

        assertThat(change.transfers()).isEmpty();
        assertThat(change.market().listings()).isEqualTo(listingsBefore);
        assertThat(season.league().teamNameOf(bargain)).contains(USER);
    }

    @Test
    void everyListingGetsOneRoundOlderAndANewListingOfTheComputerStartsFromZero() {
        Season season = seasonWithAFullRosterInTurn();
        PlayerId oldListing = season.league().idOf(USER, nameOf(USER, Role.DEFENDER, 1));
        ComputerSeasons.list(season, oldListing, USER, FULL_PRICE, OLD_LISTING_ROUNDS);

        MarketChange change = round.afterRound(season);

        PlayerId newListing = season.league().idOf(CHARLIE, nameOf(CHARLIE, Role.FORWARD, 7));
        assertThat(change.market().listingOf(oldListing).orElseThrow().listedRounds())
                .isEqualTo(OLD_LISTING_ROUNDS + 1);
        SaleListing computerListing = change.market().listingOf(newListing).orElseThrow();
        assertThat(computerListing.sellerTeam()).isEqualTo(CHARLIE);
        assertThat(computerListing.percent()).isEqualTo(FULL_PRICE);
        assertThat(computerListing.listedRounds()).isZero();
    }

    @Test
    void theSeasonOpeningMakesEveryClubEvaluateAMoveWithoutChargingTheSalary() {
        Squad bravo = Roster.of(BRAVO)
                .add(Role.GOALKEEPER, 2, FLOOR_LEVEL)
                .add(Role.DEFENDER, 8, THREE_STARS_LEVEL)
                .add(Role.MIDFIELDER, 7, THREE_STARS_LEVEL)
                .add(Role.FORWARD, 4, THREE_STARS_LEVEL)
                .squad();
        Squad charlie = Roster.of(CHARLIE)
                .add(Role.GOALKEEPER, 2, THREE_STARS_LEVEL)
                .add(Role.DEFENDER, 8, THREE_STARS_LEVEL)
                .add(Role.MIDFIELDER, 7, THREE_STARS_LEVEL)
                .add(Role.FORWARD, 4, FLOOR_LEVEL)
                .squad();
        League league = ComputerSeasons.league(ComputerSeasons.standardSquad(USER, THREE_STARS_LEVEL), bravo,
                charlie, ComputerSeasons.standardSquad(DELTA, FIVE_STARS_LEVEL));
        Season season = ComputerSeasons.season(league, BEFORE_THE_FIRST_ROUND);
        PlayerId goalkeeper = freeAgent(season, 1, "Free Goalkeeper", Role.GOALKEEPER, FIVE_STARS_LEVEL);
        PlayerId forward = freeAgent(season, 2, "Free Forward", Role.FORWARD, FIVE_STARS_LEVEL);

        MarketChange change = round.seasonOpening(season);

        assertThat(change.transfers()).extracting(Transfer::id).containsExactly(goalkeeper, forward);
        Transfer bravoPurchase = change.transfers().get(0);
        Transfer charliePurchase = change.transfers().get(1);
        assertThat(bravoPurchase.buyerTeam()).isEqualTo(BRAVO);
        assertThat(charliePurchase.buyerTeam()).isEqualTo(CHARLIE);
        assertThat(balanceOf(season, BRAVO)).isEqualTo(DEFAULT_BALANCE - bravoPurchase.priceThousands());
        assertThat(balanceOf(season, CHARLIE)).isEqualTo(DEFAULT_BALANCE - charliePurchase.priceThousands());
    }

    @Test
    void theOpeningCapacityCountsThePayrollAndTheYoungstersStillNeededAfterThePurchase() {
        Squad sixteenPlayers = Roster.of(BRAVO)
                .add(Role.GOALKEEPER, 2, FLOOR_LEVEL)
                .add(Role.DEFENDER, 5, FLOOR_LEVEL)
                .add(Role.MIDFIELDER, 5, FLOOR_LEVEL)
                .add(Role.FORWARD, 4, FLOOR_LEVEL)
                .squad();
        Season season = openingSeason(sixteenPlayers, SIXTEEN_PLAYERS_SALARY);
        freeAgentAtTheOpeningPrice(season);

        MarketChange change = round.seasonOpening(season);

        assertThat(change.transfers()).isEmpty();
    }

    @Test
    void theSameClubWithItsRosterAtTheMinimumsNeedsNoYoungstersAndBuys() {
        Squad twentyPlayers = Roster.of(BRAVO)
                .add(Role.GOALKEEPER, 2, FLOOR_LEVEL)
                .add(Role.DEFENDER, 5, FLOOR_LEVEL)
                .add(Role.MIDFIELDER, 5, FLOOR_LEVEL)
                .add(Role.FORWARD, 8, FLOOR_LEVEL)
                .squad();
        Season season = openingSeason(twentyPlayers, TWENTY_PLAYERS_SALARY);
        PlayerId defender = freeAgentAtTheOpeningPrice(season);

        MarketChange change = round.seasonOpening(season);

        assertThat(change.transfers()).extracting(Transfer::id).containsExactly(defender);
        assertThat(change.transfers().getFirst().reason()).isEqualTo(TransferReason.BARGAIN);
        assertThat(balanceOf(season, BRAVO)).isEqualTo(SEASON_OPENING_BALANCE - FREE_AGENT_PRICE);
    }

    @Test
    void aClubLeftBelowTheMinimumByTheUserBuysAtTheNextCloseOutOfTurnAndKeepsItsTurn() {
        Season season = seasonWithClubAtEighteenListingAForward();
        PlayerId listedForward = season.league().idOf(BRAVO, nameOf(BRAVO, Role.FORWARD, 6));
        PurchaseOutcome outcome = kit.desk().buy(season, listedForward);
        PlayerId defender = freeAgent(season, 1, "Free Defender", Role.DEFENDER, FLOOR_LEVEL);

        MarketChange change = round.afterRound(season);

        assertThat(outcome).isEqualTo(PurchaseOutcome.BOUGHT);
        assertThat(change.transfers()).hasSize(1);
        Transfer transfer = change.transfers().getFirst();
        assertThat(transfer.id()).isEqualTo(defender);
        assertThat(transfer.buyerTeam()).isEqualTo(BRAVO);
        assertThat(transfer.reason()).isEqualTo(TransferReason.ROSTER_MINIMUM);
        assertThat(kit.schedule().movesAfter(season, 3)).contains(BRAVO);
    }

    @Test
    void withNothingWithinReachTheClubBelowTheMinimumTriesAgainAtTheNextClose() {
        Season season = seasonWithClubAtEighteenListingAForward();
        PlayerId listedForward = season.league().idOf(BRAVO, nameOf(BRAVO, Role.FORWARD, 6));
        kit.desk().buy(season, listedForward);

        MarketChange firstClose = round.afterRound(season);
        PlayerId defender = freeAgent(season, 1, "Free Defender", Role.DEFENDER, FLOOR_LEVEL);
        MarketChange nextClose = round.afterRound(season);

        assertThat(firstClose.transfers()).isEmpty();
        assertThat(nextClose.transfers()).extracting(Transfer::id).containsExactly(defender);
    }

    @Test
    void theSameSeasonGivesTheSameMovesEveryTime() {
        ComputerMarketRound everyRound = ComputerMarketKit.of(ComputerSeasons.marketWithTurnEvery(1)).round();
        Season first = conflictSeason(List.of(USER, BRAVO, CHARLIE, DELTA), POORER_BALANCE, RICHER_BALANCE);
        Season second = conflictSeason(List.of(USER, BRAVO, CHARLIE, DELTA), POORER_BALANCE, RICHER_BALANCE);

        MarketChange firstChange = everyRound.afterRound(first);
        MarketChange secondChange = everyRound.afterRound(second);

        assertThat(firstChange.transfers()).isEqualTo(secondChange.transfers());
        assertThat(firstChange.market().listings()).isEqualTo(secondChange.market().listings());
    }

    @Test
    void aSeasonWithoutMarketIsLeftUntouched() {
        League league = ComputerSeasons.league(ComputerSeasons.standardSquad(USER, THREE_STARS_LEVEL),
                ComputerSeasons.standardSquad(BRAVO, THREE_STARS_LEVEL),
                ComputerSeasons.standardSquad(CHARLIE, THREE_STARS_LEVEL),
                ComputerSeasons.standardSquad(DELTA, THREE_STARS_LEVEL));
        Season season = Season.started(league);

        MarketChange afterRound = round.afterRound(season);
        MarketChange atOpening = round.seasonOpening(season);

        assertThat(afterRound.transfers()).isEmpty();
        assertThat(atOpening.transfers()).isEmpty();
        assertThat(afterRound.league()).isSameAs(season.league());
        assertThat(atOpening.market().isOpen()).isFalse();
    }

    @Test
    void theMissingArgumentsAreRefused() {
        MarketTurnSchedule schedule = kit.schedule();
        ComputerTransferPolicy policy = kit.policy();
        TransferExecutor executor = kit.executor();

        assertThatNullPointerException().isThrownBy(() -> round.afterRound(null));
        assertThatNullPointerException().isThrownBy(() -> round.seasonOpening(null));
        assertThatNullPointerException().isThrownBy(
                () -> ComputerMarketRound.of(null, policy, executor, kit.rosterRule()));
        assertThatNullPointerException().isThrownBy(
                () -> ComputerMarketRound.of(schedule, null, executor, kit.rosterRule()));
        assertThatNullPointerException().isThrownBy(
                () -> ComputerMarketRound.of(schedule, policy, null, kit.rosterRule()));
        assertThatNullPointerException().isThrownBy(
                () -> ComputerMarketRound.of(schedule, policy, executor, null));
    }

    private Season conflictSeason(List<String> order, int bravoBalance, int charlieBalance) {
        Squad bravo = weakGoalkeepersSquad(BRAVO);
        Squad charlie = weakGoalkeepersSquad(CHARLIE);
        Squad user = ComputerSeasons.standardSquad(USER, THREE_STARS_LEVEL);
        Squad delta = ComputerSeasons.standardSquad(DELTA, FIVE_STARS_LEVEL);
        Map<String, Squad> squadsByName = Map.of(USER, user, BRAVO, bravo, CHARLIE, charlie, DELTA, delta);
        List<Squad> squads = order.stream()
                .map(squadsByName::get)
                .toList();
        League league = ComputerSeasons.league(squads);
        Map<String, ClubFinances> finances = ComputerSeasons.finances(BRAVO, bravoBalance, SALARY);
        finances.put(CHARLIE, new ClubFinances(charlieBalance, SALARY));
        Season season = ComputerSeasons.season(league, IN_THE_FIRST_ROUND, finances);
        freeAgent(season, 1, "Free Goalkeeper", Role.GOALKEEPER, FIVE_STARS_LEVEL);
        return season;
    }

    private Squad weakGoalkeepersSquad(String team) {
        return Roster.of(team)
                .add(Role.GOALKEEPER, 2, FLOOR_LEVEL)
                .add(Role.DEFENDER, 8, THREE_STARS_LEVEL)
                .add(Role.MIDFIELDER, 7, THREE_STARS_LEVEL)
                .add(Role.FORWARD, 4, THREE_STARS_LEVEL)
                .squad();
    }

    private Season bargainSeason(int closedRounds) {
        Squad bravo = Roster.of(BRAVO)
                .add(Role.GOALKEEPER, 2, FIVE_STARS_LEVEL)
                .add(Role.DEFENDER, 7, FIVE_STARS_LEVEL)
                .add(Role.MIDFIELDER, 7, FIVE_STARS_LEVEL)
                .add(Role.FORWARD, 4, FIVE_STARS_LEVEL)
                .squad();
        League league = ComputerSeasons.league(ComputerSeasons.standardSquad(USER, THREE_STARS_LEVEL), bravo,
                ComputerSeasons.standardSquad(CHARLIE, FIVE_STARS_LEVEL),
                ComputerSeasons.standardSquad(DELTA, FIVE_STARS_LEVEL));
        return ComputerSeasons.season(league, closedRounds);
    }

    private Season seasonWithAFullRosterInTurn() {
        Squad charlie = Roster.of(CHARLIE)
                .add(Role.GOALKEEPER, 3, THREE_STARS_LEVEL)
                .add(Role.DEFENDER, 8, THREE_STARS_LEVEL)
                .add(Role.MIDFIELDER, 7, THREE_STARS_LEVEL)
                .add(Role.FORWARD, 7, THREE_STARS_LEVEL)
                .squad();
        League league = ComputerSeasons.league(ComputerSeasons.standardSquad(USER, THREE_STARS_LEVEL),
                ComputerSeasons.standardSquad(BRAVO, FIVE_STARS_LEVEL), charlie,
                ComputerSeasons.standardSquad(DELTA, FIVE_STARS_LEVEL));
        return ComputerSeasons.season(league, IN_THE_FIRST_ROUND);
    }

    private Season seasonWithClubAtEighteenListingAForward() {
        Squad bravo = Roster.of(BRAVO)
                .add(Role.GOALKEEPER, 2, THREE_STARS_LEVEL)
                .add(Role.DEFENDER, 5, THREE_STARS_LEVEL)
                .add(Role.MIDFIELDER, 5, THREE_STARS_LEVEL)
                .add(Role.FORWARD, 6, THREE_STARS_LEVEL)
                .squad();
        League league = ComputerSeasons.league(ComputerSeasons.standardSquad(USER, THREE_STARS_LEVEL), bravo,
                ComputerSeasons.standardSquad(CHARLIE, FIVE_STARS_LEVEL),
                ComputerSeasons.standardSquad(DELTA, FIVE_STARS_LEVEL));
        Season season = ComputerSeasons.season(league, IN_THE_FIRST_ROUND);
        PlayerId forward = league.idOf(BRAVO, nameOf(BRAVO, Role.FORWARD, 6));
        ComputerSeasons.list(season, forward, BRAVO, FULL_PRICE);
        return season;
    }

    private Season openingSeason(Squad bravo, int bravoSalary) {
        League league = ComputerSeasons.league(ComputerSeasons.standardSquad(USER, THREE_STARS_LEVEL), bravo,
                ComputerSeasons.standardSquad(CHARLIE, FIVE_STARS_LEVEL),
                ComputerSeasons.standardSquad(DELTA, FIVE_STARS_LEVEL));
        Map<String, ClubFinances> finances = ComputerSeasons.finances(BRAVO, SEASON_OPENING_BALANCE,
                bravoSalary);
        assertThat(bravoSalary * bravo.players().size()).isEqualTo(OPENING_PAYROLL);
        return ComputerSeasons.season(league, BEFORE_THE_FIRST_ROUND, finances);
    }

    private PlayerId freeAgentAtTheOpeningPrice(Season season) {
        Player defender = ComputerSeasons.player("Free Defender", Role.DEFENDER, ADULT_AGE, FLOOR_LEVEL);
        return ComputerSeasons.addFreeAgent(season, 1, defender, OPENING_REQUEST);
    }

    private PlayerId freeAgent(Season season, int number, String name, Role role, int level) {
        Player player = ComputerSeasons.player(name, role, ADULT_AGE, level);
        return ComputerSeasons.addFreeAgent(season, number, player);
    }

    private List<String> summaryOf(MarketChange change) {
        return change.transfers().stream()
                .map(transfer -> transfer.buyerTeam() + " " + transfer.playerName() + " " + transfer.priceThousands())
                .toList();
    }
}

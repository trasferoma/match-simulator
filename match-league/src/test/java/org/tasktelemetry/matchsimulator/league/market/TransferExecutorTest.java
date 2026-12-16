package org.tasktelemetry.matchsimulator.league.market;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.tasktelemetry.matchsimulator.league.market.MarketSeasons.BRAVO;
import static org.tasktelemetry.matchsimulator.league.market.MarketSeasons.CHARLIE;
import static org.tasktelemetry.matchsimulator.league.market.MarketSeasons.OTHER_BALANCE;
import static org.tasktelemetry.matchsimulator.league.market.MarketSeasons.SALARY;
import static org.tasktelemetry.matchsimulator.league.market.MarketSeasons.USER;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.availability.Absence;
import org.tasktelemetry.matchsimulator.league.availability.AbsenceCause;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.availability.MissedRoundsLedger;
import org.tasktelemetry.matchsimulator.league.economy.AgreedRenewal;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.MovementCause;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.Attachment;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.AttachmentBook;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.NegotiationPhase;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.RenewalPrices;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.RenewalTalks;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.SeasonNegotiations;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.TalksBook;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.TermPrice;
import org.tasktelemetry.matchsimulator.league.history.SeasonHistory;
import org.tasktelemetry.matchsimulator.league.history.SeasonRecord;
import org.tasktelemetry.matchsimulator.league.leaders.GroupPodium;
import org.tasktelemetry.matchsimulator.league.leaders.PodiumSelector;
import org.tasktelemetry.matchsimulator.league.leaders.ScorerRow;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.management.ApprovalChange;
import org.tasktelemetry.matchsimulator.league.management.LeadersApprovalRule;
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.tally.SeasonTally;
import org.tasktelemetry.matchsimulator.league.tally.TallyLedger;

class TransferExecutorTest {

    private static final int MID_SEASON_ROUNDS = 3;
    private static final int RICH = 5000;
    private static final int PRICE = 800;
    private static final int LOW_SALARY = 500;
    private static final int REQUEST_WITHOUT_PODIUM = 675;
    private static final int REQUEST_WITH_WINNER_PODIUM = 752;
    private static final int SECOND_SEASON = 2;
    private static final int YOUNG_AGE = 22;

    private final TransferExecutor executor = MarketSeasons.executor();

    @Test
    void thePlayerKeepsHisIdAndGoesToTheTailOfTheBuyerRoster() {
        Season season = standardSeason();
        PlayerId id = listedByBravo(season, 1);
        String name = MarketSeasons.nameOf(BRAVO, Role.DEFENDER, 1);

        MarketChange change = executor.execute(season, id, USER, TransferReason.USER_PURCHASE, true);

        LeagueTeam buyer = change.league().teamNamed(USER);
        assertThat(buyer.playerIds().getLast()).isEqualTo(id);
        assertThat(buyer.squad().players().getLast().name()).isEqualTo(name);
        assertThat(change.league().teamNamed(BRAVO).playerIds()).doesNotContain(id);
        assertThat(change.league().nextPlayerId()).isEqualTo(season.league().nextPlayerId());
        assertThat(season.league().teamNameOf(id)).contains(BRAVO);
        season.recordMarketChange(change);
        assertThat(season.league().teamNameOf(id)).contains(USER);
    }

    @Test
    void theAbsenceAndTheSeasonTalliesFollowThePlayerToTheNewClub() {
        League league = MarketSeasons.standardLeague();
        PlayerId id = league.idOf(BRAVO, MarketSeasons.nameOf(BRAVO, Role.DEFENDER, 1));
        Absence absence = new Absence(AbsenceCause.INJURED, 5);
        Absences absences = Absences.none().with(id, absence);
        Season season = MarketSeasons.season(league, MID_SEASON_ROUNDS, RICH, absences);
        MarketSeasons.list(season, id, BRAVO, 100);
        SeasonTally tally = new SeasonTally(2, 180, 3, 0, 0);
        season.recordTallies(TallyLedger.of(Map.of(id, tally)));

        MarketChange change = executor.execute(season, id, USER, TransferReason.USER_PURCHASE, true);
        season.recordMarketChange(change);

        assertThat(season.absences().absenceOf(id)).contains(absence);
        assertThat(season.tallies().tallyOf(id)).contains(tally);
        assertThat(season.league().teamNameOf(id)).contains(USER);
    }

    @Test
    void afterTheTransferTheLeadersShowThePlayerWithTheCurrentClubAndTheApprovalBonusGoesThere() {
        League league = MarketSeasons.standardLeague();
        PlayerId id = league.idOf(BRAVO, MarketSeasons.nameOf(BRAVO, Role.DEFENDER, 1));
        String name = MarketSeasons.nameOf(BRAVO, Role.DEFENDER, 1);
        Season season = MarketSeasons.season(league, MID_SEASON_ROUNDS, RICH);
        MarketSeasons.list(season, id, BRAVO, 100);
        SeasonTally tally = new SeasonTally(2, 180, 3, 0, 0);
        season.recordTallies(TallyLedger.of(Map.of(id, tally)));
        MarketChange change = executor.execute(season, id, USER, TransferReason.USER_PURCHASE, true);
        season.recordMarketChange(change);

        SeasonPodiums podiums = PodiumSelector.standard()
                .select(season.league(), season.tallies(), season.closedRoundCount());
        LeadersApprovalRule rule = new LeadersApprovalRule(ManagementProfile.defaults().leadersImpact());
        List<ApprovalChange> ofTheUser = rule.ofSeasonEnd(podiums, season.league(), USER);
        List<ApprovalChange> ofBravo = rule.ofSeasonEnd(podiums, season.league(), BRAVO);

        ScorerRow leader = podiums.groups().getFirst().scorers().getFirst();
        assertThat(leader.playerId()).isEqualTo(id);
        assertThat(leader.player().teamName()).isEqualTo(USER);
        assertThat(ofTheUser).hasSize(1);
        assertThat(ofTheUser.getFirst().arguments().getFirst()).isEqualTo(name);
        assertThat(ofBravo).isEmpty();
    }

    @Test
    void theRequestIncludesThePodiumMotivesOfTheLastSeasonReadById() {
        PlayerId bravoPlayer = standardLeagueIdOf(BRAVO, 1);
        Season withPodium = seasonWithPodiumOf(bravoPlayer, BRAVO, MarketSeasons.nameOf(BRAVO, Role.DEFENDER, 1));
        Season withoutPodium = secondSeasonWithoutHistory();
        withSalary(withPodium, bravoPlayer, LOW_SALARY);
        withSalary(withoutPodium, bravoPlayer, LOW_SALARY);
        MarketSeasons.list(withPodium, bravoPlayer, BRAVO, 100);
        MarketSeasons.list(withoutPodium, bravoPlayer, BRAVO, 100);

        int requestWithPodium = executor.termsOf(withPodium, bravoPlayer).contract().salaryThousands();
        int requestWithoutPodium = executor.termsOf(withoutPodium, bravoPlayer).contract().salaryThousands();

        assertThat(requestWithoutPodium).isEqualTo(REQUEST_WITHOUT_PODIUM);
        assertThat(requestWithPodium).isEqualTo(REQUEST_WITH_WINNER_PODIUM);
    }

    @Test
    void theRequestIsTheSameForWhoeverBuysThePlayer() {
        PlayerId bravoPlayer = standardLeagueIdOf(BRAVO, 1);
        Season season = seasonWithPodiumOf(bravoPlayer, BRAVO, MarketSeasons.nameOf(BRAVO, Role.DEFENDER, 1));
        withSalary(season, bravoPlayer, LOW_SALARY);
        MarketSeasons.list(season, bravoPlayer, BRAVO, 100);

        MarketChange byTheUser = executor.execute(season, bravoPlayer, USER, TransferReason.USER_PURCHASE, true);
        MarketChange byTheComputer = executor.execute(season, bravoPlayer, CHARLIE, TransferReason.REINFORCEMENT,
                true);

        PlayerContract userContract = byTheUser.economy().contracts().contractOf(bravoPlayer).orElseThrow();
        PlayerContract computerContract = byTheComputer.economy().contracts().contractOf(bravoPlayer).orElseThrow();
        assertThat(userContract).isEqualTo(computerContract);
        assertThat(userContract.salaryThousands()).isEqualTo(REQUEST_WITH_WINNER_PODIUM);
    }

    @Test
    void aFreeAgentWithAPodiumOfTheLastSeasonAsksTheSameRequest() {
        League league = MarketSeasons.standardLeague();
        PlayerId freeAgentId = MarketSeasons.freeAgentId(league, 1);
        Season season = seasonWithPodiumOf(league, freeAgentId, BRAVO, "Free Agent");
        MarketSeasons.addFreeAgent(season, freeAgentId, freeAgentPlayer("Free Agent"), LOW_SALARY);

        PlayerContract contract = executor.termsOf(season, freeAgentId).contract();

        assertThat(contract.salaryThousands()).isEqualTo(REQUEST_WITH_WINNER_PODIUM);
    }

    @Test
    void theSellerRenewalTalksAttachmentAndMissedRoundsAreRemovedAndTheOthersStay() {
        League league = MarketSeasons.standardLeague();
        Season season = MarketSeasons.season(league, MID_SEASON_ROUNDS, RICH);
        PlayerId sold = league.idOf(USER, MarketSeasons.nameOf(USER, Role.DEFENDER, 1));
        PlayerId kept = league.idOf(USER, MarketSeasons.nameOf(USER, Role.DEFENDER, 2));
        recordUserNegotiationsAndMissedRounds(season, sold, kept);
        MarketSeasons.list(season, sold, USER, 60);

        MarketChange change = executor.execute(season, sold, BRAVO, TransferReason.BARGAIN, true);
        season.recordMarketChange(change);

        assertThat(season.negotiations().talks().talksOf(sold)).isEmpty();
        assertThat(season.negotiations().attachments().attachmentOf(sold)).isEmpty();
        assertThat(season.negotiations().attachments().attachmentOf(kept)).isPresent();
        assertThat(season.missedRounds().roundsMissedBy(sold)).isZero();
        assertThat(season.missedRounds().roundsMissedBy(kept)).isEqualTo(1);
        assertThat(season.economy().contracts().contractOf(sold).orElseThrow().hasRenewal()).isFalse();
        season.recordMissedRounds(season.missedRounds());
        assertThat(season.league().teamNameOf(sold)).contains(BRAVO);
    }

    @Test
    void theUserIsPaidTheListingPriceAndTheBuyerPaysThePriceAndTheRemainingSalary() {
        League league = MarketSeasons.standardLeague();
        Season season = MarketSeasons.season(league, MID_SEASON_ROUNDS, RICH);
        PlayerId sold = league.idOf(USER, MarketSeasons.nameOf(USER, Role.DEFENDER, 1));
        String name = MarketSeasons.nameOf(USER, Role.DEFENDER, 1);
        MarketSeasons.list(season, sold, USER, 60);
        int price = 480;

        MarketChange change = executor.execute(season, sold, BRAVO, TransferReason.BARGAIN, true);

        PlayerContract contract = change.economy().contracts().contractOf(sold).orElseThrow();
        long remainingSalary = Math.round(contract.salaryThousands() * 0.5);
        ClubAccount seller = change.economy().account(USER);
        assertThat(seller.balanceThousands()).isEqualTo(RICH + price);
        FinancialMovement sale = seller.movements().getLast();
        assertThat(sale.cause()).isEqualTo(MovementCause.TRANSFER_SALE);
        assertThat(sale.amountThousands()).isEqualTo(price);
        assertThat(sale.arguments()).containsExactly(name, BRAVO);
        assertThat(change.economy().account(BRAVO).balanceThousands())
                .isEqualTo(OTHER_BALANCE - price - (int) remainingSalary);
    }

    @Test
    void aPlayerBoughtByTheUserStartsWithZeroMissedRoundsAndTheOtherEntriesStay() {
        League league = MarketSeasons.standardLeague();
        Season season = MarketSeasons.season(league, MID_SEASON_ROUNDS, RICH);
        PlayerId userPlayer = league.idOf(USER, MarketSeasons.nameOf(USER, Role.DEFENDER, 2));
        season.recordMissedRounds(MissedRoundsLedger.of(Map.of(userPlayer, 2)));
        PlayerId bought = listedByBravo(season, 1);

        MarketChange change = executor.execute(season, bought, USER, TransferReason.USER_PURCHASE, true);
        season.recordMarketChange(change);

        assertThat(season.missedRounds().roundsMissedBy(bought)).isZero();
        assertThat(season.missedRounds().entries()).containsOnlyKeys(userPlayer);
        assertThat(season.missedRounds().roundsMissedBy(userPlayer)).isEqualTo(2);
    }

    @Test
    void withoutTheRemainingSalaryOnlyThePriceIsCharged() {
        Season season = standardSeason();
        PlayerId id = listedByBravo(season, 1);

        MarketChange toTheUser = executor.execute(season, id, USER, TransferReason.USER_PURCHASE, false);
        MarketChange toTheComputer = executor.execute(season, id, CHARLIE, TransferReason.REINFORCEMENT, false);

        List<FinancialMovement> userMovements = toTheUser.economy().account(USER).movements();
        assertThat(userMovements).extracting(FinancialMovement::cause)
                .containsExactly(MovementCause.TRANSFER_PURCHASE);
        assertThat(toTheUser.economy().account(USER).balanceThousands()).isEqualTo(RICH - PRICE);
        assertThat(toTheComputer.economy().account(CHARLIE).balanceThousands()).isEqualTo(OTHER_BALANCE - PRICE);
        assertThat(toTheComputer.economy().account(CHARLIE).movements()).isEmpty();
    }

    @Test
    void theContractHasThePreferredTermAndTheCurrentSeasonCountsAsItsFirstYear() {
        League league = MarketSeasons.standardLeague();
        Season season = MarketSeasons.season(league, MID_SEASON_ROUNDS, RICH);
        PlayerId id = MarketSeasons.freeAgentId(league, 1);
        Player young = MarketSeasons.playerOf("Young Free Agent", Role.FORWARD, YOUNG_AGE);
        MarketSeasons.addFreeAgent(season, id, young, LOW_SALARY);
        int preferredYears = MarketSeasons.termRule().yearsFor(young);

        MarketChange change = executor.execute(season, id, USER, TransferReason.USER_PURCHASE, true);

        PlayerContract contract = change.economy().contracts().contractOf(id).orElseThrow();
        assertThat(contract.yearsLeft()).isEqualTo(preferredYears);
        assertThat(contract.yearsLeft()).isEqualTo(1);
        assertThat(contract.isExpiring()).isTrue();
    }

    @Test
    void aFreeAgentPurchaseIsRegisteredWithItsOwnCauseAndOnlyTheName() {
        League league = MarketSeasons.standardLeague();
        Season season = MarketSeasons.season(league, MID_SEASON_ROUNDS, RICH);
        PlayerId id = MarketSeasons.freeAgentId(league, 1);
        Player freeAgent = MarketSeasons.playerOf("Young Free Agent", Role.FORWARD, YOUNG_AGE);
        MarketSeasons.addFreeAgent(season, id, freeAgent, LOW_SALARY);

        MarketChange change = executor.execute(season, id, USER, TransferReason.USER_PURCHASE, true);

        FinancialMovement purchase = change.economy().account(USER).movements().getFirst();
        assertThat(purchase.cause()).isEqualTo(MovementCause.TRANSFER_PURCHASE_FREE_AGENT);
        assertThat(purchase.arguments()).containsExactly("Young Free Agent");
    }

    @Test
    void theUserRegisterKeepsTheMovementsAndAConsistentChainOfBalances() {
        Season season = standardSeason();
        PlayerId id = listedByBravo(season, 1);

        MarketChange change = executor.execute(season, id, USER, TransferReason.USER_PURCHASE, true);

        ClubAccount account = change.economy().account(USER);
        List<FinancialMovement> movements = account.movements();
        assertThat(movements).extracting(FinancialMovement::cause)
                .containsExactly(MovementCause.TRANSFER_PURCHASE, MovementCause.TRANSFER_SALARY);
        assertThat(movements.getFirst().balanceAfterThousands()).isEqualTo(RICH - PRICE);
        assertThat(movements.getLast().balanceAfterThousands()).isEqualTo(account.balanceThousands());
        assertThat(movements).extracting(FinancialMovement::closedRounds)
                .containsOnly(MID_SEASON_ROUNDS);
    }

    @Test
    void theTransferIsAddedToTheOnesOfTheClosingWithItsReason() {
        Season season = standardSeason();
        PlayerId id = listedByBravo(season, 1);
        Transfer previous = new Transfer(PlayerId.of(1), "Old Transfer", Optional.of(CHARLIE),
                MarketSeasons.DELTA, 10, TransferReason.BARGAIN);
        season.recordMarket(season.market().withLastTransfers(List.of(previous)));
        String name = MarketSeasons.nameOf(BRAVO, Role.DEFENDER, 1);
        Transfer expected = new Transfer(id, name, Optional.of(BRAVO), CHARLIE, PRICE, TransferReason.REINFORCEMENT);

        MarketChange change = executor.execute(season, id, CHARLIE, TransferReason.REINFORCEMENT, true);

        assertThat(change.transfers()).containsExactly(expected);
        assertThat(change.market().lastTransfers()).containsExactly(previous, expected);
        assertThat(change.market().listingOf(id)).isEmpty();
    }

    @Test
    void aFreeAgentLeavesTheMarketAndNoClubIsCredited() {
        League league = MarketSeasons.standardLeague();
        Season season = MarketSeasons.season(league, MID_SEASON_ROUNDS, RICH);
        PlayerId id = MarketSeasons.freeAgentId(league, 1);
        MarketSeasons.addFreeAgent(season, id, freeAgentPlayer("Free Agent"), SALARY);

        MarketChange change = executor.execute(season, id, CHARLIE, TransferReason.ROSTER_MINIMUM, true);

        assertThat(change.market().freeAgentOf(id)).isEmpty();
        assertThat(change.transfers().getFirst().sellerTeam()).isEmpty();
        assertThat(change.economy().account(BRAVO).balanceThousands()).isEqualTo(OTHER_BALANCE);
        assertThat(change.economy().account(USER).balanceThousands()).isEqualTo(RICH);
    }

    @Test
    void theSameStateGivesTheSameChange() {
        MarketChange first = changeOfThePurchaseOfAListedPlayer();
        MarketChange second = changeOfThePurchaseOfAListedPlayer();

        assertThat(first.league()).isEqualTo(second.league());
        assertThat(first.economy()).isEqualTo(second.economy());
        assertThat(first.transfers()).isEqualTo(second.transfers());
        assertThat(first.missedRounds()).isEqualTo(second.missedRounds());
    }

    @Test
    void aPlayerNotOnTheMarketIsNotExecuted() {
        Season season = standardSeason();
        PlayerId notListed = standardLeagueIdOf(BRAVO, 1);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> executor.execute(season, notListed, USER, TransferReason.USER_PURCHASE, true))
                .withMessageContaining("is not on the market")
                .withMessageContaining(String.valueOf(notListed.value()));
    }

    @Test
    void theSellerCannotBeTheBuyer() {
        Season season = standardSeason();
        PlayerId id = listedByBravo(season, 1);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> executor.execute(season, id, BRAVO, TransferReason.REINFORCEMENT, true))
                .withMessageContaining("buyer must differ from the seller");
    }

    @Test
    void anUnknownBuyerIsRefused() {
        Season season = standardSeason();
        PlayerId id = listedByBravo(season, 1);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> executor.execute(season, id, "Nobody", TransferReason.REINFORCEMENT, true))
                .withMessageContaining("unknown team: Nobody");
    }

    @Test
    void missingArgumentsAreRefused() {
        Season season = standardSeason();
        PlayerId id = listedByBravo(season, 1);

        assertThatNullPointerException()
                .isThrownBy(() -> executor.execute(null, id, USER, TransferReason.USER_PURCHASE, true))
                .withMessageContaining("season must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> executor.execute(season, id, null, TransferReason.USER_PURCHASE, true))
                .withMessageContaining("buyer team must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> executor.execute(season, id, USER, null, true))
                .withMessageContaining("transfer reason must not be null");
        assertThatNullPointerException().isThrownBy(() -> executor.termsOf(season, null))
                .withMessageContaining("player id must not be null");
    }

    private MarketChange changeOfThePurchaseOfAListedPlayer() {
        Season season = standardSeason();
        PlayerId id = listedByBravo(season, 1);
        return executor.execute(season, id, USER, TransferReason.USER_PURCHASE, true);
    }

    private static void recordUserNegotiationsAndMissedRounds(Season season, PlayerId sold, PlayerId kept) {
        AgreedRenewal agreed = new AgreedRenewal(700, 2);
        PlayerContract renewed = new PlayerContract(LOW_SALARY, 1, agreed);
        PlayerContract expiring = new PlayerContract(LOW_SALARY, 1);
        LeagueEconomy economy = season.economy();
        ContractBook contracts = economy.contracts().with(sold, renewed).with(kept, expiring);
        season.recordEconomy(economy.withContracts(contracts));
        TalksBook talks = TalksBook.EMPTY.with(sold, openTalks());
        AttachmentBook attachments = AttachmentBook.EMPTY
                .with(sold, new Attachment(50, 0))
                .with(kept, new Attachment(40, 0));
        season.recordNegotiations(new SeasonNegotiations(talks, attachments));
        season.recordMissedRounds(MissedRoundsLedger.of(Map.of(sold, 2, kept, 1)));
    }

    private static RenewalTalks openTalks() {
        List<TermPrice> terms = List.of(new TermPrice(1, 1020, 1104), new TermPrice(2, 940, 1008),
                new TermPrice(3, 1020, 1104));
        RenewalPrices prices = new RenewalPrices(2, List.of(), terms);
        return new RenewalTalks(NegotiationPhase.OPEN, prices, RenewalTalks.FULL_GAP_PERMILLE, 3, 3, 0, 0, 2);
    }

    private static Season seasonWithPodiumOf(PlayerId id, String club, String playerName) {
        League league = MarketSeasons.standardLeague();
        return seasonWithPodiumOf(league, id, club, playerName);
    }

    private static Season seasonWithPodiumOf(League league, PlayerId id, String club, String playerName) {
        Season season = MarketSeasons.season(league, MID_SEASON_ROUNDS, RICH, SECOND_SEASON);
        PlayerKey key = new PlayerKey(club, playerName);
        ScorerRow winner = new ScorerRow(1, id, key, 5, 900, 10);
        GroupPodium podium = new GroupPodium("A", 1, List.of(winner), List.of());
        SeasonRecord record = new SeasonRecord(1, RatingLedger.EMPTY, Optional.empty(),
                new SeasonPodiums(List.of(podium)));
        season.recordHistory(SeasonHistory.of(List.of(record)));
        return season;
    }

    private static Season secondSeasonWithoutHistory() {
        League league = MarketSeasons.standardLeague();
        return MarketSeasons.season(league, MID_SEASON_ROUNDS, RICH, SECOND_SEASON);
    }

    private static void withSalary(Season season, PlayerId id, int salary) {
        LeagueEconomy economy = season.economy();
        PlayerContract contract = new PlayerContract(salary, 2);
        LeagueEconomy updated = economy.withContracts(economy.contracts().with(id, contract));
        season.recordEconomy(updated);
    }

    private static PlayerId standardLeagueIdOf(String team, int defenderNumber) {
        League league = MarketSeasons.standardLeague();
        return league.idOf(team, MarketSeasons.nameOf(team, Role.DEFENDER, defenderNumber));
    }

    private static Season standardSeason() {
        League league = MarketSeasons.standardLeague();
        return MarketSeasons.season(league, MID_SEASON_ROUNDS, RICH);
    }

    private static PlayerId listedByBravo(Season season, int defenderNumber) {
        String name = MarketSeasons.nameOf(BRAVO, Role.DEFENDER, defenderNumber);
        PlayerId id = season.league().idOf(BRAVO, name);
        MarketSeasons.list(season, id, BRAVO, 100);
        return id;
    }

    private static Player freeAgentPlayer(String name) {
        return MarketSeasons.playerOf(name, Role.MIDFIELDER, MarketSeasons.VETERAN_AGE);
    }
}

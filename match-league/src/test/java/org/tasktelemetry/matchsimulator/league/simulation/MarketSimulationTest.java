package org.tasktelemetry.matchsimulator.league.simulation;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.MovementCause;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.RenewalDemandCalculator;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.SquadGenerator;
import org.tasktelemetry.matchsimulator.league.generation.TierBand;
import org.tasktelemetry.matchsimulator.league.management.ApprovalChange;
import org.tasktelemetry.matchsimulator.league.management.ApprovalReason;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.market.MarketChange;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.market.SaleListing;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.market.TransferExecutor;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.market.TransferPriceRule;
import org.tasktelemetry.matchsimulator.league.market.TransferReason;
import org.tasktelemetry.matchsimulator.league.market.computer.ComputerMarketProfile;
import org.tasktelemetry.matchsimulator.league.market.computer.MarketTurnSchedule;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.presentation.StarScaleDeriver;
import org.tasktelemetry.matchsimulator.league.save.SeasonReader;
import org.tasktelemetry.matchsimulator.league.save.SeasonWriter;
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter;

class MarketSimulationTest {

    private static final long LEAGUE_SEED = 77L;
    private static final int FIRST_ROUND = 1;
    private static final int THIRD_ROUND = 3;
    private static final int FOURTH_ROUND = 4;
    private static final int FIFTH_ROUND = 5;
    private static final int SIXTH_ROUND = 6;
    private static final int SEVENTH_ROUND = 7;
    private static final int TWELFTH_ROUND = 12;
    private static final int TEAMS_PER_BAND = 3;
    private static final int TEAMS_PER_BAND_FOR_TWO_LOTS = 5;
    private static final int SERIES_IN_THE_LEAGUE = 2;
    private static final int ROUND_BEFORE_THE_LAST = 9;
    private static final int LAST_ROUND = 10;
    private static final int RICH_BALANCE = 10_000_000;
    private static final int RED_BALANCE = -10_000_000;
    private static final int BARGAIN_PERCENT = 60;
    private static final int NEW_LISTING_ROUNDS = 0;
    private static final int DEFENDERS_TAKEN = 3;
    private static final int MIDFIELDERS_TAKEN = 1;
    private static final int SINGLE_PLAYER = 1;
    private static final int STARTING_ROSTER_SIZE = SquadGenerator.ROSTER_SIZE;
    private static final int ROSTER_MINIMUM = 18;
    private static final int ROSTER_BELOW_THE_MINIMUM = 17;

    private final LeagueSimulator simulator = LeagueSimulator.standard();
    private final FirstSeasonStarter starter = FirstSeasonStarter.standard();
    private final TransferExecutor executor = standardExecutor();
    private final MarketTurnSchedule schedule = standardSchedule();

    @Test
    void aClubWithAHoleBuysTheUserPlayerListedAtSixtyPercentWithoutWaitingForItsTurn() {
        Season season = starter.start(leagueWithUser());
        String userTeam = season.league().userTeamName();
        String buyer = computerClubWithoutTurnAfter(season, FIRST_ROUND);
        makeEveryComputerClubPoor(season);
        PlayerId listed = takeFromTheClub(season, buyer, Role.DEFENDER, SINGLE_PLAYER).getFirst();
        forceBalance(season, buyer, RICH_BALANCE);
        listForSaleByTheUser(season, listed, BARGAIN_PERCENT);

        simulator.simulateRound(season);

        List<Transfer> transfers = season.market().lastTransfers();
        assertThat(transfers).hasSize(1);
        Transfer sale = transfers.getFirst();
        assertThat(sale.id()).isEqualTo(listed);
        assertThat(sale.sellerTeam()).contains(userTeam);
        assertThat(sale.buyerTeam()).isEqualTo(buyer);
        assertThat(sale.reason()).isEqualTo(TransferReason.OUT_OF_TURN_BARGAIN);
        assertThat(season.league().teamNameOf(listed)).contains(buyer);
        assertThat(season.market().contains(listed)).isFalse();
    }

    @Test
    void theSaleOfAUserPlayerShowsInTheUserAccountAndInTheLastTransfers() {
        Season season = starter.start(leagueWithUser());
        String userTeam = season.league().userTeamName();
        String buyer = computerClubWithoutTurnAfter(season, FIRST_ROUND);
        makeEveryComputerClubPoor(season);
        PlayerId listed = takeFromTheClub(season, buyer, Role.DEFENDER, SINGLE_PLAYER).getFirst();
        forceBalance(season, buyer, RICH_BALANCE);
        listForSaleByTheUser(season, listed, BARGAIN_PERCENT);

        simulator.simulateRound(season);

        List<MovementCause> causes = causesOfTheAccount(season, userTeam);
        assertThat(causes).contains(MovementCause.TRANSFER_SALE);
        assertThat(season.market().lastTransfers()).extracting(Transfer::id).containsExactly(listed);
    }

    @Test
    void theApprovalReadsTheBalanceAfterTheSaleOfAUserPlayerOnTheFifthClosure() {
        Season season = starter.start(leagueWithUser());
        String userTeam = season.league().userTeamName();
        makeEveryComputerClubPoor(season);
        playRoundsUntil(season, FOURTH_ROUND);
        String buyer = computerClubWithoutTurnAfter(season, FIFTH_ROUND);
        PlayerId listed = takeFromTheClub(season, buyer, Role.DEFENDER, SINGLE_PLAYER).getFirst();
        forceBalance(season, buyer, RICH_BALANCE);
        forceBalance(season, userTeam, RED_BALANCE);
        listForSaleByTheUser(season, listed, BARGAIN_PERCENT);

        simulator.simulateRound(season);

        ClubAccount account = season.economy().account(userTeam);
        List<MovementCause> causes = causesOfTheAccount(season, userTeam);
        ApprovalChange financesChange = latestNegativeFinancesChange(season.managementApproval());
        assertThat(causes).contains(MovementCause.TRANSFER_SALE);
        assertThat(financesChange.arguments().get(0)).isEqualTo(String.valueOf(account.balanceThousands()));
    }

    @Test
    void aClubWithAHoleRefillsItAtItsTurnAndNobodyElseTradesOnTheOtherClosures() {
        Season season = starter.start(leagueWithUser());
        String club = schedule.computerClubsOf(season).getFirst();
        int turnRound = firstRoundInTurn(season, club, THIRD_ROUND);
        makeEveryComputerClubPoor(season);
        takeFromTheClub(season, club, Role.DEFENDER, SINGLE_PLAYER);
        forceBalance(season, club, RICH_BALANCE);

        List<List<Transfer>> closures = playRoundsUntil(season, THIRD_ROUND);

        for (int round = FIRST_ROUND; round <= THIRD_ROUND; round++) {
            List<Transfer> transfers = closures.get(round - 1);
            if (round != turnRound) {
                assertThat(transfers).as("round " + round).isEmpty();
            }
        }
        List<Transfer> atTheTurn = closures.get(turnRound - 1);
        assertThat(atTheTurn).hasSize(1);
        Transfer purchase = atTheTurn.getFirst();
        assertThat(purchase.buyerTeam()).isEqualTo(club);
        assertThat(purchase.sellerTeam()).isEmpty();
        assertThat(purchase.reason()).isIn(TransferReason.REINFORCEMENT, TransferReason.BARGAIN);
        assertThat(rosterSizeOf(season, club)).isEqualTo(STARTING_ROSTER_SIZE);
    }

    @Test
    void aClubBelowTheMinimumBuysOnTheNextClosureOutOfTurnAndPlaysTheRoundInTheMeantime() {
        Season season = starter.start(leagueWithUser());
        String club = computerClubWithoutTurnAfter(season, FIRST_ROUND);
        makeEveryComputerClubPoor(season);
        takeClubBelowTheMinimum(season, club);
        forceBalance(season, club, RICH_BALANCE);
        assertThat(rosterSizeOf(season, club)).isEqualTo(ROSTER_BELOW_THE_MINIMUM);

        simulator.simulateRound(season);

        assertThat(hasPlayedTheClosedRound(season, club)).isTrue();
        List<Transfer> transfers = season.market().lastTransfers();
        assertThat(transfers).hasSize(1);
        Transfer purchase = transfers.getFirst();
        assertThat(purchase.buyerTeam()).isEqualTo(club);
        assertThat(purchase.reason()).isEqualTo(TransferReason.ROSTER_MINIMUM);
        assertThat(rosterSizeOf(season, club)).isEqualTo(ROSTER_MINIMUM);
    }

    @Test
    void aClubBelowTheMinimumThatCannotPayTriesAgainOnTheClosureAfter() {
        Season season = starter.start(leagueWithUser());
        String club = computerClubWithoutTurnAfter(season, FIRST_ROUND);
        makeEveryComputerClubPoor(season);
        takeClubBelowTheMinimum(season, club);

        simulator.simulateRound(season);

        assertThat(season.market().lastTransfers()).isEmpty();
        assertThat(rosterSizeOf(season, club)).isEqualTo(ROSTER_BELOW_THE_MINIMUM);
        forceBalance(season, club, RICH_BALANCE);

        simulator.simulateRound(season);

        List<Transfer> transfers = season.market().lastTransfers();
        assertThat(transfers).hasSize(1);
        assertThat(transfers.getFirst().buyerTeam()).isEqualTo(club);
        assertThat(transfers.getFirst().reason()).isEqualTo(TransferReason.ROSTER_MINIMUM);
        assertThat(rosterSizeOf(season, club)).isEqualTo(ROSTER_MINIMUM);
    }

    @Test
    void afterTheLastRoundNobodyTradesAndTheListingsStayStill() {
        Season season = starter.start(leagueWithUser());
        String userTeam = season.league().userTeamName();
        makeEveryComputerClubPoor(season);
        playRoundsUntil(season, ROUND_BEFORE_THE_LAST);
        String wouldBuy = computerClubWithoutTurnAfter(season, LAST_ROUND);
        PlayerId listed = takeFromTheClub(season, wouldBuy, Role.DEFENDER, SINGLE_PLAYER).getFirst();
        forceBalance(season, wouldBuy, RICH_BALANCE);
        listForSaleByTheUser(season, listed, BARGAIN_PERCENT);

        simulator.simulateRound(season);

        assertThat(season.isOver()).isTrue();
        assertThat(season.market().lastTransfers()).isEmpty();
        assertThat(season.league().teamNameOf(listed)).contains(userTeam);
        Optional<SaleListing> listing = season.market().listingOf(listed);
        assertThat(listing).isPresent();
        assertThat(listing.get().listedRounds()).isEqualTo(NEW_LISTING_ROUNDS);
    }

    @Test
    void theStarterWithoutTheMarketLeavesEveryRosterAndTheUserAccountUntouched() {
        League league = leagueWithUser();
        Season season = FirstSeasonStarter.standardWithoutMarket().start(league);
        String userTeam = league.userTeamName();

        simulator.simulateSeason(season);

        assertThat(season.market().isOpen()).isFalse();
        assertThat(season.market().lastTransfers()).isEmpty();
        assertThat(season.league()).isEqualTo(league);
        assertThat(causesOfTheAccount(season, userTeam)).doesNotContain(MovementCause.TRANSFER_PURCHASE,
                MovementCause.TRANSFER_SALE, MovementCause.TRANSFER_SALARY,
                MovementCause.TRANSFER_PURCHASE_FREE_AGENT);
    }

    @Test
    void aSeasonWithoutTheEconomyHasNoMarketAndKeepsEveryRoster() {
        League league = leagueWithUser();
        Season season = Season.started(league);

        simulator.simulateSeason(season);

        assertThat(season.economy().isOpen()).isFalse();
        assertThat(season.market().isOpen()).isFalse();
        assertThat(season.league()).isEqualTo(league);
    }

    @Test
    void theUserTeamNeverBuysByItselfDuringAWholeSeason() {
        Season season = starter.start(leagueWithUser());
        String userTeam = season.league().userTeamName();

        List<List<Transfer>> closures = playRoundsUntil(season, LAST_ROUND);

        List<String> buyers = closures.stream()
                .flatMap(List::stream)
                .map(Transfer::buyerTeam)
                .toList();
        assertThat(buyers).doesNotContain(userTeam);
        assertThat(closures.getLast()).isEmpty();
    }

    @Test
    void theSameSeedGivesTheSameTransfersAndTheSameAccounts() {
        Season first = starter.start(leagueWithUser());
        Season second = starter.start(leagueWithUser());

        List<List<Transfer>> firstClosures = playRoundsUntil(first, LAST_ROUND);
        List<List<Transfer>> secondClosures = playRoundsUntil(second, LAST_ROUND);

        assertThat(secondClosures).isEqualTo(firstClosures);
        assertThat(second.economy()).isEqualTo(first.economy());
    }

    @Test
    void theClosureOfTheSixthRoundAddsTheLotToTheMarketAndNoPlayerOfTheLotTradesInThatClosure() {
        Season season = starter.start(leagueWithRoomForTwoLots());
        playRoundsUntil(season, FIFTH_ROUND);
        int firstLotId = season.league().nextPlayerId();

        List<List<Transfer>> closures = playRoundsUntil(season, SIXTH_ROUND);

        int lotSize = SERIES_IN_THE_LEAGUE * MarketProfile.defaults().lot().playersPerSeries();
        assertThat(season.league().nextPlayerId()).isEqualTo(firstLotId + lotSize);
        List<PlayerId> lotIds = IntStream.range(firstLotId, firstLotId + lotSize)
                .mapToObj(PlayerId::of)
                .toList();
        assertThat(lotIds).allSatisfy(id -> assertThat(season.market().freeAgentOf(id)).isPresent());
        List<PlayerId> tradedIds = closures.getFirst().stream()
                .map(Transfer::id)
                .toList();
        assertThat(tradedIds).doesNotContainAnyElementsOf(lotIds);
    }

    @Test
    void aSeasonSavedAndReadBackInTheMiddleGetsTheSameLotsAsTheOneNeverSaved() {
        Season uninterrupted = starter.start(leagueWithRoomForTwoLots());
        Season interrupted = starter.start(leagueWithRoomForTwoLots());
        playRoundsUntil(uninterrupted, SEVENTH_ROUND);
        playRoundsUntil(interrupted, SEVENTH_ROUND);
        Season reopened = savedAndReadBack(interrupted);

        playRoundsUntil(uninterrupted, TWELFTH_ROUND);
        playRoundsUntil(reopened, TWELFTH_ROUND);

        assertThat(reopened.market().freeAgents()).isEqualTo(uninterrupted.market().freeAgents());
        assertThat(reopened.league().nextPlayerId()).isEqualTo(uninterrupted.league().nextPlayerId());
    }

    private Season savedAndReadBack(Season season) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        new SeasonWriter().write(season, output);
        ByteArrayInputStream input = new ByteArrayInputStream(output.toByteArray());
        return new SeasonReader().read(input);
    }

    private List<List<Transfer>> playRoundsUntil(Season season, int closedRounds) {
        List<List<Transfer>> closures = new ArrayList<>();
        while (season.closedRoundCount() < closedRounds) {
            simulator.simulateRound(season);
            List<Transfer> transfers = season.market().lastTransfers();
            closures.add(transfers);
        }
        return closures;
    }

    private String computerClubWithoutTurnAfter(Season season, int closedRound) {
        List<String> inTurn = schedule.movesAfter(season, closedRound);
        return schedule.computerClubsOf(season).stream()
                .filter(club -> !inTurn.contains(club))
                .findFirst()
                .orElseThrow();
    }

    private int firstRoundInTurn(Season season, String club, int lastRound) {
        return IntStream.rangeClosed(FIRST_ROUND, lastRound)
                .filter(round -> schedule.movesAfter(season, round).contains(club))
                .findFirst()
                .orElseThrow();
    }

    private void makeEveryComputerClubPoor(Season season) {
        for (String club : schedule.computerClubsOf(season)) {
            forceBalance(season, club, RED_BALANCE);
        }
    }

    private void forceBalance(Season season, String team, int balanceThousands) {
        LeagueEconomy economy = season.economy();
        ClubAccount opened = economy.account(team);
        List<FinancialMovement> noMovements = List.of();
        ClubAccount forced = new ClubAccount(opened.size(), balanceThousands, noMovements);
        LeagueEconomy withForcedBalance = economy.withAccount(team, forced);
        season.recordEconomy(withForcedBalance);
    }

    private void takeClubBelowTheMinimum(Season season, String club) {
        takeFromTheClub(season, club, Role.DEFENDER, DEFENDERS_TAKEN);
        takeFromTheClub(season, club, Role.MIDFIELDER, MIDFIELDERS_TAKEN);
    }

    private List<PlayerId> takeFromTheClub(Season season, String club, Role role, int count) {
        String userTeam = season.league().userTeamName();
        List<PlayerId> taken = takeablePlayersOf(season, club, role, count);
        for (PlayerId id : taken) {
            listForSale(season, id, club, SaleListing.MAXIMUM_PERCENT);
            MarketChange change = executor.execute(season, id, userTeam, TransferReason.USER_PURCHASE, false);
            season.recordMarketChange(change);
        }
        return taken;
    }

    private List<PlayerId> takeablePlayersOf(Season season, String club, Role role, int count) {
        String userTeam = season.league().userTeamName();
        List<String> userNames = namesOf(season.league().teamNamed(userTeam));
        LeagueTeam source = season.league().teamNamed(club);
        List<Player> players = source.squad().players();
        List<PlayerId> takeable = new ArrayList<>();
        for (int position = 0; position < players.size(); position++) {
            Player player = players.get(position);
            boolean wanted = player.role() == role && !userNames.contains(player.name());
            if (wanted) {
                takeable.add(source.playerIds().get(position));
            }
        }
        return takeable.subList(0, count);
    }

    private List<String> namesOf(LeagueTeam team) {
        return team.squad().players().stream()
                .map(Player::name)
                .toList();
    }

    private void listForSaleByTheUser(Season season, PlayerId id, int percent) {
        String userTeam = season.league().userTeamName();
        listForSale(season, id, userTeam, percent);
    }

    private void listForSale(Season season, PlayerId id, String seller, int percent) {
        SaleListing listing = new SaleListing(id, seller, percent, NEW_LISTING_ROUNDS);
        TransferMarket withoutListing = season.market().withoutListing(id);
        TransferMarket withListing = withoutListing.withListing(listing);
        season.recordMarket(withListing);
    }

    private int rosterSizeOf(Season season, String club) {
        LeagueTeam team = season.league().teamNamed(club);
        return team.squad().players().size();
    }

    private boolean hasPlayedTheClosedRound(Season season, String club) {
        List<MatchResult> results = season.closedResults().getLast();
        return results.stream()
                .anyMatch(result -> result.home().equals(club) || result.away().equals(club));
    }

    private List<MovementCause> causesOfTheAccount(Season season, String team) {
        ClubAccount account = season.economy().account(team);
        return account.movements().stream()
                .map(FinancialMovement::cause)
                .toList();
    }

    private ApprovalChange latestNegativeFinancesChange(ManagementApproval approval) {
        List<ApprovalChange> older = approval.recentChanges();
        List<ApprovalChange> newest = approval.lastClosingChanges();
        List<ApprovalChange> all = Stream.concat(older.stream(), newest.stream())
                .filter(change -> change.reason() == ApprovalReason.FINANCES_NEGATIVE)
                .toList();
        return all.getLast();
    }

    private static MarketTurnSchedule standardSchedule() {
        ComputerMarketProfile computerProfile = MarketProfile.defaults().computer();
        return MarketTurnSchedule.of(computerProfile);
    }

    private static TransferExecutor standardExecutor() {
        EconomyProfile economyProfile = EconomyProfile.defaults();
        MarketProfile marketProfile = MarketProfile.defaults();
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        StarScale scale = StarScaleDeriver.standard().derive(leagueProfile);
        PlayerValuer valuer = PlayerValuer.of(economyProfile.value(), scale);
        RenewalDemandCalculator demandCalculator = RenewalDemandCalculator.of(economyProfile.demand(), valuer);
        TransferPriceRule priceRule = TransferPriceRule.of(marketProfile.price(), valuer);
        return TransferExecutor.of(economyProfile, demandCalculator, priceRule);
    }

    private static League leagueWithUser() {
        League league = leagueWithoutUser();
        String firstTeam = league.groups().get(0).teams().get(0).name();
        return league.withUserTeam(firstTeam);
    }

    private static League leagueWithoutUser() {
        return leagueOfDivisionsWith(TEAMS_PER_BAND);
    }

    private static League leagueWithRoomForTwoLots() {
        return leagueOfDivisionsWith(TEAMS_PER_BAND_FOR_TWO_LOTS);
    }

    private static League leagueOfDivisionsWith(int teamsPerBand) {
        TierBand medium = new TierBand(TeamTier.MEDIUM, teamsPerBand, 62, 70);
        TierBand weak = new TierBand(TeamTier.WEAK, teamsPerBand, 55, 61);
        DivisionProfile upper = new DivisionProfile("A", 1, List.of(medium, weak), 0);
        DivisionProfile lower = DivisionProfile.lowerThan(upper, "B", -10);
        AgeProfile ageProfile = AgeProfile.defaults();
        LeagueProfile profile = new LeagueProfile(List.of(upper, lower), 3, 40, 70, ageProfile);
        return LeagueFactory.standard().create(profile, LEAGUE_SEED);
    }
}

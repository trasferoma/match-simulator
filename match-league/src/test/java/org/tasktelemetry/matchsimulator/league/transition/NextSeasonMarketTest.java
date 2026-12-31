package org.tasktelemetry.matchsimulator.league.transition;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.MovementCause;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.evolution.PlayerEvolution;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolution;
import org.tasktelemetry.matchsimulator.league.evolution.SeasonEvolution;
import org.tasktelemetry.matchsimulator.league.market.FreeAgent;
import org.tasktelemetry.matchsimulator.league.market.MarketChange;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.market.SaleListing;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.roster.RosterLimitRule;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;

class NextSeasonMarketTest {

    private static final int SEASONS = 3;
    private static final int EXPIRING_SALARY = 300;
    private static final int EXPIRING_YEARS = 1;
    private static final int YOUNG_ENOUGH_NOT_TO_RETIRE = 30;
    private static final int CERTAIN_TO_RETIRE_AGE = 40;

    private final LeagueSimulator simulator = LeagueSimulator.standard();
    private final NextSeasonStarter starter = NextSeasonStarter.standard();
    private final RosterLimitRule rosterRule = RosterLimitRule.of(MarketProfile.defaults().roster());

    @Test
    void threeSeasonsKeepTheMarketOpenEveryRosterWithinTheMinimumAndEveryPlayerWithAContract() {
        Season season = marketSeason();

        for (int index = 0; index < SEASONS; index++) {
            simulator.simulateSeason(season);
            Season next = starter.startNextSeason(season);

            assertThat(next.market().isOpen()).isTrue();
            assertNoRosterBelowTheMinimum(next);
            assertEveryRosterPlayerHasAContract(next);
            assertTheMarketIsOutsideTheRostersAndBelowTheCounter(next);
            season = next;
        }
    }

    @Test
    void thePlayerIdsAreNeverReusedFromOneSeasonToTheNext() {
        Season season = marketSeason();

        for (int index = 0; index < SEASONS; index++) {
            simulator.simulateSeason(season);
            Season next = starter.startNextSeason(season);

            Set<PlayerId> before = idsInPlay(season);
            int counterBefore = season.league().nextPlayerId();
            for (PlayerId id : idsInPlay(next)) {
                if (!before.contains(id)) {
                    assertThat(id.value()).isGreaterThanOrEqualTo(counterBefore);
                }
            }
            assertThat(next.league().nextPlayerId()).isGreaterThan(counterBefore);
            season = next;
        }
    }

    @Test
    void aPlayerOfTheUserWhoseContractExpiresWithoutRenewalLeavesTheRosterAndIsListedAsReleased() {
        Season season = marketSeason();
        League league = season.league();
        String userTeam = league.userTeamName();
        Player expiring = aYoungOutfieldPlayerOf(league.teamNamed(userTeam));
        PlayerId expiringId = league.idOf(userTeam, expiring.name());
        recordAnExpiringContract(season, expiringId);
        simulator.simulateSeason(season);

        SeasonEvolution evolution = starter.startNextSeasonWithEvolution(season);

        Season next = evolution.season();
        Optional<String> holder = next.league().teamNameOf(expiringId);
        boolean onTheMarket = next.market().freeAgentOf(expiringId).isPresent();
        boolean boughtByAComputerClub = holder.isPresent() && !holder.get().equals(userTeam);
        assertThat(onTheMarket || boughtByAComputerClub).isTrue();
        List<Player> released = evolution.userRoster().orElseThrow().released();
        assertThat(released).extracting(Player::name).contains(expiring.name());
        assertThat(next.league().teamNamed(userTeam).squad().players()).extracting(Player::name)
                .doesNotContain(expiring.name());
    }

    @Test
    void theEvolutionOfTheUserRosterIsAlreadyTheFinalRosterWithoutTheSoldPlayers() {
        Season season = marketSeason();
        simulator.simulateSeason(season);
        listEveryOutfielderOfTheUserAtTheLowestPrice(season);
        String userTeam = season.league().userTeamName();

        SeasonEvolution evolution = starter.startNextSeasonWithEvolution(season);

        RosterEvolution userRoster = evolution.userRoster().orElseThrow();
        Squad finalSquad = evolution.season().league().teamNamed(userTeam).squad();
        List<String> finalNames = namesOf(finalSquad.players());
        List<String> soldNames = evolution.userSales().stream()
                .map(Transfer::playerName)
                .toList();
        assertThat(soldNames).isNotEmpty();
        assertThat(userRoster.squad()).isEqualTo(finalSquad);
        assertThat(evolvedNamesOf(userRoster)).doesNotContainAnyElementsOf(soldNames);
        assertThat(finalNames).containsAll(evolvedNamesOf(userRoster));
        assertThat(finalNames).containsAll(namesOf(userRoster.arrived()));
        assertThat(evolution.userSales()).allSatisfy(sale -> assertThat(sale.sellerTeam()).contains(userTeam));
    }

    @Test
    void theSalariesAreTheLastMovementOfTheUserAndTheBalanceIsTheOneOfThatMovement() {
        Season season = marketSeason();
        simulator.simulateSeason(season);

        Season next = starter.startNextSeason(season);

        String userTeam = next.league().userTeamName();
        ClubAccount account = next.economy().account(userTeam);
        List<FinancialMovement> movements = account.movements();
        List<MovementCause> causes = movements.stream()
                .map(FinancialMovement::cause)
                .filter(cause -> cause != MovementCause.OWNER_WITHHOLDING)
                .toList();
        assertThat(causes).endsWith(MovementCause.SALARIES);
        assertThat(movements.getLast().balanceAfterThousands()).isEqualTo(account.balanceThousands());
    }

    @Test
    void aLeagueStartedWithoutTheMarketIsPassedOnWithoutTheMarket() {
        Season season = FirstSeasonStarter.standardWithoutMarket().start(FinishedSeasons.generatedTwoSeriesLeagueWithUser());
        simulator.simulateSeason(season);

        Season next = starter.startNextSeason(season);

        assertThat(next.market().isOpen()).isFalse();
        assertThat(next.economy().isOpen()).isTrue();
    }

    @Test
    void theSameSeedGivesTheSameLeagueEconomyAndMarketOverTwoSeasons() {
        Season first = playTwoSeasons();
        Season second = playTwoSeasons();

        assertThat(second.league()).isEqualTo(first.league());
        assertThat(second.economy()).isEqualTo(first.economy());
        assertThat(second.market().freeAgents()).isEqualTo(first.market().freeAgents());
        assertThat(second.market().listings()).isEqualTo(first.market().listings());
    }

    @Test
    void aClubThatBuysInTheOpeningRoundPaysTheSalariesOfTheYearOnlyOnce() {
        Season season = marketSeason();
        boolean someoneBought = false;

        for (int index = 0; index < SEASONS; index++) {
            simulator.simulateSeason(season);
            Season next = starter.startNextSeason(season);

            assertEveryBalanceIsTheOneOfTheFinishedSeasonPlusTheMovementsOfTheChange(season, next);
            someoneBought = someoneBought || !next.market().lastTransfers().isEmpty();
            season = next;
        }

        assertThat(someoneBought).isTrue();
    }

    @Test
    void theYoungstersJoinOnlyTheRostersBelowTheMinimumAndTheOnesOfTheUserAreAmongTheArrived() {
        Season season = marketSeason();
        boolean someoneGotYoungsters = false;

        for (int index = 0; index < SEASONS; index++) {
            simulator.simulateSeason(season);
            if (index == 0) {
                listEveryOutfielderOfTheUserAtTheLowestPrice(season);
            }
            SeasonEvolution evolution = starter.startNextSeasonWithEvolution(season);

            Season next = evolution.season();
            assertYoungstersOnlyWhereTheRosterWasBelowTheMinimum(season, evolution);
            assertTheYoungstersOfTheUserAreAmongTheArrived(season, evolution);
            someoneGotYoungsters = someoneGotYoungsters || anyTeamGotFillersWithoutBuying(season, evolution);
            season = next;
        }

        assertThat(someoneGotYoungsters).isTrue();
    }

    @Test
    void aListedPlayerOfAComputerClubWhoRetiresLeavesAMarketTheSeasonAccepts() {
        Season season = marketSeason();
        simulator.simulateSeason(season);
        League league = season.league();
        LeagueTeam club = aComputerClubOf(league);
        Player retiring = anOutfieldPlayerOf(club);
        PlayerId retiringId = club.idOf(retiring.name());
        recordTheListedPlayerAsCertainToRetire(season, club, retiring, retiringId);

        Season next = starter.startNextSeason(season);

        assertThat(next.league().teamNameOf(retiringId)).isEmpty();
        assertThat(next.market().freeAgentOf(retiringId)).isEmpty();
        assertThat(next.market().listingOf(retiringId)).isEmpty();
        assertEveryListingIsOfAPlayerInTheRosterOfTheSeller(next);
    }

    private void assertEveryBalanceIsTheOneOfTheFinishedSeasonPlusTheMovementsOfTheChange(Season finished,
            Season next) {
        EconomyProfile profile = EconomyProfile.defaults();
        List<String> divisions = divisionsOf(next.league());
        List<Transfer> transfers = next.market().lastTransfers();
        for (LeagueGroup group : next.league().groups()) {
            int seriesRank = divisions.indexOf(group.division()) + 1;
            for (LeagueTeam team : group.teams()) {
                if (hasSold(team.name(), transfers)) {
                    continue;
                }
                ClubAccount before = finished.economy().account(team.name());
                int seriesIncome = profile.clubs().seriesIncomeOf(seriesRank, before.size());
                int payroll = next.economy().contracts().payrollOf(team.playerIds());
                int transferNet = transferNetOf(team.name(), transfers);
                int cashAfterTheShare = before.balanceThousands() + seriesIncome;
                if (!team.name().equals(next.league().userTeamName())) {
                    Set<PlayerId> arrivals = arrivalsOf(team, finished, transfers);
                    int payrollBeforeTheMarket = payroll - next.economy().contracts().payrollOf(arrivals);
                    int mostBeforeTheMarket = payrollBeforeTheMarket
                            + cashCapOf(payrollBeforeTheMarket, seriesIncome);
                    cashAfterTheShare = Math.min(cashAfterTheShare, mostBeforeTheMarket);
                }
                int cashCap = cashCapOf(payroll, seriesIncome);
                int expected = Math.min(cashAfterTheShare + transferNet - payroll, cashCap);
                int actual = next.economy().account(team.name()).balanceThousands();
                assertThat(actual).as(team.name()).isEqualTo(expected);
            }
        }
    }

    private int cashCapOf(int payroll, int seriesIncome) {
        return Math.max(payroll * 25 / 100, seriesIncome - payroll);
    }

    private List<String> divisionsOf(League league) {
        return league.groups().stream()
                .map(LeagueGroup::division)
                .distinct()
                .toList();
    }

    private boolean hasSold(String teamName, List<Transfer> transfers) {
        return transfers.stream()
                .anyMatch(transfer -> transfer.sellerTeam().filter(teamName::equals).isPresent());
    }

    private Set<PlayerId> arrivalsOf(LeagueTeam team, Season finished, List<Transfer> transfers) {
        Set<PlayerId> arrivals = new LinkedHashSet<>(team.playerIds());
        arrivals.removeAll(finished.league().teamNamed(team.name()).playerIds());
        transfers.stream()
                .filter(transfer -> transfer.buyerTeam().equals(team.name()))
                .forEach(transfer -> arrivals.add(transfer.id()));
        return arrivals;
    }

    private int transferNetOf(String teamName, List<Transfer> transfers) {
        int net = 0;
        for (Transfer transfer : transfers) {
            if (transfer.buyerTeam().equals(teamName)) {
                net -= transfer.priceThousands();
            }
            if (transfer.sellerTeam().filter(teamName::equals).isPresent()) {
                net += transfer.priceThousands();
            }
        }
        return net;
    }

    private void assertYoungstersOnlyWhereTheRosterWasBelowTheMinimum(Season finished, SeasonEvolution evolution) {
        Season next = evolution.season();
        for (LeagueGroup group : next.league().groups()) {
            for (LeagueTeam team : group.teams()) {
                List<Player> newcomers = fillersOf(team, finished, evolution);
                List<Player> before = playersWithout(team, newcomers);
                if (!newcomers.isEmpty() && hasAGoalkeeper(before)) {
                    Squad withoutNewcomers = new Squad(team.name(), team.squad().coach(), before);
                    assertThat(rosterRule.isBelowMinimum(withoutNewcomers)).as(team.name()).isTrue();
                }
            }
        }
    }

    private void assertTheYoungstersOfTheUserAreAmongTheArrived(Season finished, SeasonEvolution evolution) {
        Season next = evolution.season();
        String userTeam = next.league().userTeamName();
        LeagueTeam team = next.league().teamNamed(userTeam);
        List<Player> newcomers = newcomersWithoutBuyingOf(team, finished, next);
        List<String> arrivedNames = namesOf(evolution.userRoster().orElseThrow().arrived());
        assertThat(arrivedNames).containsAll(namesOf(newcomers));
    }

    private boolean anyTeamGotFillersWithoutBuying(Season finished, SeasonEvolution evolution) {
        for (LeagueGroup group : evolution.season().league().groups()) {
            for (LeagueTeam team : group.teams()) {
                if (!fillersOf(team, finished, evolution).isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    private List<Player> fillersOf(LeagueTeam team, Season finished, SeasonEvolution evolution) {
        List<Player> academyYoungsters = evolution.academyIntakes().playersOf(team.name());
        return newcomersWithoutBuyingOf(team, finished, evolution.season()).stream()
                .filter(player -> !academyYoungsters.contains(player))
                .toList();
    }

    private List<Player> newcomersWithoutBuyingOf(LeagueTeam team, Season finished, Season next) {
        List<String> previousNames = namesOf(finished.league().teamNamed(team.name()).squad().players());
        List<String> boughtNames = next.market().lastTransfers().stream()
                .filter(transfer -> transfer.buyerTeam().equals(team.name()))
                .map(Transfer::playerName)
                .toList();
        return team.squad().players().stream()
                .filter(player -> !previousNames.contains(player.name()))
                .filter(player -> !boughtNames.contains(player.name()))
                .toList();
    }

    private List<Player> playersWithout(LeagueTeam team, List<Player> excluded) {
        return team.squad().players().stream()
                .filter(player -> !excluded.contains(player))
                .toList();
    }

    private boolean hasAGoalkeeper(List<Player> players) {
        return players.stream()
                .anyMatch(player -> player.role() == Role.GOALKEEPER);
    }

    private LeagueTeam aComputerClubOf(League league) {
        String userTeam = league.userTeamName();
        return league.groups().getFirst().teams().stream()
                .filter(team -> !team.name().equals(userTeam))
                .findFirst()
                .orElseThrow();
    }

    private Player anOutfieldPlayerOf(LeagueTeam team) {
        return team.squad().players().stream()
                .filter(player -> player.role() != Role.GOALKEEPER)
                .findFirst()
                .orElseThrow();
    }

    private void recordTheListedPlayerAsCertainToRetire(Season season, LeagueTeam club, Player player,
            PlayerId id) {
        Player old = new Player(player.name(), player.role(), CERTAIN_TO_RETIRE_AGE, player.attributes(),
                player.traits());
        List<Player> players = club.squad().players().stream()
                .map(member -> member.equals(player) ? old : member)
                .toList();
        Squad squad = new Squad(club.name(), club.squad().coach(), players);
        LeagueTeam aged = new LeagueTeam(squad, club.tier(), club.playerIds());
        League league = season.league().withTeam(aged);
        SaleListing listing = new SaleListing(id, club.name(), SaleListing.MAXIMUM_PERCENT, 0);
        TransferMarket market = season.market().withListing(listing);
        MarketChange change = new MarketChange(league, season.economy(), market, season.negotiations(),
                season.missedRounds(), List.of());
        season.recordMarketChange(change);
    }

    private void assertEveryListingIsOfAPlayerInTheRosterOfTheSeller(Season season) {
        for (SaleListing listing : season.market().listings()) {
            Optional<String> holder = season.league().teamNameOf(listing.id());
            assertThat(holder).contains(listing.sellerTeam());
        }
    }

    private Season playTwoSeasons() {
        Season season = marketSeason();
        for (int index = 0; index < 2; index++) {
            simulator.simulateSeason(season);
            season = starter.startNextSeason(season);
        }
        return season;
    }

    private Season marketSeason() {
        FirstSeasonStarter firstSeasonStarter = FirstSeasonStarter.standard();
        League league = FinishedSeasons.generatedTwoSeriesLeagueWithUser();
        return firstSeasonStarter.start(league);
    }

    private void listEveryOutfielderOfTheUserAtTheLowestPrice(Season season) {
        League league = season.league();
        String userTeam = league.userTeamName();
        TransferMarket market = season.market();
        LeagueTeam team = league.teamNamed(userTeam);
        for (int index = 0; index < team.playerIds().size(); index++) {
            if (team.squad().players().get(index).role() != Role.GOALKEEPER) {
                SaleListing listing = new SaleListing(team.playerIds().get(index), userTeam,
                        SaleListing.MINIMUM_PERCENT, 0);
                market = market.withListing(listing);
            }
        }
        season.recordMarket(market);
    }

    private Player aYoungOutfieldPlayerOf(LeagueTeam team) {
        return team.squad().players().stream()
                .filter(player -> player.age() < YOUNG_ENOUGH_NOT_TO_RETIRE)
                .filter(player -> player.role() != Role.GOALKEEPER)
                .findFirst()
                .orElseThrow();
    }

    private void recordAnExpiringContract(Season season, PlayerId id) {
        LeagueEconomy economy = season.economy();
        PlayerContract expiring = new PlayerContract(EXPIRING_SALARY, EXPIRING_YEARS);
        ContractBook book = economy.contracts().with(id, expiring);
        LeagueEconomy withTheExpiringContract = economy.withContracts(book);
        season.recordEconomy(withTheExpiringContract);
    }

    private void assertNoRosterBelowTheMinimum(Season season) {
        for (LeagueGroup group : season.league().groups()) {
            for (LeagueTeam team : group.teams()) {
                assertThat(rosterRule.isBelowMinimum(team.squad())).as(team.name()).isFalse();
            }
        }
    }

    private void assertEveryRosterPlayerHasAContract(Season season) {
        ContractBook contracts = season.economy().contracts();
        for (LeagueGroup group : season.league().groups()) {
            for (LeagueTeam team : group.teams()) {
                for (PlayerId id : team.playerIds()) {
                    assertThat(contracts.contractOf(id)).as(team.name()).isPresent();
                }
            }
        }
    }

    private void assertTheMarketIsOutsideTheRostersAndBelowTheCounter(Season season) {
        League league = season.league();
        for (FreeAgent freeAgent : season.market().freeAgents()) {
            assertThat(league.teamNameOf(freeAgent.id())).isEmpty();
            assertThat(freeAgent.id().value()).isLessThan(league.nextPlayerId());
        }
    }

    private Set<PlayerId> idsInPlay(Season season) {
        Set<PlayerId> ids = new LinkedHashSet<>();
        for (LeagueGroup group : season.league().groups()) {
            for (LeagueTeam team : group.teams()) {
                ids.addAll(team.playerIds());
            }
        }
        for (FreeAgent freeAgent : season.market().freeAgents()) {
            ids.add(freeAgent.id());
        }
        return ids;
    }

    private static List<String> evolvedNamesOf(RosterEvolution roster) {
        List<String> names = new ArrayList<>();
        for (PlayerEvolution evolved : roster.evolved()) {
            names.add(evolved.after().name());
        }
        return names;
    }

    private static List<String> namesOf(List<Player> players) {
        return players.stream()
                .map(Player::name)
                .toList();
    }
}

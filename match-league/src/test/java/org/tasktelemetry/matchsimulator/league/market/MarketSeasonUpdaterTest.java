package org.tasktelemetry.matchsimulator.league.market;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.InitialContractGenerator;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.PreferredTermRule;
import org.tasktelemetry.matchsimulator.league.evolution.EvolutionProfile;
import org.tasktelemetry.matchsimulator.league.evolution.PlayerEvolver;
import org.tasktelemetry.matchsimulator.league.evolution.RetirementRule;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.market.MarketSeasonUpdater.MarketUpdate;
import org.tasktelemetry.matchsimulator.league.market.MarketSeasonUpdater.ReleasedPlayer;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.presentation.StarScaleDeriver;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;

class MarketSeasonUpdaterTest {

    private static final long SEED = 4711L;
    private static final int REFERENCE_SALARY = 400;
    private static final int LAST_SALARY = 650;
    private static final int YOUNG_AGE = 22;
    private static final int MIDDLE_AGE = 25;
    private static final int OLDER_AGE = 31;
    private static final int RETIRING_AGE = 40;
    private static final int PAST_THE_CERTAIN_AGE = 36;
    private static final int LISTED_PERCENT = 60;
    private static final int LISTED_ROUNDS = 4;
    private static final int NEW_PLAYERS_PER_SERIES = 2;
    private static final int EXITS_PER_SEASON = 1;
    private static final int UNSOLD_SEASONS_BEFORE_EXIT = 2;

    private final EvolutionProfile evolution = EvolutionProfile.defaults();
    private final MarketSizeProfile size = new MarketSizeProfile(1, NEW_PLAYERS_PER_SERIES, 50, 70,
            EXITS_PER_SEASON, UNSOLD_SEASONS_BEFORE_EXIT, 18, 30);
    private final MarketSeasonUpdater updater = MarketSeasonUpdater.of(size, new PlayerEvolver(evolution),
            new RetirementRule(evolution), generatorOf(size));
    private final League league = MarketSeasons.standardLeague();

    @Test
    void aFreeAgentOfTheMarketGrowsOlderByOneYearAndStaysUnsoldOneSeasonMore() {
        FreeAgent young = freeAgent(1, YOUNG_AGE, 0);
        FreeAgent older = freeAgent(2, OLDER_AGE, 0);
        TransferMarket market = marketOf(young, older);

        MarketUpdate update = updater.update(market, List.of(), RatingLedger.EMPTY, league, SEED);

        FreeAgent stayed = update.market().freeAgentOf(young.id()).orElseThrow();
        assertThat(stayed.player().age()).isEqualTo(YOUNG_AGE + 1);
        assertThat(stayed.unsoldSeasons()).isEqualTo(1);
        assertThat(stayed.referenceSalaryThousands()).isEqualTo(REFERENCE_SALARY);
    }

    @Test
    void theOldestFreeAgentLeavesWhenNobodyHasBeenUnsoldForTooLong() {
        FreeAgent young = freeAgent(1, YOUNG_AGE, 0);
        FreeAgent older = freeAgent(2, OLDER_AGE, 0);
        TransferMarket market = marketOf(young, older);

        MarketUpdate update = updater.update(market, List.of(), RatingLedger.EMPTY, league, SEED);

        assertThat(update.market().contains(older.id())).isFalse();
        assertThat(update.market().contains(young.id())).isTrue();
        assertThat(update.retired()).isEmpty();
    }

    @Test
    void aFreeAgentUnsoldForTooLongLeavesBeforeAnOlderOne() {
        FreeAgent stale = freeAgent(1, YOUNG_AGE, UNSOLD_SEASONS_BEFORE_EXIT - 1);
        FreeAgent older = freeAgent(2, OLDER_AGE, 0);
        TransferMarket market = marketOf(stale, older);

        MarketUpdate update = updater.update(market, List.of(), RatingLedger.EMPTY, league, SEED);

        assertThat(update.market().contains(stale.id())).isFalse();
        assertThat(update.market().contains(older.id())).isTrue();
    }

    @Test
    void aFreeAgentWhoCountsOneTheFirstTimeAndTwoTheSecondTimeStaysTheFirstAndLeavesTheSecond() {
        FreeAgent target = freeAgent(1, YOUNG_AGE, 0);
        FreeAgent older = freeAgent(2, OLDER_AGE, 0);
        TransferMarket market = marketOf(target, older);

        MarketUpdate first = updater.update(market, List.of(), RatingLedger.EMPTY, league, SEED);
        League afterTheFirst = league.withNextPlayerId(first.nextPlayerId());
        MarketUpdate second = updater.update(first.market(), List.of(), RatingLedger.EMPTY, afterTheFirst, SEED);

        FreeAgent afterTheFirstUpdate = first.market().freeAgentOf(target.id()).orElseThrow();
        assertThat(afterTheFirstUpdate.unsoldSeasons()).isEqualTo(1);
        assertThat(first.market().contains(older.id())).isFalse();
        assertThat(second.market().contains(target.id())).isFalse();
    }

    @Test
    void aRetiringFreeAgentLeavesAndTakesTheExitSlotOfTheSeason() {
        FreeAgent retiring = freeAgent(1, RETIRING_AGE, 0);
        FreeAgent young = freeAgent(2, YOUNG_AGE, 0);
        FreeAgent older = freeAgent(3, OLDER_AGE, 0);
        TransferMarket market = marketOf(retiring, young, older);

        MarketUpdate update = updater.update(market, List.of(), RatingLedger.EMPTY, league, SEED);

        assertThat(update.retired()).containsExactly(retiring);
        assertThat(update.market().contains(retiring.id())).isFalse();
        assertThat(update.market().contains(young.id())).isTrue();
        assertThat(update.market().contains(older.id())).isTrue();
    }

    @Test
    void aPlayerJustReleasedEvolvesAndStaysOnTheMarketEvenAtAnAgeThatWouldMakeHimRetire() {
        Player player = MarketSeasons.playerOf("Released veteran", Role.DEFENDER, PAST_THE_CERTAIN_AGE);
        ReleasedPlayer released = releasedOf(1, player);
        TransferMarket market = marketOf();

        MarketUpdate update = updater.update(market, List.of(released), RatingLedger.EMPTY, league, SEED);

        FreeAgent entered = update.market().freeAgentOf(released.id()).orElseThrow();
        assertThat(entered.player().age()).isEqualTo(PAST_THE_CERTAIN_AGE + 1);
        assertThat(entered.unsoldSeasons()).isZero();
        assertThat(entered.referenceSalaryThousands()).isEqualTo(LAST_SALARY);
        assertThat(update.entered()).contains(entered);
        assertThat(update.retired()).isEmpty();
    }

    @Test
    void aPlayerJustReleasedEvolvesWithTheVotesOfTheSeasonAndTheMeanOfHisFormerTeam() {
        Player player = MarketSeasons.playerOf("Released scorer", Role.FORWARD, MIDDLE_AGE);
        PlayerId teammate = MarketSeasons.freeAgentId(league, 2);
        ReleasedPlayer released = releasedFromATeamWith(1, player, teammate);
        RatingLedger votes = ledgerOf(released.id(), 80, teammate, 50);

        MarketUpdate withVotes = updater.update(marketOf(), List.of(released), votes, league, SEED);
        MarketUpdate withoutVotes = updater.update(marketOf(), List.of(released), RatingLedger.EMPTY, league, SEED);

        FreeAgent evolvedWithVotes = withVotes.market().freeAgentOf(released.id()).orElseThrow();
        FreeAgent evolvedWithoutVotes = withoutVotes.market().freeAgentOf(released.id()).orElseThrow();
        int passingWithVotes = evolvedWithVotes.player().attributes().passing();
        int passingWithoutVotes = evolvedWithoutVotes.player().attributes().passing();
        assertThat(passingWithVotes).isGreaterThan(passingWithoutVotes);
    }

    @Test
    void theNewPlayersOfTheSeasonArriveWithTheNextIdsAndTheCounterAdvances() {
        TransferMarket market = marketOf();
        int firstNewId = league.nextPlayerId();

        MarketUpdate update = updater.update(market, List.of(), RatingLedger.EMPTY, league, SEED);

        assertThat(update.nextPlayerId()).isEqualTo(firstNewId + NEW_PLAYERS_PER_SERIES);
        assertThat(update.market().freeAgents()).hasSize(NEW_PLAYERS_PER_SERIES);
        assertThat(update.market().freeAgentOf(PlayerId.of(firstNewId))).isPresent();
        assertThat(update.market().freeAgentOf(PlayerId.of(firstNewId + 1))).isPresent();
        assertThat(update.entered()).hasSize(NEW_PLAYERS_PER_SERIES);
        assertThat(update.entered()).allSatisfy(entered -> assertThat(entered.unsoldSeasons()).isZero());
    }

    @Test
    void theNamesOnTheMarketAreUniqueAndNotInAnyRoster() {
        FreeAgent young = freeAgent(1, YOUNG_AGE, 0);
        Player player = MarketSeasons.playerOf("Released", Role.FORWARD, MIDDLE_AGE);
        ReleasedPlayer released = releasedOf(2, player);

        MarketUpdate update = updater.update(marketOf(young), List.of(released), RatingLedger.EMPTY, league, SEED);

        List<String> marketNames = namesOf(update.market().freeAgents());
        assertThat(marketNames).doesNotHaveDuplicates();
        assertThat(marketNames).doesNotContainAnyElementsOf(rosterNamesOf(league));
    }

    @Test
    void aListingOfAPlayerStillInTheRosterIsKeptWithItsRoundsEvenAfterThreeUpdates() {
        PlayerId listed = listedPlayerOfBravo();
        SaleListing listing = new SaleListing(listed, MarketSeasons.BRAVO, LISTED_PERCENT, LISTED_ROUNDS);
        TransferMarket market = TransferMarket.of(List.of(), List.of(listing), List.of());
        League current = league;

        for (int update = 0; update < 3; update++) {
            MarketUpdate result = updater.update(market, List.of(), RatingLedger.EMPTY, current, SEED);
            market = result.market();
            current = current.withNextPlayerId(result.nextPlayerId());
            assertThat(market.listingOf(listed)).contains(listing);
            assertThat(market.freeAgentOf(listed)).isEmpty();
        }
    }

    @Test
    void aListingOfAPlayerWhoLeftTheRosterIsDroppedAndTheReleasedOneAppearsOnceAmongTheFreeAgents() {
        PlayerId gone = MarketSeasons.freeAgentId(league, 1);
        SaleListing listing = new SaleListing(gone, MarketSeasons.BRAVO, LISTED_PERCENT, LISTED_ROUNDS);
        TransferMarket market = TransferMarket.of(List.of(), List.of(listing), List.of());
        Player player = MarketSeasons.playerOf("Not renewed", Role.MIDFIELDER, MIDDLE_AGE);
        ReleasedPlayer released = new ReleasedPlayer(gone, player, LAST_SALARY, List.of());

        MarketUpdate update = updater.update(market, List.of(released), RatingLedger.EMPTY, league, SEED);

        assertThat(update.market().listingOf(gone)).isEmpty();
        List<PlayerId> freeAgentIds = update.market().freeAgents().stream()
                .map(FreeAgent::id)
                .filter(gone::equals)
                .toList();
        assertThat(freeAgentIds).hasSize(1);
    }

    @Test
    void theSameInputsGiveTheSameMarket() {
        FreeAgent young = freeAgent(1, YOUNG_AGE, 0);
        FreeAgent older = freeAgent(2, OLDER_AGE, 0);
        TransferMarket market = marketOf(young, older);

        MarketUpdate first = updater.update(market, List.of(), RatingLedger.EMPTY, league, SEED);
        MarketUpdate second = updater.update(market, List.of(), RatingLedger.EMPTY, league, SEED);

        assertThat(second.market().freeAgents()).isEqualTo(first.market().freeAgents());
        assertThat(second.market().listings()).isEqualTo(first.market().listings());
        assertThat(second.nextPlayerId()).isEqualTo(first.nextPlayerId());
    }

    @Test
    void aClosedMarketIsRejected() {
        TransferMarket closed = TransferMarket.none();

        assertThatThrownBy(() -> updater.update(closed, List.of(), RatingLedger.EMPTY, league, SEED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("open");
    }

    @Test
    void nullArgumentsAreRejected() {
        TransferMarket market = marketOf();

        assertThatNullPointerException()
                .isThrownBy(() -> updater.update(null, List.of(), RatingLedger.EMPTY, league, SEED))
                .withMessageContaining("market");
        assertThatNullPointerException()
                .isThrownBy(() -> updater.update(market, null, RatingLedger.EMPTY, league, SEED))
                .withMessageContaining("released");
        assertThatNullPointerException()
                .isThrownBy(() -> updater.update(market, List.of(), null, league, SEED))
                .withMessageContaining("ratings");
        assertThatNullPointerException()
                .isThrownBy(() -> updater.update(market, List.of(), RatingLedger.EMPTY, null, SEED))
                .withMessageContaining("league");
    }

    private PlayerId listedPlayerOfBravo() {
        String name = MarketSeasons.nameOf(MarketSeasons.BRAVO, Role.MIDFIELDER, 1);
        return league.idOf(MarketSeasons.BRAVO, name);
    }

    private FreeAgent freeAgent(int number, int age, int unsoldSeasons) {
        PlayerId id = MarketSeasons.freeAgentId(league, number);
        Player player = MarketSeasons.playerOf("Free agent " + number, Role.MIDFIELDER, age);
        return new FreeAgent(id, player, REFERENCE_SALARY, unsoldSeasons);
    }

    private ReleasedPlayer releasedOf(int number, Player player) {
        PlayerId id = MarketSeasons.freeAgentId(league, number);
        return new ReleasedPlayer(id, player, LAST_SALARY, List.of());
    }

    private ReleasedPlayer releasedFromATeamWith(int number, Player player, PlayerId teammate) {
        PlayerId id = MarketSeasons.freeAgentId(league, number);
        return new ReleasedPlayer(id, player, LAST_SALARY, List.of(id, teammate));
    }

    private RatingLedger ledgerOf(PlayerId first, int firstTenths, PlayerId second, int secondTenths) {
        int fullSeasonMinutes = evolution.results().minimumSeasonMinutes() + 100;
        Map<PlayerId, SeasonPerformance> entries = new LinkedHashMap<>();
        entries.put(first, performanceOf(fullSeasonMinutes, firstTenths));
        entries.put(second, performanceOf(fullSeasonMinutes, secondTenths));
        return RatingLedger.of(entries);
    }

    private static SeasonPerformance performanceOf(int minutes, int averageTenths) {
        long ratingMinutes = (long) minutes * averageTenths;
        return new SeasonPerformance(10, minutes, ratingMinutes);
    }

    private static TransferMarket marketOf(FreeAgent... freeAgents) {
        List<FreeAgent> listed = List.of(freeAgents);
        return TransferMarket.of(listed, List.of(), List.of());
    }

    private static List<String> namesOf(List<FreeAgent> freeAgents) {
        return freeAgents.stream()
                .map(freeAgent -> freeAgent.player().name())
                .toList();
    }

    private static List<String> rosterNamesOf(League league) {
        List<String> names = new ArrayList<>();
        for (LeagueTeam team : league.groups().getFirst().teams()) {
            team.squad().players().forEach(player -> names.add(player.name()));
        }
        return names;
    }

    private static MarketPlayerGenerator generatorOf(MarketSizeProfile size) {
        EconomyProfile economy = EconomyProfile.defaults();
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        StarScaleDeriver scaleDeriver = StarScaleDeriver.standard();
        StarScale scale = scaleDeriver.derive(leagueProfile);
        PlayerValuer valuer = PlayerValuer.of(economy.value(), scale);
        PreferredTermRule termRule = PreferredTermRule.of(economy.term(), valuer);
        InitialContractGenerator contractGenerator = InitialContractGenerator.of(economy, valuer, termRule);
        return MarketPlayerGenerator.of(size, leagueProfile, contractGenerator);
    }
}

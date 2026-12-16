package org.tasktelemetry.matchsimulator.league.save;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.availability.MissedRoundsLedger;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.PreferredTermRule;
import org.tasktelemetry.matchsimulator.league.economy.RenewalDemandCalculator;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.history.SeasonHistory;
import org.tasktelemetry.matchsimulator.league.history.SeasonRecord;
import org.tasktelemetry.matchsimulator.league.leaders.GroupPodium;
import org.tasktelemetry.matchsimulator.league.leaders.ScorerRow;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.market.FreeAgent;
import org.tasktelemetry.matchsimulator.league.market.MarketChange;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.market.SaleListing;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.market.TransferExecutor;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.market.TransferPriceRule;
import org.tasktelemetry.matchsimulator.league.market.TransferReason;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.presentation.StarScaleDeriver;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter;
import org.tasktelemetry.matchsimulator.league.transition.NextSeasonStarter;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

class SeasonMarketSaveTest {

    private static final String MARKET_FIELD = "market";
    private static final int FORMER_VERSION = 10;
    private static final int UNKNOWN_VERSION = 12;
    private static final int LISTED_PERCENT = 60;
    private static final int LISTED_ROUNDS = 3;
    private static final int CHEAPEST_PERCENT = 30;
    private static final int ROUNDS_CLOSED = 3;
    private static final int MISSED_ROUNDS = 2;
    private static final int TRANSFER_PRICE = 500;
    private static final int FILE_SIZE_LIMIT_BYTES = 4_000_000;

    private final JsonMapper json = JsonMapper.builder().build();
    private final SeasonReader reader = new SeasonReader();

    @Test
    void aSeasonWithTheMarketIsReadBackWithTheSameMarketLeagueAndEconomy() {
        Season season = marketSeasonWithListingsAndTransfers();

        Season resumed = roundTrip(season);

        assertThat(resumed.market().isOpen()).isTrue();
        assertThat(resumed.market().freeAgents()).isEqualTo(season.market().freeAgents());
        assertThat(resumed.market().listings()).isEqualTo(season.market().listings());
        assertThat(resumed.market().lastTransfers()).isEqualTo(season.market().lastTransfers());
        assertThat(resumed.league()).isEqualTo(season.league());
        assertThat(resumed.economy()).isEqualTo(season.economy());
    }

    @Test
    void theSavedFileIsTheCurrentVersionAndCarriesTheThreeListsOfTheMarket() {
        Season season = marketSeasonWithListingsAndTransfers();

        ObjectNode saved = savedDocumentOf(season);

        assertThat(saved.get("formatVersion").intValue()).isEqualTo(SeasonDocument.FORMAT_VERSION);
        JsonNode market = saved.get(MARKET_FIELD);
        assertThat(market.get("freeAgents").size()).isEqualTo(season.market().freeAgents().size());
        assertThat(market.get("listings").size()).isEqualTo(2);
        assertThat(market.get("lastTransfers").size()).isEqualTo(1);
        JsonNode firstFreeAgent = market.get("freeAgents").get(0);
        assertThat(firstFreeAgent.get("playerId").intValue()).isPositive();
        assertThat(firstFreeAgent.get("player").get("name").asString()).isNotBlank();
        assertThat(firstFreeAgent.get("unsoldSeasons").intValue()).isZero();
    }

    @Test
    void theFileWithTheMarketStaysWithinAReasonableSize() {
        byte[] saved = SeasonSaveRoundTripTest.save(marketSeasonWithListingsAndTransfers());

        assertThat(saved.length).isLessThan(FILE_SIZE_LIMIT_BYTES);
    }

    @Test
    void aSeasonWithoutTheEconomyWritesNoMarketFieldAndIsReadBackWithoutOne() {
        Season season = new Season(SeasonSaveRoundTripTest.generatedLeagueWithUserTeam());

        ObjectNode saved = savedDocumentOf(season);
        Season resumed = read(saved);

        assertThat(saved.has(MARKET_FIELD)).isFalse();
        assertThat(resumed.market().isOpen()).isFalse();
    }

    @Test
    void aSeasonThatChangedYearIsReadBackWithTheSameMarket() {
        Season season = marketSeason();
        LeagueSimulator.standard().simulateSeason(season);
        Season next = NextSeasonStarter.standard().startNextSeason(season);

        Season resumed = roundTrip(next);

        assertThat(resumed.market().freeAgents()).isEqualTo(next.market().freeAgents());
        assertThat(resumed.market().listings()).isEqualTo(next.market().listings());
        assertThat(resumed.market().lastTransfers()).isEqualTo(next.market().lastTransfers());
        assertThat(resumed.league()).isEqualTo(next.league());
        assertThat(resumed.economy()).isEqualTo(next.economy());
    }

    @Test
    void aVersionTenFileWithTheEconomyIsOpenedWithTheMarketGeneratedFromItsSeedAndRewrittenInTheCurrentVersion() {
        League league = SeasonSaveRoundTripTest.generatedLeagueWithUserTeam();
        Season withoutMarket = FirstSeasonStarter.standardWithoutMarket().start(league);
        ObjectNode former = savedDocumentOf(withoutMarket);
        former.put("formatVersion", FORMER_VERSION);

        Season opened = read(former);

        Season generated = FirstSeasonStarter.standard().start(league);
        assertThat(opened.market().isOpen()).isTrue();
        assertThat(opened.market().freeAgents()).isEqualTo(generated.market().freeAgents());
        assertThat(opened.league().nextPlayerId()).isEqualTo(generated.league().nextPlayerId());
        ObjectNode rewritten = savedDocumentOf(opened);
        assertThat(rewritten.get("formatVersion").intValue()).isEqualTo(SeasonDocument.FORMAT_VERSION);
        assertThat(rewritten.has(MARKET_FIELD)).isTrue();
        Season reopened = read(rewritten);
        assertThat(reopened.market().freeAgents()).isEqualTo(opened.market().freeAgents());
    }

    @Test
    void theSameVersionTenFileIsOpenedTwiceWithTheSameMarket() {
        League league = SeasonSaveRoundTripTest.generatedLeagueWithUserTeam();
        ObjectNode former = savedDocumentOf(FirstSeasonStarter.standardWithoutMarket().start(league));
        former.put("formatVersion", FORMER_VERSION);

        Season first = read(former);
        Season second = read(former);

        assertThat(second.market().freeAgents()).isEqualTo(first.market().freeAgents());
    }

    @Test
    void aVersionTenFileWithoutTheEconomyIsOpenedWithoutTheMarket() {
        Season season = new Season(SeasonSaveRoundTripTest.generatedLeagueWithUserTeam());
        ObjectNode former = savedDocumentOf(season);
        former.put("formatVersion", FORMER_VERSION);

        Season opened = read(former);

        assertThat(opened.economy().isOpen()).isFalse();
        assertThat(opened.market().isOpen()).isFalse();
    }

    @Test
    void theHistoryOfAFreeAgentAndAPodiumRowOfAPlayerWhoChangedTeamAreReadBackEqual() {
        Season base = marketSeason();
        League league = base.league();
        FreeAgent freeAgent = base.market().freeAgents().getFirst();
        LeagueGroup group = league.groups().getFirst();
        LeagueTeam holder = group.teams().get(1);
        LeagueTeam formerTeam = group.teams().get(2);
        PlayerId changed = holder.playerIds().getFirst();
        Player changedPlayer = holder.squad().players().getFirst();
        SeasonRecord record = recordWith(freeAgent.id(), changed, group, formerTeam.name(), changedPlayer.name());
        Season season = Season.started(league, 2, ManagementApproval.opening(), SeasonHistory.of(List.of(record)));
        season.recordEconomy(base.economy());
        season.recordMarket(base.market());

        Season resumed = roundTrip(season);

        assertThat(resumed.history()).isEqualTo(season.history());
        SeasonRecord resumedRecord = resumed.history().records().getFirst();
        assertThat(resumedRecord.ratings().performanceOf(freeAgent.id())).isPresent();
        ScorerRow row = resumedRecord.podiums().groups().getFirst().scorers().getFirst();
        assertThat(row.playerId()).isEqualTo(changed);
        assertThat(row.player().teamName()).isEqualTo(formerTeam.name());
    }

    @Test
    void aUserPlayerWithMissedRoundsSoldToAComputerClubIsSavedAndReopenedWithoutTheMissedRounds() {
        Season season = marketSeason();
        League league = season.league();
        closeRounds(season, ROUNDS_CLOSED);
        LeagueTeam user = league.teamNamed(league.userTeamName());
        PlayerId sold = idOfAnOutfielderOf(user);
        recordMissedRounds(season, sold);
        listTheCheapest(season, sold, user.name());
        String buyer = richestComputerClubOf(season);

        MarketChange change = standardExecutor().execute(season, sold, buyer, TransferReason.REINFORCEMENT, true);
        season.recordMarketChange(change);
        Season resumed = roundTrip(season);

        assertThat(resumed.league().teamNameOf(sold)).contains(buyer);
        assertThat(resumed.missedRounds().entries()).doesNotContainKey(sold);
        assertThat(resumed.market().lastTransfers()).hasSize(1);
    }

    @Test
    void aFileWithTheMarketCannotCarryTheVersionAfterTheCurrentOne() {
        InvalidSaveFileException exception = refusedAfter(save -> save.put("formatVersion", UNKNOWN_VERSION));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.UNKNOWN_VERSION);
        assertThat(exception.getMessage()).contains("versione " + UNKNOWN_VERSION);
    }

    @Test
    void theMarketFieldOfAFormerVersionIsRefusedAsInconsistent() {
        InvalidSaveFileException exception = refusedAfter(save -> save.put("formatVersion", FORMER_VERSION));

        assertInconsistent(exception, MARKET_FIELD);
        assertThat(exception.getMessage()).contains("format " + FORMER_VERSION);
    }

    @Test
    void theMarketFieldWithoutTheEconomyIsRefused() {
        Season season = new Season(SeasonSaveRoundTripTest.generatedLeagueWithUserTeam());
        ObjectNode save = savedDocumentOf(season);
        ObjectNode market = save.putObject(MARKET_FIELD);
        market.putArray("freeAgents");
        market.putArray("listings");
        market.putArray("lastTransfers");

        InvalidSaveFileException exception = refusedContent(save);

        assertInconsistent(exception, MARKET_FIELD);
        assertThat(exception.getMessage()).contains("open economy");
    }

    @Test
    void aMarketWithoutTheListOfFreeAgentsIsRefusedNamingTheList() {
        InvalidSaveFileException exception = refusedAfter(save -> market(save).remove("freeAgents"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("market.freeAgents");
    }

    @Test
    void aFreeAgentIdRepeatedIsRefused() {
        InvalidSaveFileException exception = refusedAfter(save -> {
            ObjectNode copy = freeAgent(save, 0).deepCopy();
            ((ArrayNode) market(save).get("freeAgents")).add(copy);
        });

        assertInconsistent(exception, MARKET_FIELD);
        assertThat(exception.getMessage()).contains("already on the market");
    }

    @Test
    void aFreeAgentIdThatIsNotPositiveIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> freeAgent(save, 0).put("playerId", 0));

        assertInconsistent(exception, "market.freeAgents[0].playerId");
        assertThat(exception.getMessage()).contains("positive");
    }

    @Test
    void aFreeAgentIdNotBelowTheCounterIsRefusedNamingTheCounter() {
        InvalidSaveFileException exception = refusedAfter(
                save -> freeAgent(save, 0).put("playerId", save.get("nextPlayerId").intValue()));

        assertInconsistent(exception, "market.freeAgents[0].playerId");
        assertThat(exception.getMessage()).contains("counter");
    }

    @Test
    void aFreeAgentWhoIsAlsoInARosterIsRefused() {
        InvalidSaveFileException exception = refusedAfter(save -> {
            int rosterId = team(save, 0, 0).get("playerIds").get(5).intValue();
            freeAgent(save, 0).put("playerId", rosterId);
        });

        assertInconsistent(exception, MARKET_FIELD);
        assertThat(exception.getMessage()).contains("free agent is in a roster");
    }

    @Test
    void aListingOfAPlayerWhoIsNotInTheRosterOfTheClubIsRefused() {
        InvalidSaveFileException exception = refusedAfter(
                save -> listing(save, 0).put("team", clubOf(save, 2)));

        assertInconsistent(exception, MARKET_FIELD);
        assertThat(exception.getMessage()).contains("listing names a player who is not in the roster");
    }

    @Test
    void aListingPercentOutsideTheBoundsOrNotOnTheStepIsRefusedNamingThePoint() {
        InvalidSaveFileException below = refusedAfter(save -> listing(save, 0).put("percent", 20));
        InvalidSaveFileException offStep = refusedAfter(save -> listing(save, 0).put("percent", 65));

        assertInconsistent(below, "market.listings[0]");
        assertInconsistent(offStep, "market.listings[0]");
        assertThat(below.getMessage()).contains("percent");
        assertThat(offStep.getMessage()).contains("percent");
    }

    @Test
    void twoListingsOfTheSamePlayerAreRefused() {
        InvalidSaveFileException exception = refusedAfter(save -> {
            ObjectNode copy = listing(save, 0).deepCopy();
            ((ArrayNode) market(save).get("listings")).add(copy);
        });

        assertInconsistent(exception, MARKET_FIELD);
        assertThat(exception.getMessage()).contains("already on the market");
    }

    @Test
    void moreListingsOfTheSameComputerClubThanTheLimitAreRefused() {
        int limit = MarketProfile.defaults().computer().maximumListingsPerClub();

        InvalidSaveFileException exception = refusedAfter(save -> addListingsOfTheComputerClub(save, limit));

        assertInconsistent(exception, "market.listings");
        assertThat(exception.getMessage()).contains("at most " + limit);
    }

    @Test
    void negativeListedRoundsAndNegativeUnsoldSeasonsAreRefusedNamingThePoint() {
        InvalidSaveFileException rounds = refusedAfter(save -> listing(save, 0).put("listedRounds", -1));
        InvalidSaveFileException seasons = refusedAfter(save -> freeAgent(save, 0).put("unsoldSeasons", -1));

        assertInconsistent(rounds, "market.listings[0]");
        assertInconsistent(seasons, "market.freeAgents[0]");
    }

    @Test
    void anUnknownRoleOfAFreeAgentIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(
                save -> ((ObjectNode) freeAgent(save, 0).get("player")).put("role", "COACH"));

        assertInconsistent(exception, "market.freeAgents[0].player.role");
    }

    @Test
    void aTransferOfAnUnknownTeamOrReasonIsRefusedNamingThePoint() {
        InvalidSaveFileException team = refusedAfter(save -> transfer(save, 0).put("buyerTeam", "Squadra Fantasma"));
        InvalidSaveFileException reason = refusedAfter(save -> transfer(save, 0).put("reason", "GIFT"));

        assertInconsistent(team, "market.lastTransfers[0].buyerTeam");
        assertInconsistent(reason, "market.lastTransfers[0].reason");
    }

    @Test
    void aRatingOfTheHistoryWithoutThePlayerIdIsRefusedNamingThePoint() {
        Season season = seasonWithTheHistoryOfAFreeAgent();
        ObjectNode save = savedDocumentOf(season);
        ((ObjectNode) save.get("history").get(0).get("ratings").get(0)).remove("playerId");

        InvalidSaveFileException exception = refusedContent(save);

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("history[0].ratings[0].playerId");
    }

    @Test
    void aRatingOfTheHistoryWithAPlayerIdOfNobodyIsDiscarded() {
        Season season = seasonWithTheHistoryOfAFreeAgent();
        ObjectNode save = savedDocumentOf(season);
        int nobody = save.get("nextPlayerId").intValue() + 1000;
        ((ObjectNode) save.get("history").get(0).get("ratings").get(0)).put("playerId", nobody);

        Season resumed = read(save);

        int kept = season.history().records().getFirst().ratings().entries().size() - 1;
        assertThat(resumed.history().records().getFirst().ratings().entries()).hasSize(kept);
    }

    private SeasonRecord recordWith(PlayerId freeAgent, PlayerId changed, LeagueGroup group, String formerTeam,
            String changedName) {
        SeasonPerformance performance = new SeasonPerformance(12, 1080, 1080L * 64);
        Map<PlayerId, SeasonPerformance> performances = new LinkedHashMap<>();
        performances.put(freeAgent, performance);
        performances.put(changed, performance);
        PlayerKey key = new PlayerKey(formerTeam, changedName);
        ScorerRow row = new ScorerRow(1, changed, key, 7, 900, 10);
        GroupPodium podium = new GroupPodium(group.division(), group.index(), List.of(row), List.of());
        SeasonPodiums podiums = new SeasonPodiums(List.of(podium));
        return new SeasonRecord(1, RatingLedger.of(performances), Optional.empty(), podiums);
    }

    private Season seasonWithTheHistoryOfAFreeAgent() {
        Season base = marketSeason();
        League league = base.league();
        FreeAgent freeAgent = base.market().freeAgents().getFirst();
        PlayerId inTheRoster = league.groups().getFirst().teams().get(1).playerIds().getFirst();
        SeasonPerformance performance = new SeasonPerformance(12, 1080, 1080L * 64);
        Map<PlayerId, SeasonPerformance> performances = new LinkedHashMap<>();
        performances.put(freeAgent.id(), performance);
        performances.put(inTheRoster, performance);
        SeasonRecord record = new SeasonRecord(1, RatingLedger.of(performances), Optional.empty());
        Season season = Season.started(league, 2, ManagementApproval.opening(), SeasonHistory.of(List.of(record)));
        season.recordEconomy(base.economy());
        season.recordMarket(base.market());
        return season;
    }

    private Season marketSeason() {
        League league = SeasonSaveRoundTripTest.generatedLeagueWithUserTeam();
        return FirstSeasonStarter.standard().start(league);
    }

    private Season marketSeasonWithListingsAndTransfers() {
        Season season = marketSeason();
        League league = season.league();
        LeagueTeam user = league.teamNamed(league.userTeamName());
        LeagueTeam computer = league.groups().getFirst().teams().get(1);
        SaleListing userListing = new SaleListing(user.playerIds().getFirst(), user.name(), LISTED_PERCENT,
                LISTED_ROUNDS);
        SaleListing computerListing = new SaleListing(computer.playerIds().get(2), computer.name(),
                SaleListing.MAXIMUM_PERCENT, 0);
        Transfer transfer = new Transfer(computer.playerIds().getFirst(), computer.squad().players().getFirst().name(),
                Optional.of(user.name()), computer.name(), TRANSFER_PRICE, TransferReason.REINFORCEMENT);
        TransferMarket market = season.market()
                .withListing(userListing)
                .withListing(computerListing)
                .withLastTransfers(List.of(transfer));
        season.recordMarket(market);
        return season;
    }

    private PlayerId idOfAnOutfielderOf(LeagueTeam team) {
        List<Player> players = team.squad().players();
        for (int index = 0; index < players.size(); index++) {
            if (players.get(index).role() != Role.GOALKEEPER) {
                return team.playerIds().get(index);
            }
        }
        throw new IllegalStateException("the team has only goalkeepers: " + team.name());
    }

    private void closeRounds(Season season, int rounds) {
        for (int round = 1; round <= rounds; round++) {
            List<MatchResult> results = resultsOfRound(season.league(), round);
            season.closeRound(results);
        }
    }

    private List<MatchResult> resultsOfRound(League league, int round) {
        return league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .map(fixture -> new MatchResult(round, fixture.home(), fixture.away(), 0, 0))
                .toList();
    }

    private void recordMissedRounds(Season season, PlayerId player) {
        Map<PlayerId, Integer> missed = new LinkedHashMap<>();
        missed.put(player, MISSED_ROUNDS);
        season.recordMissedRounds(MissedRoundsLedger.of(missed));
    }

    private void listTheCheapest(Season season, PlayerId player, String club) {
        SaleListing listing = new SaleListing(player, club, CHEAPEST_PERCENT, 0);
        TransferMarket listed = season.market().withListing(listing);
        season.recordMarket(listed);
    }

    private String richestComputerClubOf(Season season) {
        League league = season.league();
        String user = league.userTeamName();
        return league.groups().getFirst().teamNames().stream()
                .filter(name -> !name.equals(user))
                .max((first, second) -> Integer.compare(balanceOf(season, first), balanceOf(season, second)))
                .orElseThrow();
    }

    private int balanceOf(Season season, String team) {
        return season.economy().account(team).balanceThousands();
    }

    private TransferExecutor standardExecutor() {
        EconomyProfile economy = EconomyProfile.defaults();
        MarketProfile market = MarketProfile.defaults();
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        StarScaleDeriver scaleDeriver = StarScaleDeriver.standard();
        StarScale scale = scaleDeriver.derive(leagueProfile);
        PlayerValuer valuer = PlayerValuer.of(economy.value(), scale);
        PreferredTermRule termRule = PreferredTermRule.of(economy.term(), valuer);
        RenewalDemandCalculator demandCalculator = RenewalDemandCalculator.of(economy.demand(), valuer);
        TransferPriceRule priceRule = TransferPriceRule.of(market.price(), valuer);
        return TransferExecutor.of(economy, termRule, demandCalculator, priceRule);
    }

    private void addListingsOfTheComputerClub(ObjectNode save, int alreadyListed) {
        String club = clubOf(save, 1);
        JsonNode ids = team(save, 0, 1).get("playerIds");
        ArrayNode listings = (ArrayNode) market(save).get("listings");
        for (int extra = 0; extra <= alreadyListed; extra++) {
            ObjectNode added = listings.addObject();
            added.put("playerId", ids.get(3 + extra).intValue());
            added.put("team", club);
            added.put("percent", LISTED_PERCENT);
            added.put("listedRounds", 0);
        }
    }

    private String clubOf(ObjectNode save, int index) {
        return team(save, 0, index).get("squad").get("name").asString();
    }

    private InvalidSaveFileException refusedAfter(Consumer<ObjectNode> edit) {
        ObjectNode save = savedDocumentOf(marketSeasonWithListingsAndTransfers());
        edit.accept(save);
        return refusedContent(save);
    }

    private InvalidSaveFileException refusedContent(ObjectNode save) {
        byte[] content = json.writeValueAsBytes(save);
        return (InvalidSaveFileException) assertThatThrownBy(() -> reader.read(new ByteArrayInputStream(content)))
                .isInstanceOf(InvalidSaveFileException.class)
                .actual();
    }

    private void assertInconsistent(InvalidSaveFileException exception, String location) {
        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains(location);
    }

    private Season roundTrip(Season season) {
        ObjectNode saved = savedDocumentOf(season);
        return read(saved);
    }

    private Season read(ObjectNode save) {
        byte[] content = json.writeValueAsBytes(save);
        return reader.read(new ByteArrayInputStream(content));
    }

    private ObjectNode savedDocumentOf(Season season) {
        byte[] saved = SeasonSaveRoundTripTest.save(season);
        return (ObjectNode) json.readTree(saved);
    }

    private ObjectNode market(ObjectNode save) {
        return (ObjectNode) save.get(MARKET_FIELD);
    }

    private ObjectNode freeAgent(ObjectNode save, int index) {
        return (ObjectNode) market(save).get("freeAgents").get(index);
    }

    private ObjectNode listing(ObjectNode save, int index) {
        return (ObjectNode) market(save).get("listings").get(index);
    }

    private ObjectNode transfer(ObjectNode save, int index) {
        return (ObjectNode) market(save).get("lastTransfers").get(index);
    }

    private ObjectNode team(ObjectNode save, int group, int team) {
        return (ObjectNode) save.get("groups").get(group).get("teams").get(team);
    }
}

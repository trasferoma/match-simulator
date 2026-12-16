package org.tasktelemetry.matchsimulator.league.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absence;
import org.tasktelemetry.matchsimulator.league.availability.AbsenceCause;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.availability.MissedRoundsLedger;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.ClubSize;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.Attachment;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.AttachmentBook;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.SeasonNegotiations;
import org.tasktelemetry.matchsimulator.league.market.FreeAgent;
import org.tasktelemetry.matchsimulator.league.market.MarketChange;
import org.tasktelemetry.matchsimulator.league.market.SaleListing;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.summary.MatchRatings;
import org.tasktelemetry.matchsimulator.summary.PlayerRating;

class SeasonMarketTest {

    private static final String USER_TEAM = "a1";
    private static final int REQUIRED_RESERVES = 4;
    private static final Formation FOUR_FOUR_TWO = new Formation(4, 4, 2, 0);

    @Test
    void everySeasonBeginsWithoutMarket() {
        League league = league();

        assertThat(new Season(league).market()).isSameAs(TransferMarket.none());
        assertThat(Season.started(league).market().isOpen()).isFalse();
        assertThat(seasonWithOpenEconomy(league).market().isOpen()).isFalse();
    }

    @Test
    void aCoherentMarketIsRecordedAndReturned() {
        League league = league();
        Season season = seasonWithOpenEconomy(league);
        TransferMarket market = marketWithAFreeAgentAndAListingOf(league, "a2", "a2 forward");

        season.recordMarket(market);

        assertThat(season.market()).isSameAs(market);
    }

    @Test
    void aClosedMarketCanBeRecordedWithoutEconomy() {
        Season season = Season.started(league());

        season.recordMarket(TransferMarket.none());

        assertThat(season.market().isOpen()).isFalse();
    }

    @Test
    void aNullMarketIsRefused() {
        Season season = seasonWithOpenEconomy(league());

        assertThatNullPointerException().isThrownBy(() -> season.recordMarket(null))
                .withMessageContaining("market must not be null");
    }

    @Test
    void anOpenMarketWithoutAnOpenEconomyIsRefused() {
        Season season = Season.started(league());
        TransferMarket market = TransferMarket.of(List.of(), List.of(), List.of());

        assertThatThrownBy(() -> season.recordMarket(market))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("open economy");
        assertThat(season.market().isOpen()).isFalse();
    }

    @Test
    void aFreeAgentWhoIsInARosterIsRefused() {
        League league = league();
        Season season = seasonWithOpenEconomy(league);
        PlayerId inARoster = league.idOf("a2", "a2 forward");
        Player player = league.playerOf(inARoster).orElseThrow();
        TransferMarket market = TransferMarket.of(List.of(new FreeAgent(inARoster, player, 200, 0)), List.of(),
                List.of());

        assertThatThrownBy(() -> season.recordMarket(market))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("free agent is in a roster")
                .hasMessageContaining(String.valueOf(inARoster.value()));
    }

    @Test
    void aListingOfAPlayerOfAnotherClubIsRefused() {
        League league = league();
        Season season = seasonWithOpenEconomy(league);
        PlayerId ofA2 = league.idOf("a2", "a2 forward");
        TransferMarket market = TransferMarket.of(List.of(), List.of(new SaleListing(ofA2, "a3", 100, 0)),
                List.of());

        assertThatThrownBy(() -> season.recordMarket(market))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not in the roster of a3")
                .hasMessageContaining(String.valueOf(ofA2.value()));
    }

    @Test
    void aListingOfAPlayerOutsideTheRostersIsRefused() {
        League league = league();
        Season season = seasonWithOpenEconomy(league);
        PlayerId stranger = PlayerId.of(league.nextPlayerId() + 1);
        TransferMarket market = TransferMarket.of(List.of(), List.of(new SaleListing(stranger, "a2", 100, 0)),
                List.of());

        assertThatThrownBy(() -> season.recordMarket(market))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not in the roster of a2");
    }

    @Test
    void aRefusedMarketLeavesThePreviousOneInPlace() {
        League league = league();
        Season season = seasonWithOpenEconomy(league);
        TransferMarket valid = marketWithAFreeAgentAndAListingOf(league, "a2", "a2 forward");
        season.recordMarket(valid);
        PlayerId ofA2 = league.idOf("a2", "a2 defender");
        TransferMarket invalid = TransferMarket.of(List.of(), List.of(new SaleListing(ofA2, "a4", 100, 0)),
                List.of());

        assertThatThrownBy(() -> season.recordMarket(invalid))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(season.market()).isSameAs(valid);
    }

    @Test
    void aPlayerMovedBetweenRostersIsRecordedWithAccountsMarketAndNegotiations() {
        League league = league();
        Season season = seasonWithOpenEconomy(league);
        PlayerId sold = league.idOf(USER_TEAM, "a1 defender");
        season.recordNegotiations(negotiationsWithAnAttachmentOf(sold));
        League moved = moveBetweenRosters(league, sold, "a2");
        LeagueEconomy economy = economyAfterTheSale(moved);
        TransferMarket market = TransferMarket.of(List.of(), List.of(), List.of());
        MarketChange change = new MarketChange(moved, economy, market, SeasonNegotiations.none(),
                MissedRoundsLedger.EMPTY, List.of());

        season.recordMarketChange(change);

        assertThat(season.league()).isEqualTo(moved);
        assertThat(season.league().teamNameOf(sold)).contains("a2");
        assertThat(season.economy()).isEqualTo(economy);
        assertThat(season.economy().account("a2").balanceThousands()).isEqualTo(500);
        assertThat(season.economy().account(USER_TEAM).balanceThousands()).isEqualTo(1500);
        assertThat(season.market()).isSameAs(market);
        assertThat(season.negotiations().isEmpty()).isTrue();
    }

    @Test
    void aSoldUserPlayerLeavesTheMissedRoundsAndTheOthersStay() {
        League league = league();
        PlayerId sold = league.idOf(USER_TEAM, "a1 defender");
        PlayerId kept = league.idOf(USER_TEAM, "a1 midfielder");
        Season season = seasonWithOneClosedRoundAndMissedRounds(league, Map.of(sold, 1, kept, 1));
        League moved = moveBetweenRosters(league, sold, "a2");
        MissedRoundsLedger withoutTheSold = MissedRoundsLedger.of(Map.of(kept, 1));

        season.recordMarketChange(change(moved, SeasonNegotiations.none(), withoutTheSold));

        assertThat(season.missedRounds().roundsMissedBy(sold)).isZero();
        assertThat(season.missedRounds().roundsMissedBy(kept)).isEqualTo(1);
    }

    @Test
    void aChangeThatLeavesAMissedRoundOfAPlayerWhoLeftTheUserRosterIsRefused() {
        League league = league();
        PlayerId sold = league.idOf(USER_TEAM, "a1 defender");
        Season season = seasonWithOneClosedRoundAndMissedRounds(league, Map.of(sold, 1));
        League moved = moveBetweenRosters(league, sold, "a2");
        MissedRoundsLedger stale = season.missedRounds();

        assertThatThrownBy(() -> season.recordMarketChange(change(moved, SeasonNegotiations.none(), stale)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("missed rounds name a player who is not in the roster of the user team")
                .hasMessageContaining(String.valueOf(sold.value()));
        assertThat(season.missedRounds().roundsMissedBy(sold)).isEqualTo(1);
        assertThat(season.league()).isSameAs(league);
    }

    @Test
    void anAttachmentOfAPlayerWhoLeftTheUserRosterIsRefused() {
        League league = league();
        Season season = seasonWithOpenEconomy(league);
        PlayerId sold = league.idOf(USER_TEAM, "a1 defender");
        season.recordNegotiations(negotiationsWithAnAttachmentOf(sold));
        League moved = moveBetweenRosters(league, sold, "a2");
        SeasonNegotiations stale = season.negotiations();

        assertThatThrownBy(() -> season.recordMarketChange(change(moved, stale, MissedRoundsLedger.EMPTY)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("attachment name a player who is not in the roster of the user team");
    }

    @Test
    void theRatingsOfAPlayerWhoLeftEveryRosterAreRefused() {
        League league = league();
        PlayerId leaver = league.idOf("a2", "a2 midfielder");
        Season season = new Season(league);
        MatchRatings match = matchOf("a2", "a2 midfielder");
        season.closeRound(resultsOfRound(league, 1), Absences.none(), List.of(match));
        season.recordEconomy(openEconomy(league));
        League withoutTheLeaver = leagueWithout(league, leaver);

        assertThatThrownBy(() -> season.recordMarketChange(change(withoutTheLeaver)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ledger names a player who is not in any roster")
                .hasMessageContaining(String.valueOf(leaver.value()));
    }

    @Test
    void theAbsenceOfAPlayerWhoLeftEveryRosterIsRefused() {
        League league = league();
        PlayerId leaver = league.idOf("a2", "a2 midfielder");
        Absences absences = Absences.none().with(leaver, new Absence(AbsenceCause.INJURED, 3));
        Season season = new Season(league, List.of(), absences);
        season.recordEconomy(openEconomy(league));
        League withoutTheLeaver = leagueWithout(league, leaver);

        assertThatThrownBy(() -> season.recordMarketChange(change(withoutTheLeaver)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("absence names an unknown player")
                .hasMessageContaining(String.valueOf(leaver.value()));
    }

    @Test
    void aContractOfAPlayerOutsideTheRostersIsRefused() {
        League league = league();
        Season season = seasonWithOpenEconomy(league);
        PlayerId stranger = PlayerId.of(league.nextPlayerId() + 1);
        LeagueEconomy economy = openEconomy(league);
        ContractBook withStranger = economy.contracts().with(stranger, new PlayerContract(500, 2));
        LeagueEconomy incoherent = economy.withContracts(withStranger);
        MarketChange change = new MarketChange(league, incoherent, openMarket(), SeasonNegotiations.none(),
                MissedRoundsLedger.EMPTY, List.of());

        assertThatThrownBy(() -> season.recordMarketChange(change))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not in any roster");
    }

    @Test
    void aRosterPlayerWithoutContractIsRefused() {
        League league = league();
        Season season = seasonWithOpenEconomy(league);
        PlayerId sold = league.idOf(USER_TEAM, "a1 defender");
        League moved = moveBetweenRosters(league, sold, "a2");
        LeagueEconomy economy = openEconomy(moved);
        LeagueEconomy withoutContract = economy.withContracts(economy.contracts().without(sold));
        MarketChange change = new MarketChange(moved, withoutContract, openMarket(), SeasonNegotiations.none(),
                MissedRoundsLedger.EMPTY, List.of());

        assertThatThrownBy(() -> season.recordMarketChange(change))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("has no contract");
    }

    @Test
    void aListingOfAPlayerWhoIsNotInTheRosterOfTheClubIsRefused() {
        League league = league();
        Season season = seasonWithOpenEconomy(league);
        PlayerId ofA3 = league.idOf("a3", "a3 forward");
        TransferMarket market = TransferMarket.of(List.of(), List.of(new SaleListing(ofA3, "a4", 100, 0)),
                List.of());
        MarketChange change = new MarketChange(league, openEconomy(league), market, SeasonNegotiations.none(),
                MissedRoundsLedger.EMPTY, List.of());

        assertThatThrownBy(() -> season.recordMarketChange(change))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not in the roster of a4");
    }

    @Test
    void aChangeWithAnotherCalendarIsRefused() {
        League league = league();
        Season season = seasonWithOpenEconomy(league);
        SeasonCalendar otherCalendar = TestSquads.doubleRoundRobinOfFour("a1", "a3", "a2", "a4");
        LeagueGroup first = league.groups().get(0);
        LeagueGroup withOtherCalendar = new LeagueGroup(first.division(), first.index(), first.teams(),
                otherCalendar);
        League changed = new League(7L, List.of(withOtherCalendar, league.groups().get(1)), USER_TEAM,
                league.nextPlayerId());

        assertThatThrownBy(() -> season.recordMarketChange(change(changed)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("keep the id, the calendar and the teams of group A-1");
    }

    @Test
    void aChangeWithAnotherSeedIsRefused() {
        League league = league();
        Season season = seasonWithOpenEconomy(league);
        League changed = new League(8L, league.groups(), USER_TEAM, league.nextPlayerId());

        assertThatThrownBy(() -> season.recordMarketChange(change(changed)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("keep the seed and the user team");
    }

    @Test
    void aChangeWithAnotherUserTeamIsRefused() {
        League league = league();
        Season season = seasonWithOpenEconomy(league);
        League changed = league.withUserTeam("a2");

        assertThatThrownBy(() -> season.recordMarketChange(change(changed)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("keep the seed and the user team");
    }

    @Test
    void aChangeThatLowersThePlayerIdCounterIsRefused() {
        League league = league().withNextPlayerId(40);
        Season season = seasonWithOpenEconomy(league);
        League lowerCounter = league.withNextPlayerId(39);

        assertThatThrownBy(() -> season.recordMarketChange(change(lowerCounter)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("counter must not decrease")
                .hasMessageContaining("40")
                .hasMessageContaining("39");
    }

    @Test
    void aChangeWithoutAnOpenEconomyIsRefused() {
        League league = league();
        Season season = Season.started(league);
        MarketChange change = new MarketChange(league, LeagueEconomy.none(), TransferMarket.none(),
                SeasonNegotiations.none(), MissedRoundsLedger.EMPTY, List.of());

        assertThatThrownBy(() -> season.recordMarketChange(change))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("open economy");
    }

    @Test
    void aNullChangeIsRefused() {
        Season season = seasonWithOpenEconomy(league());

        assertThatNullPointerException().isThrownBy(() -> season.recordMarketChange(null))
                .withMessageContaining("market change must not be null");
    }

    @Test
    void theUserPlayerSoldLeavesTheRememberedLineup() {
        League league = league();
        PlayerId sold = league.idOf(USER_TEAM, "a1 defender");
        PlayerId kept = league.idOf(USER_TEAM, "a1 goalkeeper");
        Player soldPlayer = league.playerOf(sold).orElseThrow();
        Player keptPlayer = league.playerOf(kept).orElseThrow();
        LineupDraft draft = LineupDraft.empty(FOUR_FOUR_TWO, REQUIRED_RESERVES)
                .withLetter(soldPlayer, LineupLetter.DEFENDER)
                .withLetter(keptPlayer, LineupLetter.GOALKEEPER);
        Season season = new Season(league, List.of(), Absences.none(), draft);
        season.recordEconomy(openEconomy(league));
        League moved = moveBetweenRosters(league, sold, "a2");

        season.recordMarketChange(change(moved));

        LineupDraft remembered = season.userLineup().orElseThrow();
        assertThat(remembered.letterOf(soldPlayer)).isEmpty();
        assertThat(remembered.letterOf(keptPlayer)).contains(LineupLetter.GOALKEEPER);
    }

    @Test
    void aRefusedChangeLeavesEveryPartOfTheSeasonInPlace() {
        League league = league();
        Season season = seasonWithOpenEconomy(league);
        PlayerId sold = league.idOf(USER_TEAM, "a1 defender");
        season.recordNegotiations(negotiationsWithAnAttachmentOf(sold));
        LeagueEconomy economyBefore = season.economy();
        SeasonNegotiations negotiationsBefore = season.negotiations();
        League moved = moveBetweenRosters(league, sold, "a2");
        PlayerId ofA3 = league.idOf("a3", "a3 forward");
        TransferMarket wrongHolder = TransferMarket.of(List.of(), List.of(new SaleListing(ofA3, "a4", 100, 0)),
                List.of());
        MarketChange change = new MarketChange(moved, openEconomy(moved), wrongHolder,
                SeasonNegotiations.none(), MissedRoundsLedger.EMPTY, List.of());

        assertThatThrownBy(() -> season.recordMarketChange(change))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(season.league()).isSameAs(league);
        assertThat(season.economy()).isSameAs(economyBefore);
        assertThat(season.market()).isSameAs(TransferMarket.none());
        assertThat(season.negotiations()).isSameAs(negotiationsBefore);
        assertThat(season.missedRounds()).isSameAs(MissedRoundsLedger.EMPTY);
    }

    @Test
    void twoSeasonsDoNotShareTheMarketNorTheLeague() {
        League league = league();
        Season recording = seasonWithOpenEconomy(league);
        Season other = seasonWithOpenEconomy(league);
        PlayerId sold = league.idOf(USER_TEAM, "a1 defender");
        League moved = moveBetweenRosters(league, sold, "a2");

        recording.recordMarketChange(change(moved));

        assertThat(recording.market().isOpen()).isTrue();
        assertThat(other.market().isOpen()).isFalse();
        assertThat(other.league()).isSameAs(league);
    }

    private static TransferMarket marketWithAFreeAgentAndAListingOf(League league, String club, String playerName) {
        PlayerId newcomer = PlayerId.of(league.nextPlayerId());
        Player freeAgentPlayer = RosterSquads.outsider("Free Agent", Role.MIDFIELDER);
        FreeAgent freeAgent = new FreeAgent(newcomer, freeAgentPlayer, 200, 0);
        PlayerId listed = league.idOf(club, playerName);
        SaleListing listing = new SaleListing(listed, club, 100, 0);
        return TransferMarket.of(List.of(freeAgent), List.of(listing), List.of());
    }

    private static TransferMarket openMarket() {
        return TransferMarket.of(List.of(), List.of(), List.of());
    }

    private static MarketChange change(League changed) {
        return change(changed, SeasonNegotiations.none(), MissedRoundsLedger.EMPTY);
    }

    private static MarketChange change(League changed, SeasonNegotiations negotiations, MissedRoundsLedger missed) {
        LeagueEconomy economy = openEconomy(changed);
        return new MarketChange(changed, economy, openMarket(), negotiations, missed, List.of());
    }

    private static SeasonNegotiations negotiationsWithAnAttachmentOf(PlayerId player) {
        AttachmentBook attachments = AttachmentBook.EMPTY.with(player, new Attachment(50, 0));
        return SeasonNegotiations.none().withAttachments(attachments);
    }

    private static Season seasonWithOpenEconomy(League league) {
        Season season = Season.started(league);
        season.recordEconomy(openEconomy(league));
        return season;
    }

    private static Season seasonWithOneClosedRoundAndMissedRounds(League league, Map<PlayerId, Integer> missed) {
        Season season = new Season(league);
        season.closeRound(resultsOfRound(league, 1));
        season.recordEconomy(openEconomy(league));
        season.recordMissedRounds(MissedRoundsLedger.of(missed));
        return season;
    }

    private static LeagueEconomy economyAfterTheSale(League moved) {
        LeagueEconomy economy = openEconomy(moved);
        ClubAccount sellerAfterTheSale = new ClubAccount(ClubSize.MEDIUM, 1500, List.of());
        ClubAccount buyerAfterTheSale = new ClubAccount(ClubSize.MEDIUM, 500, List.of());
        LeagueEconomy withBuyer = economy.withAccount("a2", buyerAfterTheSale);
        return withBuyer.withAccount(USER_TEAM, sellerAfterTheSale);
    }

    private static LeagueEconomy openEconomy(League league) {
        Map<PlayerId, PlayerContract> contracts = new LinkedHashMap<>();
        Map<String, ClubAccount> accounts = new LinkedHashMap<>();
        for (LeagueGroup group : league.groups()) {
            for (LeagueTeam team : group.teams()) {
                accounts.put(team.name(), new ClubAccount(ClubSize.MEDIUM, 1000, List.of()));
                for (PlayerId id : team.playerIds()) {
                    contracts.put(id, new PlayerContract(300, 2));
                }
            }
        }
        return LeagueEconomy.of(ContractBook.of(contracts), accounts);
    }

    private static League moveBetweenRosters(League league, PlayerId id, String toTeam) {
        Player player = league.playerOf(id).orElseThrow();
        String fromTeam = league.teamNameOf(id).orElseThrow();
        LeagueTeam reduced = withoutPlayer(league.teamNamed(fromTeam), id);
        League withoutThePlayer = league.withTeam(reduced);
        LeagueTeam extended = withPlayer(withoutThePlayer.teamNamed(toTeam), player, id);
        return withoutThePlayer.withTeam(extended);
    }

    private static League leagueWithout(League league, PlayerId id) {
        String team = league.teamNameOf(id).orElseThrow();
        LeagueTeam reduced = withoutPlayer(league.teamNamed(team), id);
        return league.withTeam(reduced);
    }

    private static LeagueTeam withoutPlayer(LeagueTeam team, PlayerId id) {
        int position = team.playerIds().indexOf(id);
        List<Player> players = new ArrayList<>(team.squad().players());
        List<PlayerId> ids = new ArrayList<>(team.playerIds());
        players.remove(position);
        ids.remove(position);
        Squad squad = new Squad(team.name(), team.squad().coach(), players);
        return new LeagueTeam(squad, team.tier(), ids);
    }

    private static LeagueTeam withPlayer(LeagueTeam team, Player player, PlayerId id) {
        List<Player> players = new ArrayList<>(team.squad().players());
        List<PlayerId> ids = new ArrayList<>(team.playerIds());
        players.add(player);
        ids.add(id);
        Squad squad = new Squad(team.name(), team.squad().coach(), players);
        return new LeagueTeam(squad, team.tier(), ids);
    }

    private static MatchRatings matchOf(String team, String player) {
        PlayerRating rating = new PlayerRating(team, player, Role.MIDFIELDER, 90, 60);
        return new MatchRatings(List.of(rating), List.of());
    }

    private static List<MatchResult> resultsOfRound(League league, int round) {
        List<MatchResult> results = new ArrayList<>();
        for (LeagueGroup group : league.groups()) {
            for (Fixture fixture : group.calendar().fixturesOf(round)) {
                results.add(new MatchResult(round, fixture.home(), fixture.away(), 1, 0));
            }
        }
        return results;
    }

    private static League league() {
        LeagueGroup first = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        LeagueGroup second = TestSquads.groupOfFour("B", 1, "b1", "b2", "b3", "b4");
        return new League(7L, List.of(first, second), USER_TEAM);
    }
}

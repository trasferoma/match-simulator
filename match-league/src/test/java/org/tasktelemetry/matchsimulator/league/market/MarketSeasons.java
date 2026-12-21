package org.tasktelemetry.matchsimulator.league.market;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.tasktelemetry.matchsimulator.coach.squad.CoachAttributes;
import org.tasktelemetry.matchsimulator.coach.squad.CoachProfile;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.ClubSize;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.RenewalDemandCalculator;
import org.tasktelemetry.matchsimulator.league.economy.ValueProfile;
import org.tasktelemetry.matchsimulator.league.market.lot.MarketLotProfile;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.roster.RosterLimitRule;

final class MarketSeasons {

    static final String USER = "Alpha";
    static final String BRAVO = "Bravo";
    static final String CHARLIE = "Charlie";
    static final String DELTA = "Delta";

    static final int VALUE = 800;
    static final int SALARY = 720;
    static final int OTHER_BALANCE = 3000;
    static final int ROUNDS = 6;
    static final int FREE_AGENT_IDS = 5;
    static final int VETERAN_AGE = 34;

    private static final StarScale SCALE = new StarScale(20, 80);
    private static final int LOWEST_LEVEL = 20;
    private static final int NEUTRAL_GROWTH = 50;
    private static final int CONTRACT_YEARS = 2;
    private static final int COACH_READING = 50;
    private static final long SEED = 21L;
    private static final EconomyProfile ECONOMY = EconomyProfile.defaults();
    private static final MarketProfile MARKET = marketWithNeutralPrices();

    private MarketSeasons() {
    }

    private static MarketProfile marketWithNeutralPrices() {
        MarketProfile defaults = MarketProfile.defaults();
        PriceProfile price = defaults.price();
        PriceProfile neutral = new PriceProfile(1.0, price.freeAgentPercent(), price.userMinimumPercent(),
                price.userMaximumPercent(), price.userStepPercent(), price.bargainBelowPercent(),
                price.minimumPriceThousands(), price.priceBandUpperBoundsThousands());
        return new MarketProfile(neutral, defaults.size(), defaults.computer(), defaults.roster(), defaults.lot());
    }

    static MarketProfile marketWithoutLots() {
        MarketProfile neutralPrices = marketWithNeutralPrices();
        MarketLotProfile noLot = new MarketLotProfile(neutralPrices.lot().roundsBetweenLots(), 0);
        return new MarketProfile(neutralPrices.price(), neutralPrices.size(), neutralPrices.computer(),
                neutralPrices.roster(), noLot);
    }

    static PlayerValuer valuer() {
        Map<Integer, Integer> youthPremium = Map.of(18, 10);
        Map<Integer, Integer> ageDiscount = Map.of(40, -10);
        ValueProfile profile = new ValueProfile(VALUE, VALUE + 4000, youthPremium, ageDiscount, NEUTRAL_GROWTH);
        return PlayerValuer.of(profile, SCALE);
    }

    static RenewalDemandCalculator demandCalculator() {
        return RenewalDemandCalculator.of(ECONOMY.demand(), valuer());
    }

    static TransferPriceRule priceRule() {
        return TransferPriceRule.of(MARKET.price(), valuer());
    }

    static RosterLimitRule rosterRule() {
        return RosterLimitRule.of(MARKET.roster());
    }

    static TransferExecutor executor() {
        return TransferExecutor.of(ECONOMY, demandCalculator(), priceRule());
    }

    static TransferDesk desk() {
        return TransferDesk.of(executor(), rosterRule(), MARKET.price());
    }

    static String nameOf(String team, Role role, int number) {
        return team + " " + role + " " + number;
    }

    static Player playerOf(String name, Role role, int age) {
        int level = LOWEST_LEVEL;
        PlayerAttributes attributes = new PlayerAttributes(level, level, level, level, level, level, level, level,
                level);
        return new Player(name, role, age, attributes);
    }

    static Squad squad(String team, int goalkeepers, int defenders, int midfielders, int forwards) {
        List<Player> players = new ArrayList<>();
        players.addAll(playersOf(team, Role.GOALKEEPER, goalkeepers));
        players.addAll(playersOf(team, Role.DEFENDER, defenders));
        players.addAll(playersOf(team, Role.MIDFIELDER, midfielders));
        players.addAll(playersOf(team, Role.FORWARD, forwards));
        CoachProfile coach = new CoachProfile(team + " coach", new CoachAttributes(COACH_READING));
        return new Squad(team, coach, players);
    }

    static Squad minimumSquad(String team) {
        return squad(team, 2, 6, 6, 4);
    }

    static League league(Squad userSquad, Squad bravoSquad) {
        List<LeagueTeam> teams = List.of(
                new LeagueTeam(userSquad, TeamTier.MEDIUM),
                new LeagueTeam(bravoSquad, TeamTier.MEDIUM),
                new LeagueTeam(minimumSquad(CHARLIE), TeamTier.MEDIUM),
                new LeagueTeam(minimumSquad(DELTA), TeamTier.MEDIUM));
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour(USER, BRAVO, CHARLIE, DELTA);
        LeagueGroup group = new LeagueGroup("A", 1, teams, calendar);
        League numbered = new League(SEED, List.of(group), USER);
        return numbered.withNextPlayerId(numbered.nextPlayerId() + FREE_AGENT_IDS);
    }

    static League standardLeague() {
        return league(minimumSquad(USER), minimumSquad(BRAVO));
    }

    static PlayerId freeAgentId(League league, int number) {
        return PlayerId.of(league.nextPlayerId() - number);
    }

    static Season season(League league, int closedRounds, int userBalance) {
        return season(league, closedRounds, userBalance, Absences.none(), 1);
    }

    static Season season(League league, int closedRounds, int userBalance, int seasonNumber) {
        return season(league, closedRounds, userBalance, Absences.none(), seasonNumber);
    }

    static Season season(League league, int closedRounds, int userBalance, Absences absences) {
        return season(league, closedRounds, userBalance, absences, 1);
    }

    static Season seasonWithoutEconomy(League league) {
        return Season.started(league);
    }

    static LeagueEconomy economy(League league, int userBalance) {
        Map<PlayerId, PlayerContract> contracts = new LinkedHashMap<>();
        Map<String, ClubAccount> accounts = new LinkedHashMap<>();
        for (LeagueTeam team : league.groups().getFirst().teams()) {
            int balance = team.name().equals(USER) ? userBalance : OTHER_BALANCE;
            accounts.put(team.name(), new ClubAccount(ClubSize.MEDIUM, balance, List.of()));
            for (PlayerId id : team.playerIds()) {
                contracts.put(id, new PlayerContract(SALARY, CONTRACT_YEARS));
            }
        }
        return LeagueEconomy.of(ContractBook.of(contracts), accounts);
    }

    static List<List<MatchResult>> closedRoundsOf(League league, int closedRounds) {
        List<List<MatchResult>> rounds = new ArrayList<>();
        for (int round = 1; round <= closedRounds; round++) {
            rounds.add(resultsOfRound(league, round));
        }
        return rounds;
    }

    static void list(Season season, PlayerId id, String club, int percent) {
        SaleListing listing = new SaleListing(id, club, percent, 0);
        TransferMarket withListing = season.market().withListing(listing);
        season.recordMarket(withListing);
    }

    static void addFreeAgent(Season season, PlayerId id, Player player, int referenceSalary) {
        FreeAgent freeAgent = new FreeAgent(id, player, referenceSalary, 0);
        TransferMarket withFreeAgent = season.market().withFreeAgent(freeAgent);
        season.recordMarket(withFreeAgent);
    }

    static int balanceOf(Season season, String team) {
        return season.economy().account(team).balanceThousands();
    }

    private static Season season(League league, int closedRounds, int userBalance, Absences absences,
            int seasonNumber) {
        List<List<MatchResult>> rounds = closedRoundsOf(league, closedRounds);
        Season season = new Season(league, rounds, absences, Cup.none(), seasonNumber, RatingLedger.EMPTY);
        season.recordEconomy(economy(league, userBalance));
        season.recordMarket(TransferMarket.of(List.of(), List.of(), List.of()));
        return season;
    }

    private static List<Player> playersOf(String team, Role role, int count) {
        List<Player> players = new ArrayList<>();
        for (int number = 1; number <= count; number++) {
            String name = nameOf(team, role, number);
            players.add(playerOf(name, role, VETERAN_AGE));
        }
        return players;
    }

    private static List<MatchResult> resultsOfRound(League league, int round) {
        return league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .map(fixture -> new MatchResult(round, fixture.home(), fixture.away(), 0, 0))
                .toList();
    }
}

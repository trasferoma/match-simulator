package org.tasktelemetry.matchsimulator.league.market.computer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.tasktelemetry.matchsimulator.coach.squad.CoachAttributes;
import org.tasktelemetry.matchsimulator.coach.squad.CoachProfile;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.ClubSize;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.DemandProfile;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.PreferredTermRule;
import org.tasktelemetry.matchsimulator.league.economy.RenewalDemandCalculator;
import org.tasktelemetry.matchsimulator.league.economy.ValueProfile;
import org.tasktelemetry.matchsimulator.league.market.FreeAgent;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.market.PriceProfile;
import org.tasktelemetry.matchsimulator.league.market.SaleListing;
import org.tasktelemetry.matchsimulator.league.market.TransferExecutor;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.market.TransferPriceRule;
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

final class ComputerSeasons {

    static final String USER = "Alpha";
    static final String BRAVO = "Bravo";
    static final String CHARLIE = "Charlie";
    static final String DELTA = "Delta";

    static final int FLOOR_LEVEL = 20;
    static final int TWO_STARS_LEVEL = 36;
    static final int THREE_STARS_LEVEL = 50;
    static final int FOUR_STARS_LEVEL = 66;
    static final int FIVE_STARS_LEVEL = 80;
    static final int ADULT_AGE = 30;
    static final int SALARY = 100;
    static final int DEFAULT_BALANCE = 10_000;
    static final int ROUNDS = 6;
    static final int FREE_AGENT_IDS = 12;

    private static final StarScale SCALE = new StarScale(FLOOR_LEVEL, FIVE_STARS_LEVEL);
    private static final int NO_EXCESS_TOLERANCE_PERCENT = 100_000;
    private static final int COACH_READING = 50;
    private static final int CONTRACT_YEARS = 2;
    private static final int FLOOR_VALUE = 600;
    private static final int TOP_VALUE = 3600;
    private static final int YOUTH_AGE = 18;
    private static final int YOUTH_PREMIUM_PERCENT = 10;
    private static final int OLD_AGE = 40;
    private static final int OLD_DISCOUNT_PERCENT = -10;
    private static final int TALENT_WEIGHT = 50;
    private static final long SEED = 31L;

    private ComputerSeasons() {
    }

    static PlayerValuer valuer() {
        Map<Integer, Integer> youthPremium = Map.of(YOUTH_AGE, YOUTH_PREMIUM_PERCENT);
        Map<Integer, Integer> ageDiscount = Map.of(OLD_AGE, OLD_DISCOUNT_PERCENT);
        ValueProfile profile = new ValueProfile(FLOOR_VALUE, TOP_VALUE, youthPremium, ageDiscount, TALENT_WEIGHT);
        return PlayerValuer.of(profile, SCALE);
    }

    static StarRater starRater() {
        return new StarRater(SCALE);
    }

    static EconomyProfile economy() {
        EconomyProfile defaults = EconomyProfile.defaults();
        DemandProfile demand = defaults.demand();
        DemandProfile withoutExcess = new DemandProfile(NO_EXCESS_TOLERANCE_PERCENT, demand.marginPercent(),
                demand.maxCutPercent(), demand.motiveCapPercent(), demand.risingTalentMaxAge(),
                demand.risingTalentMinGrowth(), demand.risingTalentMaxPercent(), demand.winnerPercent(),
                demand.podiumPercent(), demand.longDealMatureAge(), demand.longDealDiscountPercentPerYear(),
                demand.veteranAge(), demand.veteranPercent());
        return new EconomyProfile(defaults.value(), defaults.term(), withoutExcess, defaults.clubs(),
                defaults.revenue(), defaults.renewal());
    }

    static MarketProfile marketWithTurnEvery(int rounds) {
        MarketProfile defaults = MarketProfile.defaults();
        ComputerMarketProfile computer = defaults.computer();
        ComputerMarketProfile withTurn = new ComputerMarketProfile(rounds, computer.reservePercentOfPayroll(),
                computer.maximumListingsPerClub(), computer.startersByRole(),
                computer.replacementSalaryThousandsBySeries());
        return new MarketProfile(defaults.price(), defaults.size(), withTurn, defaults.roster());
    }

    static MarketProfile marketWithPriceMultiplier(double multiplier) {
        MarketProfile defaults = MarketProfile.defaults();
        PriceProfile price = defaults.price();
        PriceProfile pricier = new PriceProfile(multiplier, price.freeAgentPercent(), price.userMinimumPercent(),
                price.userMaximumPercent(), price.userStepPercent(), price.bargainBelowPercent(),
                price.minimumPriceThousands(), price.priceBandUpperBoundsThousands());
        return new MarketProfile(pricier, defaults.size(), defaults.computer(), defaults.roster());
    }

    static TransferPriceRule priceRule(MarketProfile market) {
        return TransferPriceRule.of(market.price(), valuer());
    }

    static TransferExecutor executor(MarketProfile market) {
        EconomyProfile economy = economy();
        PreferredTermRule termRule = PreferredTermRule.of(economy.term(), valuer());
        RenewalDemandCalculator demandCalculator = RenewalDemandCalculator.of(economy.demand(), valuer());
        return TransferExecutor.of(economy, termRule, demandCalculator, priceRule(market));
    }

    static Player player(String name, Role role, int age, int level) {
        PlayerAttributes attributes = new PlayerAttributes(level, level, level, level, level, level, level, level,
                level);
        return new Player(name, role, age, attributes);
    }

    static String nameOf(String team, Role role, int number) {
        return team + " " + role + " " + number;
    }

    static Squad standardSquad(String team, int level) {
        return Roster.of(team)
                .add(Role.GOALKEEPER, 2, level)
                .add(Role.DEFENDER, 8, level)
                .add(Role.MIDFIELDER, 7, level)
                .add(Role.FORWARD, 4, level)
                .squad();
    }

    static League league(Squad user, Squad bravo, Squad charlie, Squad delta) {
        return league(List.of(user, bravo, charlie, delta));
    }

    static League league(List<Squad> squads) {
        List<LeagueTeam> teams = squads.stream()
                .map(squad -> new LeagueTeam(squad, TeamTier.MEDIUM))
                .toList();
        String first = squads.get(0).name();
        String second = squads.get(1).name();
        String third = squads.get(2).name();
        String fourth = squads.get(3).name();
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour(first, second, third, fourth);
        LeagueGroup group = new LeagueGroup("A", 1, teams, calendar);
        League numbered = new League(SEED, List.of(group), USER);
        int counter = numbered.nextPlayerId() + FREE_AGENT_IDS;
        return numbered.withNextPlayerId(counter);
    }

    static PlayerId freeAgentId(League league, int number) {
        return PlayerId.of(league.nextPlayerId() - number);
    }

    static Season season(League league, int closedRounds) {
        Map<String, ClubFinances> noOverrides = Map.of();
        return season(league, closedRounds, noOverrides);
    }

    static Season season(League league, int closedRounds, Map<String, ClubFinances> finances) {
        List<List<MatchResult>> rounds = closedRoundsOf(league, closedRounds);
        Season season = new Season(league, rounds, Absences.none(), Cup.none(), 1, RatingLedger.EMPTY);
        season.recordEconomy(economyOf(league, finances));
        season.recordMarket(TransferMarket.of(List.of(), List.of(), List.of()));
        return season;
    }

    static Map<String, ClubFinances> finances(String team, int balance, int salary) {
        Map<String, ClubFinances> finances = new LinkedHashMap<>();
        finances.put(team, new ClubFinances(balance, salary));
        return finances;
    }

    static PlayerId addFreeAgent(Season season, int number, Player player, int referenceSalary) {
        PlayerId id = freeAgentId(season.league(), number);
        FreeAgent freeAgent = new FreeAgent(id, player, referenceSalary, 0);
        TransferMarket withFreeAgent = season.market().withFreeAgent(freeAgent);
        season.recordMarket(withFreeAgent);
        return id;
    }

    static PlayerId addFreeAgent(Season season, int number, Player player) {
        return addFreeAgent(season, number, player, SALARY);
    }

    static void list(Season season, PlayerId id, String club, int percent, int listedRounds) {
        SaleListing listing = new SaleListing(id, club, percent, listedRounds);
        TransferMarket withListing = season.market().withListing(listing);
        season.recordMarket(withListing);
    }

    static void list(Season season, PlayerId id, String club, int percent) {
        list(season, id, club, percent, 0);
    }

    static int balanceOf(Season season, String team) {
        return season.economy().account(team).balanceThousands();
    }

    record ClubFinances(int balance, int salary) {
    }

    static final class Roster {

        private final String team;
        private final List<Player> players = new ArrayList<>();

        private Roster(String team) {
            this.team = team;
        }

        static Roster of(String team) {
            return new Roster(team);
        }

        Roster add(Role role, int count, int level) {
            return add(role, count, level, ADULT_AGE);
        }

        Roster add(Role role, int count, int level, int age) {
            for (int added = 0; added < count; added++) {
                int number = countOf(role) + 1;
                String name = nameOf(team, role, number);
                players.add(player(name, role, age, level));
            }
            return this;
        }

        Squad squad() {
            CoachProfile coach = new CoachProfile(team + " coach", new CoachAttributes(COACH_READING));
            return new Squad(team, coach, players);
        }

        private int countOf(Role role) {
            return (int) players.stream()
                    .filter(player -> player.role() == role)
                    .count();
        }
    }

    private static LeagueEconomy economyOf(League league, Map<String, ClubFinances> overrides) {
        Map<PlayerId, PlayerContract> contracts = new LinkedHashMap<>();
        Map<String, ClubAccount> accounts = new LinkedHashMap<>();
        ClubFinances defaults = new ClubFinances(DEFAULT_BALANCE, SALARY);
        for (LeagueTeam team : league.groups().getFirst().teams()) {
            ClubFinances finances = overrides.getOrDefault(team.name(), defaults);
            accounts.put(team.name(), new ClubAccount(ClubSize.MEDIUM, finances.balance(), List.of()));
            for (PlayerId id : team.playerIds()) {
                contracts.put(id, new PlayerContract(finances.salary(), CONTRACT_YEARS));
            }
        }
        return LeagueEconomy.of(ContractBook.of(contracts), accounts);
    }

    private static List<List<MatchResult>> closedRoundsOf(League league, int closedRounds) {
        List<List<MatchResult>> rounds = new ArrayList<>();
        for (int round = 1; round <= closedRounds; round++) {
            rounds.add(resultsOfRound(league, round));
        }
        return rounds;
    }

    private static List<MatchResult> resultsOfRound(League league, int round) {
        return league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .map(fixture -> new MatchResult(round, fixture.home(), fixture.away(), 0, 0))
                .toList();
    }
}

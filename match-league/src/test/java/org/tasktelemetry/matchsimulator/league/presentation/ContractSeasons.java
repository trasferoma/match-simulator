package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.FirstSeasonEconomyBuilder;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter;

final class ContractSeasons {

    static final String USER = "Rossi";
    static final String OTHER = "Verdi";
    static final int FIRST_PLAYER = 0;
    static final int ROUNDS_OF_A_GROUP_OF_FOUR = 6;

    private static final long SEED = 2026L;
    private static final int PLAIN_SALARY = 100;
    private static final int FIRST_SEASON = 1;

    private ContractSeasons() {
    }

    static League league() {
        LeagueGroup group = TestSquads.groupOfFour("A", 1, USER, OTHER, "Blu", "Gialli");
        return new League(SEED, List.of(group), USER);
    }

    static League leagueWithUserPlayers(List<Player> players) {
        Squad plainSquad = TestSquads.squad(USER);
        Squad userSquad = new Squad(USER, plainSquad.coach(), players);
        LeagueTeam userTeam = new LeagueTeam(userSquad, TeamTier.MEDIUM);
        List<LeagueTeam> otherTeams = TestSquads.teams(OTHER, "Blu", "Gialli");
        List<LeagueTeam> teams = Stream.concat(Stream.of(userTeam), otherTeams.stream())
                .toList();
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour(USER, OTHER, "Blu", "Gialli");
        LeagueGroup group = new LeagueGroup("A", 1, teams, calendar);
        return new League(SEED, List.of(group), USER);
    }

    static Season startedWithEconomy() {
        return FirstSeasonStarter.standardWithoutMarket().start(league());
    }

    static Season startedWithEconomy(League league) {
        return FirstSeasonStarter.standardWithoutMarket().start(league);
    }

    static Season startedWithoutEconomy() {
        return Season.started(league());
    }

    static int userPayroll(Season season) {
        List<PlayerId> userIds = season.league().teamNamed(USER).playerIds();
        return season.economy().contracts().payrollOf(userIds);
    }

    static Player userPlayer(Season season, int index) {
        return season.league().teamNamed(USER).squad().players().get(index);
    }

    static PlayerId userId(Season season, int index) {
        Player player = userPlayer(season, index);
        return season.league().idOf(USER, player.name());
    }

    static void giveUserPlayerAContract(Season season, int index, PlayerContract contract) {
        PlayerId id = userId(season, index);
        LeagueEconomy economy = season.economy();
        ContractBook book = economy.contracts().with(id, contract);
        season.recordEconomy(economy.withContracts(book));
    }

    static void giveEveryUserPlayerALongContract(Season season) {
        int rosterSize = season.league().teamNamed(USER).squad().players().size();
        for (int index = 0; index < rosterSize; index++) {
            PlayerContract longContract = new PlayerContract(PLAIN_SALARY, PlayerContract.MAX_YEARS);
            giveUserPlayerAContract(season, index, longContract);
        }
    }

    static void giveEveryUserPlayerAContract(Season season, int salaryThousands, int yearsLeft) {
        int rosterSize = season.league().teamNamed(USER).squad().players().size();
        for (int index = 0; index < rosterSize; index++) {
            PlayerContract contract = new PlayerContract(salaryThousands, yearsLeft);
            giveUserPlayerAContract(season, index, contract);
        }
    }

    static void setUserAccount(Season season, int balanceThousands, List<FinancialMovement> movements) {
        LeagueEconomy economy = season.economy();
        ClubAccount opened = economy.account(USER);
        ClubAccount forced = new ClubAccount(opened.size(), balanceThousands, movements);
        season.recordEconomy(economy.withAccount(USER, forced));
    }

    static Season finishedWithEconomy() {
        League league = league();
        List<List<MatchResult>> rounds = IntStream.rangeClosed(1, ROUNDS_OF_A_GROUP_OF_FOUR)
                .mapToObj(round -> goallessDrawsOf(league, round))
                .toList();
        Season season = new Season(league, rounds);
        FirstSeasonEconomyBuilder builder = FirstSeasonStarter.standardEconomyBuilder();
        LeagueEconomy economy = builder.build(league, league.seed(), FIRST_SEASON);
        season.recordEconomy(economy);
        return season;
    }

    private static List<MatchResult> goallessDrawsOf(League league, int round) {
        return league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .map(fixture -> goallessDraw(round, fixture))
                .toList();
    }

    private static MatchResult goallessDraw(int round, Fixture fixture) {
        return new MatchResult(round, fixture.home(), fixture.away(), 0, 0);
    }
}

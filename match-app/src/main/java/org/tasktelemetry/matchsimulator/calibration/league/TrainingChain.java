package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.calibration.league.MoraleReport.StrengthThird;
import org.tasktelemetry.matchsimulator.calibration.league.TrainingChoiceReport.ThirdPoints;
import org.tasktelemetry.matchsimulator.calibration.league.TrainingChoiceReport.TrainingPolicy;
import org.tasktelemetry.matchsimulator.league.cup.UserCupMatch;
import org.tasktelemetry.matchsimulator.league.cup.UserCupMatchFinder;
import org.tasktelemetry.matchsimulator.league.management.SquadStrengthMeter;
import org.tasktelemetry.matchsimulator.league.management.morale.TeamStrengthFactorRule;
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingChoice;
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingChoiceExecutor;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.standings.Standings;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.standings.StandingsRow;
import org.tasktelemetry.matchsimulator.league.transition.NextSeasonStarter;

final class TrainingChain {

    private final int seasonsPerChain;
    private final LeagueSimulator simulator;
    private final TrainingChoiceExecutor executor;
    private final UserCupMatchFinder cupMatchFinder;
    private final NextSeasonStarter starter;
    private final SquadStrengthMeter strengthMeter = new SquadStrengthMeter();
    private final StandingsCalculator standingsCalculator = new StandingsCalculator();

    TrainingChain(int seasonsPerChain, LeagueSimulator simulator, TrainingChoiceExecutor executor,
            UserCupMatchFinder cupMatchFinder, NextSeasonStarter starter) {
        this.seasonsPerChain = seasonsPerChain;
        this.simulator = Objects.requireNonNull(simulator, "simulator must not be null");
        this.executor = Objects.requireNonNull(executor, "executor must not be null");
        this.cupMatchFinder = Objects.requireNonNull(cupMatchFinder, "cup match finder must not be null");
        this.starter = Objects.requireNonNull(starter, "next season starter must not be null");
    }

    static TrainingChain standard(int seasonsPerChain) {
        TeamStrengthFactorRule strengthRule = TeamStrengthFactorRule.standard();
        LeagueSimulator simulator = LeagueSimulator.standard(strengthRule);
        TrainingChoiceExecutor executor = TrainingChoiceExecutor.standard();
        UserCupMatchFinder cupMatchFinder = UserCupMatchFinder.standard();
        NextSeasonStarter starter = NextSeasonStarter.standard();
        return new TrainingChain(seasonsPerChain, simulator, executor, cupMatchFinder, starter);
    }

    ThirdPoints play(League league, TrainingPolicy policy, StrengthThird third) {
        LeagueStrengthThirds strengths = LeagueStrengthThirds.of(league, strengthMeter);
        String userTeamName = strengths.firstTeamIn(third);
        League leagueWithUser = league.withUserTeam(userTeamName);
        Season season = Season.started(leagueWithUser);
        int matches = 0;
        int points = 0;
        for (int seasonNumber = 1; seasonNumber <= seasonsPerChain; seasonNumber++) {
            playSeason(season, policy);
            StandingsRow userRow = userRowOf(season);
            matches += userRow.played();
            points += userRow.points();
            season = starter.startNextSeason(season);
        }
        return new ThirdPoints(third, matches, points);
    }

    void applyPolicy(Season season, TrainingPolicy policy) {
        Optional<TrainingChoice> choice = policy.choice();
        if (choice.isEmpty() || !canChooseNow(season)) {
            return;
        }
        TrainingChoice chosen = choice.get();
        executor.choose(season, chosen);
    }

    private void playSeason(Season season, TrainingPolicy policy) {
        while (!season.isOver()) {
            applyPolicy(season, policy);
            simulator.simulateRound(season);
        }
    }

    private boolean canChooseNow(Season season) {
        return season.canChooseTraining() && !userPlaysAWaitingCupTurn(season);
    }

    private boolean userPlaysAWaitingCupTurn(Season season) {
        Optional<UserCupMatch> waitingMatch = cupMatchFinder.waitingMatchOf(season);
        return waitingMatch.isPresent();
    }

    private StandingsRow userRowOf(Season season) {
        League league = season.league();
        String userTeamName = league.userTeam().orElseThrow();
        LeagueGroup userGroup = groupOf(league, userTeamName);
        Standings standings = standingsCalculator.calculate(season, userGroup);
        return standings.rows().stream()
                .filter(row -> row.teamName().equals(userTeamName))
                .findFirst()
                .orElseThrow();
    }

    private LeagueGroup groupOf(League league, String teamName) {
        return league.groups().stream()
                .filter(group -> group.teamNames().contains(teamName))
                .findFirst()
                .orElseThrow();
    }
}

package org.tasktelemetry.matchsimulator.league.past;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchEngine;
import org.tasktelemetry.matchsimulator.engine.SimulationEngine;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.simulation.MatchRunner;
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter;
import org.tasktelemetry.matchsimulator.league.transition.NextSeasonStarter;

public final class PastSeasonsSimulator {

    private static final int PAST_SEASON_COUNT = 2;

    private final FirstSeasonStarter firstSeasonStarter;
    private final LeagueSimulator simulator;
    private final NextSeasonStarter nextSeasonStarter;
    private final int seasonCount;

    public PastSeasonsSimulator(FirstSeasonStarter firstSeasonStarter, LeagueSimulator simulator,
            NextSeasonStarter nextSeasonStarter, int seasonCount) {
        this.firstSeasonStarter = Objects.requireNonNull(firstSeasonStarter,
                "first season starter must not be null");
        this.simulator = Objects.requireNonNull(simulator, "league simulator must not be null");
        this.nextSeasonStarter = Objects.requireNonNull(nextSeasonStarter, "next season starter must not be null");
        requireAtLeastOneSeason(seasonCount);
        this.seasonCount = seasonCount;
    }

    public static PastSeasonsSimulator standard(MatchRunner runner) {
        EngineConfig engineConfig = EngineConfig.defaults();
        SimulationEngine engine = new MatchEngine(engineConfig);
        LeagueSimulator simulator = LeagueSimulator.standard()
                .playingOn(engine, runner);
        FirstSeasonStarter firstSeasonStarter = FirstSeasonStarter.standard();
        NextSeasonStarter nextSeasonStarter = NextSeasonStarter.standard();
        return new PastSeasonsSimulator(firstSeasonStarter, simulator, nextSeasonStarter, PAST_SEASON_COUNT);
    }

    public Season play(League league, PastProgressListener listener) {
        Objects.requireNonNull(league, "past league must not be null");
        Objects.requireNonNull(listener, "past progress listener must not be null");
        requireNoUserTeam(league);
        Season season = startFirstSeason(league);
        while (season.seasonNumber() <= seasonCount) {
            playToTheEnd(season, listener);
            season = startFollowingSeason(season);
        }
        return season;
    }

    private Season startFirstSeason(League league) {
        return firstSeasonStarter.start(league);
    }

    private void playToTheEnd(Season season, PastProgressListener listener) {
        while (!season.isOver()) {
            simulateRound(season);
            reportProgress(season, listener);
        }
    }

    private void simulateRound(Season season) {
        simulator.simulateRound(season);
    }

    private void reportProgress(Season season, PastProgressListener listener) {
        PastProgress progress = progressOf(season);
        listener.advanced(progress);
    }

    private Season startFollowingSeason(Season finished) {
        return nextSeasonStarter.startNextSeason(finished);
    }

    private PastProgress progressOf(Season season) {
        int playedRounds = season.closedRoundCount();
        int roundCount = playedRounds + season.remainingRoundCount();
        return new PastProgress(season.seasonNumber(), seasonCount, playedRounds, roundCount);
    }

    private static void requireNoUserTeam(League league) {
        if (league.userTeam().isPresent()) {
            throw new IllegalArgumentException("the past is played by the computer: the league must have no user team");
        }
    }

    private static void requireAtLeastOneSeason(int seasonCount) {
        if (seasonCount < 1) {
            throw new IllegalArgumentException("the past needs at least one season, was " + seasonCount);
        }
    }
}

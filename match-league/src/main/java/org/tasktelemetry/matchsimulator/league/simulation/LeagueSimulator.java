package org.tasktelemetry.matchsimulator.league.simulation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchEngine;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.league.model.ExternalMatchResult;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.UserMatchMissingException;
import org.tasktelemetry.matchsimulator.league.seed.MatchSeedDeriver;
import org.tasktelemetry.matchsimulator.live.LiveMatch;
import org.tasktelemetry.matchsimulator.live.MatchObserver;
import org.tasktelemetry.matchsimulator.live.MatchPreparation;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.live.SilentObserver;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.MatchSummaryCalculator;

public final class LeagueSimulator {

    private final MatchPreparation preparation;
    private final LiveMatch liveMatch;
    private final MatchSummaryCalculator summaryCalculator;
    private final MatchSeedDeriver seedDeriver;

    public LeagueSimulator(
            MatchPreparation preparation,
            LiveMatch liveMatch,
            MatchSummaryCalculator summaryCalculator,
            MatchSeedDeriver seedDeriver) {
        this.preparation = Objects.requireNonNull(preparation, "match preparation must not be null");
        this.liveMatch = Objects.requireNonNull(liveMatch, "live match must not be null");
        this.summaryCalculator = Objects.requireNonNull(summaryCalculator, "summary calculator must not be null");
        this.seedDeriver = Objects.requireNonNull(seedDeriver, "seed deriver must not be null");
    }

    public static LeagueSimulator standard() {
        MatchPreparation preparation = MatchPreparation.standard();
        EngineConfig engineConfig = EngineConfig.defaults();
        MatchEngine engine = new MatchEngine(engineConfig);
        LiveMatch liveMatch = new LiveMatch(engine);
        MatchSummaryCalculator summaryCalculator = new MatchSummaryCalculator();
        MatchSeedDeriver seedDeriver = new MatchSeedDeriver();
        return new LeagueSimulator(preparation, liveMatch, summaryCalculator, seedDeriver);
    }

    public MatchResult simulateFixture(League league, int round, Fixture fixture) {
        Objects.requireNonNull(league, "league must not be null");
        Objects.requireNonNull(fixture, "fixture must not be null");
        Squad home = league.teamNamed(fixture.home()).squad();
        Squad away = league.teamNamed(fixture.away()).squad();
        long seed = seedDeriver.seedOf(league.seed(), round, fixture);
        PreparedMatch prepared = preparation.prepare(home, away);
        MatchObserver observer = new SilentObserver();
        List<MatchEvent> events = liveMatch.play(prepared, seed, observer);
        MatchSummary summary = summaryCalculator.summarize(events);
        Score score = summary.officialScore();
        return new MatchResult(round, fixture.home(), fixture.away(), score.home(), score.away());
    }

    public void playRound(Season season, ExternalMatchResult userResult) {
        Objects.requireNonNull(season, "season must not be null");
        requireUserTeam(season);
        int round = season.nextRound();
        Fixture userFixture = userFixtureOf(season);
        requireUserResult(userFixture, userResult);
        MatchResult userMatch = registeredUserMatch(round, userResult);
        List<MatchResult> results = simulateRoundExcept(season, round, userFixture, userMatch);
        season.closeRound(results);
    }

    public void simulateRound(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        int round = season.nextRound();
        List<Fixture> fixtures = fixturesOfRound(season.league(), round);
        List<MatchResult> results = new ArrayList<>();
        for (Fixture fixture : fixtures) {
            MatchResult result = simulateFixture(season.league(), round, fixture);
            results.add(result);
        }
        season.closeRound(results);
    }

    public void simulateSeason(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        requireSeasonNotOver(season);
        while (!season.isOver()) {
            simulateRound(season);
        }
    }

    private List<MatchResult> simulateRoundExcept(Season season, int round, Fixture userFixture,
            MatchResult userMatch) {
        List<Fixture> fixtures = fixturesOfRound(season.league(), round);
        List<MatchResult> results = new ArrayList<>();
        for (Fixture fixture : fixtures) {
            MatchResult result = fixture.equals(userFixture)
                    ? userMatch
                    : simulateFixture(season.league(), round, fixture);
            results.add(result);
        }
        return results;
    }

    private List<Fixture> fixturesOfRound(League league, int round) {
        return league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .toList();
    }

    private void requireSeasonNotOver(Season season) {
        season.nextRound();
    }

    private MatchResult registeredUserMatch(int round, ExternalMatchResult userResult) {
        return new MatchResult(round, userResult.home(), userResult.away(),
                userResult.homeGoals(), userResult.awayGoals());
    }

    private Fixture userFixtureOf(Season season) {
        return season.userFixtureOfNextRound()
                .orElseThrow(() -> new IllegalStateException("the user team has no fixture in the next round"));
    }

    private void requireUserTeam(Season season) {
        if (season.league().userTeam().isEmpty()) {
            throw new IllegalStateException("the league has no user team: the user result cannot be played");
        }
    }

    private void requireUserResult(Fixture userFixture, ExternalMatchResult userResult) {
        if (userResult == null) {
            throw new UserMatchMissingException("the result of the user match " + userFixture + " is missing");
        }
        boolean isUserMatch = userResult.home().equals(userFixture.home())
                && userResult.away().equals(userFixture.away());
        if (!isUserMatch) {
            throw new IllegalArgumentException("the external result " + userResult.home() + " - "
                    + userResult.away() + " is not the user match " + userFixture);
        }
        if (userResult.homeGoals() < 0 || userResult.awayGoals() < 0) {
            throw new IllegalArgumentException("the external result goals must not be negative: "
                    + userResult.homeGoals() + " - " + userResult.awayGoals());
        }
    }
}

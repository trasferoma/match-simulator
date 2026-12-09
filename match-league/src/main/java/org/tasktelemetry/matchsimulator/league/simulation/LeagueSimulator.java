package org.tasktelemetry.matchsimulator.league.simulation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchEngine;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.availability.AbsenceRecorder;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.availability.AvailabilityProfile;
import org.tasktelemetry.matchsimulator.league.availability.TeamIncident;
import org.tasktelemetry.matchsimulator.league.model.ExternalMatchResult;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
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
    private final FixtureSidesAssembler sidesAssembler;
    private final AbsenceRecorder absenceRecorder;
    private final IncidentAttributor incidentAttributor = new IncidentAttributor();

    public LeagueSimulator(
            MatchPreparation preparation,
            LiveMatch liveMatch,
            MatchSummaryCalculator summaryCalculator,
            MatchSeedDeriver seedDeriver,
            FixtureSidesAssembler sidesAssembler,
            AbsenceRecorder absenceRecorder) {
        this.preparation = Objects.requireNonNull(preparation, "match preparation must not be null");
        this.liveMatch = Objects.requireNonNull(liveMatch, "live match must not be null");
        this.summaryCalculator = Objects.requireNonNull(summaryCalculator, "summary calculator must not be null");
        this.seedDeriver = Objects.requireNonNull(seedDeriver, "seed deriver must not be null");
        this.sidesAssembler = Objects.requireNonNull(sidesAssembler, "fixture sides assembler must not be null");
        this.absenceRecorder = Objects.requireNonNull(absenceRecorder, "absence recorder must not be null");
    }

    public static LeagueSimulator standard() {
        MatchPreparation preparation = MatchPreparation.standard();
        EngineConfig engineConfig = EngineConfig.defaults();
        MatchEngine engine = new MatchEngine(engineConfig);
        LiveMatch liveMatch = new LiveMatch(engine);
        MatchSummaryCalculator summaryCalculator = new MatchSummaryCalculator();
        MatchSeedDeriver seedDeriver = new MatchSeedDeriver();
        FixtureSidesAssembler sidesAssembler = FixtureSidesAssembler.standard();
        AvailabilityProfile availabilityProfile = AvailabilityProfile.defaults();
        AbsenceRecorder absenceRecorder = new AbsenceRecorder(availabilityProfile);
        return new LeagueSimulator(preparation, liveMatch, summaryCalculator, seedDeriver, sidesAssembler,
                absenceRecorder);
    }

    public MatchResult simulateFixture(League league, int round, Fixture fixture) {
        Objects.requireNonNull(league, "league must not be null");
        Objects.requireNonNull(fixture, "fixture must not be null");
        Squad home = rosterOf(league, fixture.home());
        Squad away = rosterOf(league, fixture.away());
        long seed = deriveSeed(league, round, fixture);
        PreparedMatch prepared = prepareWithoutAbsences(home, away);
        MatchSummary summary = summarize(prepared, seed);
        return resultOf(round, fixture, summary);
    }

    public SimulatedFixture playFixture(Season season, int round, Fixture fixture) {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(fixture, "fixture must not be null");
        long seed = deriveSeed(season.league(), round, fixture);
        FixtureSides sides = assembleSides(season, round, seed, fixture);
        PreparedMatch prepared = prepare(sides);
        MatchSummary summary = summarize(prepared, seed);
        MatchResult result = resultOf(round, fixture, summary);
        List<TeamIncident> incidents = attributeIncidents(fixture, summary, sides);
        return new SimulatedFixture(result, incidents);
    }

    public void playRound(Season season, ExternalMatchResult userResult) {
        Objects.requireNonNull(season, "season must not be null");
        requireUserTeam(season);
        int round = season.nextRound();
        Fixture userFixture = userFixtureOf(season);
        requireUserResult(userFixture, userResult);
        SimulatedFixture userMatch = registeredUserMatch(round, userResult);
        List<SimulatedFixture> played = playRoundExcept(season, round, userFixture, userMatch);
        closeRound(season, round, played);
    }

    public void simulateRound(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        int round = season.nextRound();
        List<Fixture> fixtures = fixturesOfRound(season.league(), round);
        List<SimulatedFixture> played = new ArrayList<>();
        for (Fixture fixture : fixtures) {
            SimulatedFixture simulated = playFixture(season, round, fixture);
            played.add(simulated);
        }
        closeRound(season, round, played);
    }

    public void simulateSeason(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        requireSeasonNotOver(season);
        while (!season.isOver()) {
            simulateRound(season);
        }
    }

    private List<SimulatedFixture> playRoundExcept(Season season, int round, Fixture userFixture,
            SimulatedFixture userMatch) {
        List<Fixture> fixtures = fixturesOfRound(season.league(), round);
        List<SimulatedFixture> played = new ArrayList<>();
        for (Fixture fixture : fixtures) {
            SimulatedFixture simulated = fixture.equals(userFixture)
                    ? userMatch
                    : playFixture(season, round, fixture);
            played.add(simulated);
        }
        return played;
    }

    private void closeRound(Season season, int round, List<SimulatedFixture> played) {
        List<MatchResult> results = resultsOf(played);
        List<TeamIncident> incidents = incidentsOf(played);
        Absences updatedAbsences = recordAbsences(season, round, incidents);
        closeRoundWith(season, results, updatedAbsences);
    }

    private long deriveSeed(League league, int round, Fixture fixture) {
        return seedDeriver.seedOf(league.seed(), round, fixture);
    }

    private FixtureSides assembleSides(Season season, int round, long seed, Fixture fixture) {
        return sidesAssembler.assemble(season, round, seed, fixture);
    }

    private Absences recordAbsences(Season season, int round, List<TeamIncident> incidents) {
        Absences current = season.absences();
        return absenceRecorder.record(current, round, incidents);
    }

    private void closeRoundWith(Season season, List<MatchResult> results, Absences absences) {
        season.closeRound(results, absences);
    }

    private List<MatchResult> resultsOf(List<SimulatedFixture> played) {
        return played.stream()
                .map(SimulatedFixture::result)
                .toList();
    }

    private List<TeamIncident> incidentsOf(List<SimulatedFixture> played) {
        return played.stream()
                .flatMap(simulated -> simulated.incidents().stream())
                .toList();
    }

    private Squad rosterOf(League league, String teamName) {
        LeagueTeam team = league.teamNamed(teamName);
        return team.squad();
    }

    private PreparedMatch prepareWithoutAbsences(Squad home, Squad away) {
        return preparation.prepare(home, away);
    }

    private PreparedMatch prepare(FixtureSides sides) {
        FixtureSide home = sides.home();
        FixtureSide away = sides.away();
        Squad homeSquad = home.squad();
        Squad awaySquad = away.squad();
        return preparation.prepare(homeSquad, awaySquad, home.selection(), away.selection());
    }

    private MatchSummary summarize(PreparedMatch prepared, long seed) {
        MatchObserver observer = new SilentObserver();
        List<MatchEvent> events = liveMatch.play(prepared, seed, observer);
        return summaryCalculator.summarize(events);
    }

    private MatchResult resultOf(int round, Fixture fixture, MatchSummary summary) {
        Score score = summary.officialScore();
        return new MatchResult(round, fixture.home(), fixture.away(), score.home(), score.away());
    }

    private List<TeamIncident> attributeIncidents(Fixture fixture, MatchSummary summary, FixtureSides sides) {
        List<Player> youth = sides.youth();
        return incidentAttributor.attribute(summary, fixture.home(), fixture.away(), youth);
    }

    private List<Fixture> fixturesOfRound(League league, int round) {
        return league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .toList();
    }

    private void requireSeasonNotOver(Season season) {
        season.nextRound();
    }

    private SimulatedFixture registeredUserMatch(int round, ExternalMatchResult userResult) {
        MatchResult result = new MatchResult(round, userResult.home(), userResult.away(),
                userResult.homeGoals(), userResult.awayGoals());
        return new SimulatedFixture(result, userResult.incidents());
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

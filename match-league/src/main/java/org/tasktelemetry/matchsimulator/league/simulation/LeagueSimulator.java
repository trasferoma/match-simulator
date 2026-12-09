package org.tasktelemetry.matchsimulator.league.simulation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchEngine;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.league.availability.AbsenceRecorder;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.availability.AvailabilityProfile;
import org.tasktelemetry.matchsimulator.league.availability.TeamIncident;
import org.tasktelemetry.matchsimulator.league.cup.CupDraw;
import org.tasktelemetry.matchsimulator.league.cup.CupDrawer;
import org.tasktelemetry.matchsimulator.league.cup.CupTieReader;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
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
import org.tasktelemetry.matchsimulator.summary.MatchRatings;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.MatchSummaryCalculator;

public final class LeagueSimulator {

    private static final List<CupTie> NO_PLAYED_TIES = List.of();

    private final MatchPreparation preparation;
    private final LiveMatch liveMatch;
    private final MatchSummaryCalculator summaryCalculator;
    private final MatchSeedDeriver seedDeriver;
    private final FixtureSidesAssembler sidesAssembler;
    private final AbsenceRecorder absenceRecorder;
    private final CupDrawer cupDrawer;
    private final CupTieReader cupTieReader = CupTieReader.standard();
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
        this.cupDrawer = new CupDrawer(seedDeriver);
    }

    public static LeagueSimulator standard() {
        MatchSummaryCalculator summaryCalculator = new MatchSummaryCalculator();
        return standard(summaryCalculator);
    }

    public static LeagueSimulator standard(MatchSummaryCalculator summaryCalculator) {
        MatchPreparation preparation = MatchPreparation.standard();
        EngineConfig engineConfig = EngineConfig.defaults();
        MatchEngine engine = new MatchEngine(engineConfig);
        LiveMatch liveMatch = new LiveMatch(engine);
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
        PlayedFixture played = playAssembled(round, fixture, seed, sides);
        return played.fixture();
    }

    public void playRound(Season season, ExternalMatchResult userResult) {
        Objects.requireNonNull(season, "season must not be null");
        requireUserTeam(season);
        int round = season.nextRound();
        Fixture userFixture = userFixtureOf(season);
        requireUserResult(userFixture, userResult);
        simulateWaitingCupTurnWithoutTheUser(season);
        SimulatedFixture userMatch = registeredUserMatch(round, userResult);
        List<SimulatedFixture> played = playRoundExcept(season, round, userFixture, userMatch);
        closeRound(season, round, played);
        simulateWaitingCupTurnWithoutTheUser(season);
    }

    public void playCupTurn(Season season, CupTie userTie) {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(userTie, "user cup tie must not be null");
        CupDraw draw = requireWaitingCupDraw(season);
        Fixture userFixture = requireUserFixtureOf(season, draw);
        requireUserTie(userFixture, userTie);
        List<CupTie> playedByTheUser = List.of(userTie);
        closeCupTurn(season, draw, playedByTheUser);
    }

    public InstantRound playRoundInstantly(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        requireSeasonNotOver(season);
        requireUserTeam(season);
        requireUserCupTurnNotWaiting(season);
        int round = season.nextRound();
        Fixture userFixture = userFixtureOf(season);
        PlayedFixture userMatch = playUserFixture(season, round, userFixture);
        simulateWaitingCupTurnWithoutTheUser(season);
        SimulatedFixture userSimulated = userMatch.fixture();
        List<SimulatedFixture> played = playRoundExcept(season, round, userFixture, userSimulated);
        closeRound(season, round, played);
        simulateWaitingCupTurnWithoutTheUser(season);
        return new InstantRound(userSimulated.result(), userMatch.summary());
    }

    public InstantCupTurn playCupTurnInstantly(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        requireUserTeam(season);
        CupDraw draw = requireWaitingCupDraw(season);
        int userTieIndex = requireUserTieIndexOf(season, draw);
        InstantCupTurn userTurn = playUserCupTie(season, draw, userTieIndex);
        List<CupTie> playedByTheUser = List.of(userTurn.userTie());
        closeCupTurn(season, draw, playedByTheUser);
        return userTurn;
    }

    public void simulateRound(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        simulateWaitingCupTurn(season);
        int round = season.nextRound();
        List<Fixture> fixtures = fixturesOfRound(season.league(), round);
        List<SimulatedFixture> played = new ArrayList<>();
        for (Fixture fixture : fixtures) {
            SimulatedFixture simulated = playFixture(season, round, fixture);
            played.add(simulated);
        }
        closeRound(season, round, played);
        simulateWaitingCupTurn(season);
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
        List<MatchRatings> ratings = ratingsOf(played);
        Absences updatedAbsences = recordAbsences(season, round, incidents);
        closeRoundWith(season, results, updatedAbsences, ratings);
    }

    private void simulateWaitingCupTurn(Season season) {
        waitingCupDraw(season)
                .ifPresent(draw -> closeCupTurn(season, draw, NO_PLAYED_TIES));
    }

    private void simulateWaitingCupTurnWithoutTheUser(Season season) {
        waitingCupDraw(season)
                .filter(draw -> userTieIndexOf(season, draw).isEmpty())
                .ifPresent(draw -> closeCupTurn(season, draw, NO_PLAYED_TIES));
    }

    private Optional<CupDraw> waitingCupDraw(Season season) {
        OptionalInt waitingTurn = season.pendingCupTurn();
        if (waitingTurn.isEmpty()) {
            return Optional.empty();
        }
        League league = season.league();
        List<String> survivors = season.cupSurvivors();
        CupDraw draw = cupDrawer.draw(league.seed(), waitingTurn.getAsInt(), survivors);
        return Optional.of(draw);
    }

    private CupDraw requireWaitingCupDraw(Season season) {
        return waitingCupDraw(season)
                .orElseThrow(() -> new IllegalStateException("no cup turn is waiting to be played"));
    }

    private Fixture requireUserFixtureOf(Season season, CupDraw draw) {
        int userTieIndex = requireUserTieIndexOf(season, draw);
        return draw.ties().get(userTieIndex);
    }

    private int requireUserTieIndexOf(Season season, CupDraw draw) {
        OptionalInt userTieIndex = userTieIndexOf(season, draw);
        if (userTieIndex.isEmpty()) {
            throw new IllegalStateException("the user team does not play the waiting cup turn");
        }
        return userTieIndex.getAsInt();
    }

    private void requireUserCupTurnNotWaiting(Season season) {
        boolean userTurnWaiting = waitingCupDraw(season)
                .filter(draw -> userTieIndexOf(season, draw).isPresent())
                .isPresent();
        if (userTurnWaiting) {
            throw new IllegalStateException("the cup turn of the user is waiting: play it before the round");
        }
    }

    private OptionalInt userTieIndexOf(Season season, CupDraw draw) {
        Optional<String> userTeam = season.league().userTeam();
        if (userTeam.isEmpty()) {
            return OptionalInt.empty();
        }
        return draw.tieIndexOf(userTeam.get());
    }

    private void closeCupTurn(Season season, CupDraw draw, List<CupTie> playedTies) {
        List<CupTie> ties = new ArrayList<>();
        for (int tieIndex = 0; tieIndex < draw.ties().size(); tieIndex++) {
            CupTie tie = tieOf(season, draw, tieIndex, playedTies);
            ties.add(tie);
        }
        CupTurnResult result = new CupTurnResult(draw.turn(), ties, draw.byes());
        season.closeCupTurn(result);
    }

    private CupTie tieOf(Season season, CupDraw draw, int tieIndex, List<CupTie> playedTies) {
        Fixture fixture = draw.ties().get(tieIndex);
        Optional<CupTie> played = playedTieOf(fixture, playedTies);
        if (played.isPresent()) {
            return played.get();
        }
        return simulateCupTie(season, draw.turn(), tieIndex, fixture);
    }

    private Optional<CupTie> playedTieOf(Fixture fixture, List<CupTie> playedTies) {
        return playedTies.stream()
                .filter(tie -> tie.home().equals(fixture.home()) && tie.away().equals(fixture.away()))
                .findFirst();
    }

    private CupTie simulateCupTie(Season season, int turn, int tieIndex, Fixture fixture) {
        int round = season.nextRound();
        long seed = seedDeriver.cupSeedOf(season.league().seed(), turn, tieIndex);
        FixtureSides sides = assembleSides(season, round, seed, fixture);
        PreparedMatch prepared = prepare(sides);
        List<MatchEvent> events = playKnockout(prepared, seed);
        return cupTieReader.read(fixture.home(), fixture.away(), events);
    }

    private InstantCupTurn playUserCupTie(Season season, CupDraw draw, int tieIndex) {
        Fixture fixture = draw.ties().get(tieIndex);
        int round = season.nextRound();
        League league = season.league();
        long seed = seedDeriver.cupSeedOf(league.seed(), draw.turn(), tieIndex);
        FixtureSides sides = assembleSides(season, round, seed, fixture);
        requireUserLineupReady(season, fixture, sides);
        PreparedMatch prepared = prepare(sides);
        List<MatchEvent> events = playKnockout(prepared, seed);
        CupTie tie = cupTieReader.read(fixture.home(), fixture.away(), events);
        MatchSummary summary = summarizeKnockout(prepared, events);
        return new InstantCupTurn(tie, summary);
    }

    private PlayedFixture playUserFixture(Season season, int round, Fixture fixture) {
        long seed = deriveSeed(season.league(), round, fixture);
        FixtureSides sides = assembleSides(season, round, seed, fixture);
        requireUserLineupReady(season, fixture, sides);
        return playAssembled(round, fixture, seed, sides);
    }

    private PlayedFixture playAssembled(int round, Fixture fixture, long seed, FixtureSides sides) {
        PreparedMatch prepared = prepare(sides);
        MatchSummary summary = summarize(prepared, seed);
        MatchResult result = resultOf(round, fixture, summary);
        List<TeamIncident> incidents = attributeIncidents(fixture, summary, sides);
        MatchRatings ratings = summary.ratings();
        SimulatedFixture simulated = new SimulatedFixture(result, incidents, ratings);
        return new PlayedFixture(simulated, summary);
    }

    private void requireUserLineupReady(Season season, Fixture fixture, FixtureSides sides) {
        boolean userAtHome = fixture.home().equals(season.league().userTeamName());
        FixtureSide userSide = userAtHome ? sides.home() : sides.away();
        Optional<LineupDraft> rememberedLineup = userSide.selection().humanLineup();
        if (rememberedLineup.isEmpty()) {
            throw new IllegalStateException(
                    "the user lineup is not ready: confirm a lineup with every starter available before playing");
        }
    }

    private List<MatchEvent> playKnockout(PreparedMatch prepared, long seed) {
        MatchObserver observer = new SilentObserver();
        return liveMatch.playKnockout(prepared, seed, observer);
    }

    private void requireUserTie(Fixture userFixture, CupTie userTie) {
        boolean isUserTie = userTie.home().equals(userFixture.home()) && userTie.away().equals(userFixture.away());
        if (!isUserTie) {
            throw new IllegalArgumentException("the cup tie " + userTie.home() + " - " + userTie.away()
                    + " is not the user tie " + userFixture);
        }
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

    private void closeRoundWith(Season season, List<MatchResult> results, Absences absences,
            List<MatchRatings> ratings) {
        season.closeRound(results, absences, ratings);
    }

    private List<MatchRatings> ratingsOf(List<SimulatedFixture> played) {
        return played.stream()
                .map(SimulatedFixture::ratings)
                .toList();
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
        Team home = prepared.home();
        Team away = prepared.away();
        return summaryCalculator.summarize(events, home, away);
    }

    private MatchSummary summarizeKnockout(PreparedMatch prepared, List<MatchEvent> events) {
        Team home = prepared.home();
        Team away = prepared.away();
        return summaryCalculator.summarizeKnockout(events, home, away);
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
        return new SimulatedFixture(result, userResult.incidents(), userResult.ratings());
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

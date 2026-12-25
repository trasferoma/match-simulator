package org.tasktelemetry.matchsimulator.league.simulation;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Supplier;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.MatchEngine;
import org.tasktelemetry.matchsimulator.engine.SimulationEngine;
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
import org.tasktelemetry.matchsimulator.league.economy.DemandProfile;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.EconomyUpdater;
import org.tasktelemetry.matchsimulator.league.economy.InitialContractGenerator;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.PreferredTermRule;
import org.tasktelemetry.matchsimulator.league.economy.RenewalDemandCalculator;
import org.tasktelemetry.matchsimulator.league.economy.ValueProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.management.ManagementApprovalUpdater;
import org.tasktelemetry.matchsimulator.league.management.morale.LeagueMorale;
import org.tasktelemetry.matchsimulator.league.management.morale.MoraleUpdater;
import org.tasktelemetry.matchsimulator.league.management.morale.TeamStrengthFactorRule;
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingStatus;
import org.tasktelemetry.matchsimulator.league.market.MarketPlayerGenerator;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.market.MarketSizeProfile;
import org.tasktelemetry.matchsimulator.league.market.PriceProfile;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.market.TransferExecutor;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.market.TransferPriceRule;
import org.tasktelemetry.matchsimulator.league.market.computer.ComputerMarketProfile;
import org.tasktelemetry.matchsimulator.league.market.computer.ComputerMarketRound;
import org.tasktelemetry.matchsimulator.league.market.computer.ComputerTransferPolicy;
import org.tasktelemetry.matchsimulator.league.market.computer.MarketTurnSchedule;
import org.tasktelemetry.matchsimulator.league.market.lot.MarketLotBuilder;
import org.tasktelemetry.matchsimulator.league.market.lot.MarketLotProfile;
import org.tasktelemetry.matchsimulator.league.market.lot.MarketLotSchedule;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.ExternalMatchResult;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.UserMatchMissingException;
import org.tasktelemetry.matchsimulator.league.presentation.StarScaleDeriver;
import org.tasktelemetry.matchsimulator.league.roster.RosterLimitRule;
import org.tasktelemetry.matchsimulator.league.roster.RosterLimitsProfile;
import org.tasktelemetry.matchsimulator.league.seed.MatchSeedDeriver;
import org.tasktelemetry.matchsimulator.league.transition.MovementProfile;
import org.tasktelemetry.matchsimulator.live.LiveMatch;
import org.tasktelemetry.matchsimulator.live.MatchObserver;
import org.tasktelemetry.matchsimulator.live.MatchPreparation;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.live.SilentObserver;
import org.tasktelemetry.matchsimulator.summary.MatchRatings;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.MatchSummaryCalculator;
import org.tasktelemetry.matchsimulator.summary.MatchTallies;

public final class LeagueSimulator {

    private static final List<CupTie> NO_PLAYED_TIES = List.of();
    private static final List<Transfer> NO_TRANSFERS = List.of();

    private final MatchPreparation preparation;
    private final LiveMatch liveMatch;
    private final MatchSummaryCalculator summaryCalculator;
    private final MatchSeedDeriver seedDeriver;
    private final FixtureSidesAssembler sidesAssembler;
    private final AbsenceRecorder absenceRecorder;
    private final CupDrawer cupDrawer;
    private final ComputerMarketRound marketRound;
    private final MarketLotBuilder lotBuilder;
    private final MatchRunner matchRunner;
    private final CupTieReader cupTieReader = CupTieReader.standard();
    private final IncidentAttributor incidentAttributor = new IncidentAttributor();
    private final ManagementApprovalUpdater approvalUpdater = ManagementApprovalUpdater.standard();
    private final MoraleUpdater moraleUpdater = MoraleUpdater.standard();
    private final EconomyUpdater economyUpdater = standardEconomyUpdater();

    public LeagueSimulator(
            MatchPreparation preparation,
            LiveMatch liveMatch,
            MatchSummaryCalculator summaryCalculator,
            MatchSeedDeriver seedDeriver,
            FixtureSidesAssembler sidesAssembler,
            AbsenceRecorder absenceRecorder) {
        this(preparation, liveMatch, summaryCalculator, seedDeriver, sidesAssembler, absenceRecorder,
                standardMarketRound());
    }

    public LeagueSimulator(
            MatchPreparation preparation,
            LiveMatch liveMatch,
            MatchSummaryCalculator summaryCalculator,
            MatchSeedDeriver seedDeriver,
            FixtureSidesAssembler sidesAssembler,
            AbsenceRecorder absenceRecorder,
            ComputerMarketRound marketRound) {
        this(preparation, liveMatch, summaryCalculator, seedDeriver, sidesAssembler, absenceRecorder, marketRound,
                standardLotBuilder());
    }

    public LeagueSimulator(
            MatchPreparation preparation,
            LiveMatch liveMatch,
            MatchSummaryCalculator summaryCalculator,
            MatchSeedDeriver seedDeriver,
            FixtureSidesAssembler sidesAssembler,
            AbsenceRecorder absenceRecorder,
            ComputerMarketRound marketRound,
            MarketLotBuilder lotBuilder) {
        this.preparation = Objects.requireNonNull(preparation, "match preparation must not be null");
        this.liveMatch = Objects.requireNonNull(liveMatch, "live match must not be null");
        this.summaryCalculator = Objects.requireNonNull(summaryCalculator, "summary calculator must not be null");
        this.seedDeriver = Objects.requireNonNull(seedDeriver, "seed deriver must not be null");
        this.sidesAssembler = Objects.requireNonNull(sidesAssembler, "fixture sides assembler must not be null");
        this.absenceRecorder = Objects.requireNonNull(absenceRecorder, "absence recorder must not be null");
        this.marketRound = Objects.requireNonNull(marketRound, "computer market round must not be null");
        this.lotBuilder = Objects.requireNonNull(lotBuilder, "market lot builder must not be null");
        this.cupDrawer = new CupDrawer(seedDeriver);
        this.matchRunner = MatchRunner.inSequence();
    }

    private LeagueSimulator(LeagueSimulator base, LiveMatch liveMatch, MatchRunner matchRunner) {
        this.preparation = base.preparation;
        this.liveMatch = liveMatch;
        this.summaryCalculator = base.summaryCalculator;
        this.seedDeriver = base.seedDeriver;
        this.sidesAssembler = base.sidesAssembler;
        this.absenceRecorder = base.absenceRecorder;
        this.marketRound = base.marketRound;
        this.lotBuilder = base.lotBuilder;
        this.cupDrawer = base.cupDrawer;
        this.matchRunner = matchRunner;
    }

    public static LeagueSimulator standard() {
        MatchSummaryCalculator summaryCalculator = new MatchSummaryCalculator();
        return standard(summaryCalculator);
    }

    public static LeagueSimulator standard(TeamStrengthFactorRule strengthFactorRule) {
        MatchSummaryCalculator summaryCalculator = new MatchSummaryCalculator();
        MarketProfile marketProfile = MarketProfile.defaults();
        return standard(summaryCalculator, marketProfile, strengthFactorRule);
    }

    public static LeagueSimulator standard(MatchSummaryCalculator summaryCalculator) {
        MarketProfile marketProfile = MarketProfile.defaults();
        return standard(summaryCalculator, marketProfile);
    }

    public static LeagueSimulator standard(MarketProfile marketProfile) {
        Objects.requireNonNull(marketProfile, "market profile must not be null");
        MatchSummaryCalculator summaryCalculator = new MatchSummaryCalculator();
        return standard(summaryCalculator, marketProfile);
    }

    private static LeagueSimulator standard(MatchSummaryCalculator summaryCalculator, MarketProfile marketProfile) {
        TeamStrengthFactorRule strengthFactorRule = TeamStrengthFactorRule.standard();
        return standard(summaryCalculator, marketProfile, strengthFactorRule);
    }

    private static LeagueSimulator standard(MatchSummaryCalculator summaryCalculator, MarketProfile marketProfile,
            TeamStrengthFactorRule strengthFactorRule) {
        MatchPreparation preparation = MatchPreparation.standard();
        EngineConfig engineConfig = EngineConfig.defaults();
        MatchEngine engine = new MatchEngine(engineConfig);
        LiveMatch liveMatch = new LiveMatch(engine);
        MatchSeedDeriver seedDeriver = new MatchSeedDeriver();
        FixtureSidesAssembler sidesAssembler = FixtureSidesAssembler.standard(strengthFactorRule);
        AvailabilityProfile availabilityProfile = AvailabilityProfile.defaults();
        AbsenceRecorder absenceRecorder = new AbsenceRecorder(availabilityProfile);
        ComputerMarketRound marketRound = standardMarketRound(marketProfile);
        MarketLotBuilder lotBuilder = standardLotBuilder(marketProfile);
        return new LeagueSimulator(preparation, liveMatch, summaryCalculator, seedDeriver, sidesAssembler,
                absenceRecorder, marketRound, lotBuilder);
    }

    private static EconomyUpdater standardEconomyUpdater() {
        EconomyProfile economyProfile = EconomyProfile.defaults();
        MovementProfile movementProfile = MovementProfile.defaults();
        int promotedPerBoundary = movementProfile.promotedPerBoundary();
        return EconomyUpdater.of(economyProfile, promotedPerBoundary);
    }

    private static ComputerMarketRound standardMarketRound() {
        MarketProfile marketProfile = MarketProfile.defaults();
        return standardMarketRound(marketProfile);
    }

    private static MarketLotBuilder standardLotBuilder() {
        MarketProfile marketProfile = MarketProfile.defaults();
        return standardLotBuilder(marketProfile);
    }

    private static MarketLotBuilder standardLotBuilder(MarketProfile marketProfile) {
        EconomyProfile economyProfile = EconomyProfile.defaults();
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        StarScaleDeriver scaleDeriver = StarScaleDeriver.standard();
        StarScale scale = scaleDeriver.derive(leagueProfile);
        ValueProfile valueProfile = economyProfile.value();
        PlayerValuer valuer = PlayerValuer.of(valueProfile, scale);
        PreferredTermRule termRule = PreferredTermRule.of(economyProfile.term(), valuer);
        InitialContractGenerator contractGenerator = InitialContractGenerator.of(economyProfile, valuer, termRule);
        MarketSizeProfile sizeProfile = marketProfile.size();
        MarketPlayerGenerator generator = MarketPlayerGenerator.of(sizeProfile, leagueProfile, contractGenerator);
        MarketLotProfile lotProfile = marketProfile.lot();
        MarketLotSchedule schedule = MarketLotSchedule.of(lotProfile);
        return MarketLotBuilder.of(schedule, generator);
    }

    private static ComputerMarketRound standardMarketRound(MarketProfile marketProfile) {
        EconomyProfile economyProfile = EconomyProfile.defaults();
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        StarScaleDeriver scaleDeriver = StarScaleDeriver.standard();
        StarScale scale = scaleDeriver.derive(leagueProfile);
        ValueProfile valueProfile = economyProfile.value();
        DemandProfile demandProfile = economyProfile.demand();
        PriceProfile priceProfile = marketProfile.price();
        RosterLimitsProfile rosterProfile = marketProfile.roster();
        ComputerMarketProfile computerProfile = marketProfile.computer();
        PlayerValuer valuer = PlayerValuer.of(valueProfile, scale);
        RenewalDemandCalculator demandCalculator = RenewalDemandCalculator.of(demandProfile, valuer);
        TransferPriceRule priceRule = TransferPriceRule.of(priceProfile, valuer);
        TransferExecutor executor = TransferExecutor.of(economyProfile, demandCalculator, priceRule);
        RosterLimitRule rosterRule = RosterLimitRule.of(rosterProfile);
        StarRater starRater = new StarRater(scale);
        ComputerTransferPolicy policy = ComputerTransferPolicy.of(marketProfile, valuer, priceRule, rosterRule,
                starRater, executor);
        MarketTurnSchedule schedule = MarketTurnSchedule.of(computerProfile);
        return ComputerMarketRound.of(schedule, policy, executor, rosterRule);
    }

    public LeagueSimulator playingOn(SimulationEngine engine, MatchRunner runner) {
        Objects.requireNonNull(runner, "match runner must not be null");
        LiveMatch engineMatch = new LiveMatch(engine);
        return new LeagueSimulator(this, engineMatch, runner);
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
        Supplier<SimulatedFixture> match = readyFixture(season, round, fixture);
        return match.get();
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

    public void simulateRound(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        simulateWaitingCupTurn(season);
        int round = season.nextRound();
        List<SimulatedFixture> played = playEveryFixture(season, round);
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

    private List<SimulatedFixture> playEveryFixture(Season season, int round) {
        List<Fixture> fixtures = fixturesOfRound(season.league(), round);
        List<Supplier<SimulatedFixture>> matches = fixtures.stream()
                .map(fixture -> readyFixture(season, round, fixture))
                .toList();
        return matchRunner.play(matches);
    }

    private List<SimulatedFixture> playRoundExcept(Season season, int round, Fixture userFixture,
            SimulatedFixture userMatch) {
        List<Fixture> fixtures = fixturesOfRound(season.league(), round);
        List<Supplier<SimulatedFixture>> matches = fixtures.stream()
                .map(fixture -> fixture.equals(userFixture)
                        ? alreadyPlayed(userMatch)
                        : readyFixture(season, round, fixture))
                .toList();
        return matchRunner.play(matches);
    }

    private <T> Supplier<T> alreadyPlayed(T match) {
        return () -> match;
    }

    private Supplier<SimulatedFixture> readyFixture(Season season, int round, Fixture fixture) {
        long seed = deriveSeed(season.league(), round, fixture);
        FixtureSides sides = assembleSides(season, round, seed, fixture);
        PreparedMatch prepared = prepare(sides);
        return () -> playPrepared(round, fixture, seed, sides, prepared);
    }

    private void closeRound(Season season, int round, List<SimulatedFixture> played) {
        List<MatchResult> results = resultsOf(played);
        List<TeamIncident> incidents = incidentsOf(played);
        List<MatchRatings> ratings = ratingsOf(played);
        List<MatchTallies> tallies = talliesOf(played);
        Absences updatedAbsences = recordAbsences(season, round, incidents);
        closeRoundWith(season, results, updatedAbsences, ratings, tallies);
        forgetLastTransfers(season);
        updateEconomyAfterRound(season);
        moveComputerClubsOnTheMarket(season);
        updateApprovalAfterRound(season);
        updateMoraleAfterRound(season);
        consumeTrainingAfterRound(season, results);
    }

    private void simulateWaitingCupTurn(Season season) {
        waitingCupDraw(season)
                .ifPresent(draw -> closeCupTurn(season, draw, NO_PLAYED_TIES));
    }

    public void simulateWaitingCupTurnWithoutTheUser(Season season) {
        Objects.requireNonNull(season, "season must not be null");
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

    private OptionalInt userTieIndexOf(Season season, CupDraw draw) {
        Optional<String> userTeam = season.league().userTeam();
        if (userTeam.isEmpty()) {
            return OptionalInt.empty();
        }
        return draw.tieIndexOf(userTeam.get());
    }

    private void closeCupTurn(Season season, CupDraw draw, List<CupTie> playedTies) {
        List<CupTie> ties = playTies(season, draw, playedTies);
        CupTurnResult result = new CupTurnResult(draw.turn(), ties, draw.byes());
        season.closeCupTurn(result);
        updateApprovalAfterCupTurn(season);
        updateMoraleAfterCupTurn(season);
        consumeTrainingAfterCupTurn(season, draw);
    }

    private List<CupTie> playTies(Season season, CupDraw draw, List<CupTie> playedTies) {
        int tieCount = draw.ties().size();
        List<Supplier<CupTie>> matches = IntStream.range(0, tieCount)
                .mapToObj(tieIndex -> readyTie(season, draw, tieIndex, playedTies))
                .toList();
        return matchRunner.play(matches);
    }

    private Supplier<CupTie> readyTie(Season season, CupDraw draw, int tieIndex, List<CupTie> playedTies) {
        Fixture fixture = draw.ties().get(tieIndex);
        Optional<CupTie> played = playedTieOf(fixture, playedTies);
        if (played.isPresent()) {
            return alreadyPlayed(played.get());
        }
        return readySimulatedTie(season, draw.turn(), tieIndex, fixture);
    }

    private Optional<CupTie> playedTieOf(Fixture fixture, List<CupTie> playedTies) {
        return playedTies.stream()
                .filter(tie -> tie.home().equals(fixture.home()) && tie.away().equals(fixture.away()))
                .findFirst();
    }

    private Supplier<CupTie> readySimulatedTie(Season season, int turn, int tieIndex, Fixture fixture) {
        int round = season.nextRound();
        long seed = seedDeriver.cupSeedOf(season.league().seed(), turn, tieIndex);
        FixtureSides sides = assembleSides(season, round, seed, fixture);
        PreparedMatch prepared = prepare(sides);
        return () -> playTie(fixture, prepared, seed);
    }

    private CupTie playTie(Fixture fixture, PreparedMatch prepared, long seed) {
        List<MatchEvent> events = playKnockout(prepared, seed);
        return cupTieReader.read(fixture.home(), fixture.away(), events);
    }

    private SimulatedFixture playPrepared(int round, Fixture fixture, long seed, FixtureSides sides,
            PreparedMatch prepared) {
        MatchSummary summary = summarize(prepared, seed);
        MatchResult result = resultOf(round, fixture, summary);
        List<TeamIncident> incidents = attributeIncidents(fixture, summary, sides);
        MatchRatings ratings = summary.ratings();
        MatchTallies tallies = summary.tallies();
        return new SimulatedFixture(result, incidents, ratings, tallies);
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
        League league = season.league();
        Absences current = season.absences();
        return absenceRecorder.record(league, current, round, incidents);
    }

    private void closeRoundWith(Season season, List<MatchResult> results, Absences absences,
            List<MatchRatings> ratings, List<MatchTallies> tallies) {
        season.closeRound(results, absences, ratings, tallies);
    }

    private void updateEconomyAfterRound(Season season) {
        if (!season.economy().isOpen()) {
            return;
        }
        LeagueEconomy economy = economyUpdater.afterRound(season);
        season.recordEconomy(economy);
    }

    private void forgetLastTransfers(Season season) {
        TransferMarket market = season.market();
        if (!market.isOpen()) {
            return;
        }
        TransferMarket withoutLastTransfers = market.withLastTransfers(NO_TRANSFERS);
        season.recordMarket(withoutLastTransfers);
    }

    private void moveComputerClubsOnTheMarket(Season season) {
        if (!season.market().isOpen() || season.isOver()) {
            return;
        }
        marketRound.afterRound(season);
        lotBuilder.afterRound(season);
    }

    private void updateApprovalAfterRound(Season season) {
        if (!hasUserTeam(season)) {
            return;
        }
        ManagementApproval approval = approvalUpdater.afterRound(season);
        season.recordManagementApproval(approval);
    }

    private void updateApprovalAfterCupTurn(Season season) {
        if (!hasUserTeam(season)) {
            return;
        }
        ManagementApproval approval = approvalUpdater.afterCupTurn(season);
        season.recordManagementApproval(approval);
    }

    private void updateMoraleAfterRound(Season season) {
        LeagueMorale morale = moraleUpdater.afterRound(season);
        season.recordMorale(morale);
    }

    private void updateMoraleAfterCupTurn(Season season) {
        LeagueMorale morale = moraleUpdater.afterCupTurn(season);
        season.recordMorale(morale);
    }

    private void consumeTrainingAfterRound(Season season, List<MatchResult> results) {
        if (!userPlayedOneOf(season, results)) {
            return;
        }
        consumeTrainingAfterUserMatch(season);
    }

    private void consumeTrainingAfterCupTurn(Season season, CupDraw draw) {
        if (userTieIndexOf(season, draw).isEmpty()) {
            return;
        }
        consumeTrainingAfterUserMatch(season);
    }

    private void consumeTrainingAfterUserMatch(Season season) {
        TrainingStatus training = season.training();
        TrainingStatus afterMatch = training.afterUserMatch();
        season.recordTraining(afterMatch);
    }

    private boolean userPlayedOneOf(Season season, List<MatchResult> results) {
        Optional<String> userTeam = season.league().userTeam();
        if (userTeam.isEmpty()) {
            return false;
        }
        String userTeamName = userTeam.get();
        return results.stream()
                .anyMatch(result -> result.home().equals(userTeamName) || result.away().equals(userTeamName));
    }

    private boolean hasUserTeam(Season season) {
        return season.league().userTeam().isPresent();
    }

    private List<MatchRatings> ratingsOf(List<SimulatedFixture> played) {
        return played.stream()
                .map(SimulatedFixture::ratings)
                .toList();
    }

    private List<MatchTallies> talliesOf(List<SimulatedFixture> played) {
        return played.stream()
                .map(SimulatedFixture::tallies)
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
        return new SimulatedFixture(result, userResult.incidents(), userResult.ratings(), userResult.tallies());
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

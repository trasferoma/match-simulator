package org.tasktelemetry.matchsimulator.engine.agents;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchFormat;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.PlayableMatch;
import org.tasktelemetry.matchsimulator.engine.SimulationEngine;
import org.tasktelemetry.matchsimulator.engine.agents.ability.AbilitySheet;
import org.tasktelemetry.matchsimulator.engine.agents.ability.AbilityAssessor;
import org.tasktelemetry.matchsimulator.engine.agents.ball.BallContest;
import org.tasktelemetry.matchsimulator.engine.agents.ball.BallInPlay;
import org.tasktelemetry.matchsimulator.engine.agents.ball.BallChaser;
import org.tasktelemetry.matchsimulator.engine.agents.ball.FlightResolver;
import org.tasktelemetry.matchsimulator.engine.agents.ball.Kicker;
import org.tasktelemetry.matchsimulator.engine.agents.ball.OffsideLine;
import org.tasktelemetry.matchsimulator.engine.agents.ball.OutOfPlayRule;
import org.tasktelemetry.matchsimulator.engine.agents.ball.RestartRunner;
import org.tasktelemetry.matchsimulator.engine.agents.decision.CarrierDecider;
import org.tasktelemetry.matchsimulator.engine.agents.decision.DecisionContext;
import org.tasktelemetry.matchsimulator.engine.agents.decision.FreeKickDecider;
import org.tasktelemetry.matchsimulator.engine.agents.decision.PitchReader;
import org.tasktelemetry.matchsimulator.engine.agents.decision.SupportRunPlanner;
import org.tasktelemetry.matchsimulator.engine.agents.duel.TakeOnResolver;
import org.tasktelemetry.matchsimulator.engine.agents.event.AgentEventRecorder;
import org.tasktelemetry.matchsimulator.engine.agents.event.DurationLedger;
import org.tasktelemetry.matchsimulator.engine.agents.event.MotionBroadcaster;
import org.tasktelemetry.matchsimulator.engine.agents.event.PhaseTracker;
import org.tasktelemetry.matchsimulator.engine.agents.energy.RunningEnergy;
import org.tasktelemetry.matchsimulator.engine.agents.event.ZoneLocator;
import org.tasktelemetry.matchsimulator.engine.agents.intervention.InterventionHandler;
import org.tasktelemetry.matchsimulator.engine.agents.intervention.InterventionRules;
import org.tasktelemetry.matchsimulator.engine.agents.movement.BackLineRule;
import org.tasktelemetry.matchsimulator.engine.agents.movement.DefensiveTasks;
import org.tasktelemetry.matchsimulator.engine.agents.movement.FormationSpots;
import org.tasktelemetry.matchsimulator.engine.agents.movement.OffBallPacer;
import org.tasktelemetry.matchsimulator.engine.agents.movement.PlayerMotion;
import org.tasktelemetry.matchsimulator.engine.agents.movement.ProximityRanking;
import org.tasktelemetry.matchsimulator.engine.agents.movement.SpotHoldingRule;
import org.tasktelemetry.matchsimulator.engine.agents.movement.TeamBlock;
import org.tasktelemetry.matchsimulator.engine.agents.movement.TransitionTimer;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.agents.rules.CelebrationDirector;
import org.tasktelemetry.matchsimulator.engine.agents.rules.celebration.ChoreographyPicker;
import org.tasktelemetry.matchsimulator.engine.agents.rules.celebration.SeededChoreographyPicker;
import org.tasktelemetry.matchsimulator.engine.agents.rules.FoulJudge;
import org.tasktelemetry.matchsimulator.engine.agents.rules.FoulSanctioner;
import org.tasktelemetry.matchsimulator.engine.agents.rules.InjuryHandler;
import org.tasktelemetry.matchsimulator.engine.agents.rules.InjuryJudge;
import org.tasktelemetry.matchsimulator.engine.agents.rules.LineupChanger;
import org.tasktelemetry.matchsimulator.engine.agents.rules.MatchSchedule;
import org.tasktelemetry.matchsimulator.engine.agents.rules.PlayerExchange;
import org.tasktelemetry.matchsimulator.engine.agents.rules.RestartPlacer;
import org.tasktelemetry.matchsimulator.engine.agents.rules.RestartTakerPicker;
import org.tasktelemetry.matchsimulator.engine.agents.rules.ShootoutRunner;
import org.tasktelemetry.matchsimulator.engine.agents.shot.KeeperPositioner;
import org.tasktelemetry.matchsimulator.engine.agents.shot.ShotTaker;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.GamePlanCatalog;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.SidePlans;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.config.agents.AgentEngineConfig;
import org.tasktelemetry.matchsimulator.engine.knockout.ShootoutResolver;
import org.tasktelemetry.matchsimulator.engine.motion.MotionListener;
import org.tasktelemetry.matchsimulator.engine.resolution.OutOfPositionPenalty;
import org.tasktelemetry.matchsimulator.engine.resolution.fatigue.FatiguePenalty;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.DismissalResolver;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.FormationChangeRule;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.InjuryResolver;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.InjurySubstitution;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.LineupRepair;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.MinimumPlayersRule;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.SectorMoveRule;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.VoluntarySubstitutionRule;
import org.tasktelemetry.matchsimulator.engine.resolution.stoppage.StoppageTime;
import org.tasktelemetry.matchsimulator.engine.state.TeamOnPitch;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

public final class AgentMatchEngine implements SimulationEngine {

    private record Squads(PitchAgents agents, AbilitySheet abilities, AbilityAssessor assessor, SidePlans plans) {
    }

    private final EngineConfig rules;
    private final AgentEngineConfig config;
    private final MotionListener listener;

    public AgentMatchEngine(EngineConfig rules, AgentEngineConfig config) {
        this.rules = Objects.requireNonNull(rules, "engine rules must not be null");
        this.config = Objects.requireNonNull(config, "agent engine configuration must not be null");
        this.listener = null;
    }

    private AgentMatchEngine(EngineConfig rules, AgentEngineConfig config, MotionListener listener) {
        this.rules = rules;
        this.config = config;
        this.listener = listener;
    }

    public AgentMatchEngine watchedBy(MotionListener watcher) {
        Objects.requireNonNull(watcher, "motion listener must not be null");
        return new AgentMatchEngine(rules, config, watcher);
    }

    @Override
    public PlayableMatch start(Team home, Team away, long seed) {
        return startWithFormat(home, away, seed, MatchFormat.REGULAR);
    }

    @Override
    public PlayableMatch startKnockout(Team home, Team away, long seed) {
        return startWithFormat(home, away, seed, MatchFormat.KNOCKOUT);
    }

    private PlayableMatch startWithFormat(Team home, Team away, long seed, MatchFormat format) {
        Objects.requireNonNull(home, "home team must not be null");
        Objects.requireNonNull(away, "away team must not be null");
        MatchRandom random = new MatchRandom(seed);
        PitchGeometry geometry = new PitchGeometry(config.pitchLength(), config.pitchWidth());
        PitchAgents agents = new PitchAgents();
        AbilitySheet abilities = new AbilitySheet();
        OutOfPositionPenalty outOfPosition = new OutOfPositionPenalty(rules.lineup().outOfPositionMultiplier());
        FatiguePenalty fatiguePenalty = new FatiguePenalty(rules.fatigue());
        AbilityAssessor assessor = new AbilityAssessor(abilities, rules.homeAdvantage(), outOfPosition,
                fatiguePenalty);
        TeamOnPitch homeOnPitch = field(agents, assessor, home, MatchSide.HOME);
        TeamOnPitch awayOnPitch = field(agents, assessor, away, MatchSide.AWAY);
        GamePlanCatalog catalog = new GamePlanCatalog(config.plans());
        SidePlans plans = new SidePlans(catalog, homeOnPitch, awayOnPitch);
        Squads squads = new Squads(agents, abilities, assessor, plans);
        return assemble(squads, geometry, random, format);
    }

    private TeamOnPitch field(PitchAgents agents, AbilityAssessor assessor, Team team, MatchSide side) {
        TeamOnPitch onPitch = TeamOnPitch.startingWith(team);
        for (Player player : onPitch.players()) {
            Role sector = onPitch.roleOf(player);
            PitchAgents.Agent agent = agents.add(player, side, sector, 0, 0);
            assessor.assess(agent, onPitch);
        }
        FormationSpots spots = new FormationSpots(config.block());
        spots.assign(agents, side);
        return onPitch;
    }

    private AgentMatch assemble(Squads squads, PitchGeometry geometry, MatchRandom random, MatchFormat format) {
        PitchAgents agents = squads.agents();
        AbilitySheet abilities = squads.abilities();
        SidePlans plans = squads.plans();
        double stepSeconds = config.stepSeconds();
        TransitionTimer transitions = new TransitionTimer(config.defence().transition(), stepSeconds, plans);
        BallInPlay ball = new BallInPlay(transitions, config.ball().flight(), stepSeconds);
        ZoneLocator locator = new ZoneLocator(geometry, config.ball().recording());
        PhaseTracker phases = new PhaseTracker(transitions);
        DurationLedger ledger = new DurationLedger(stepSeconds, config.clockPace());
        MotionBroadcaster broadcaster = broadcasterFor(agents, ball);
        AgentEventRecorder recorder = new AgentEventRecorder(locator, ball, phases, ledger, broadcaster);
        ProximityRanking ranking = new ProximityRanking(random, config.movement().tieToleranceMetres());
        PlayerMotion motion = new PlayerMotion(config.movement(), geometry, stepSeconds);
        OffsideLine offsideLine = new OffsideLine(geometry);
        PitchReader reader = new PitchReader(geometry, config.decision());
        DecisionContext context = new DecisionContext(geometry, reader, abilities, random, plans);
        ShotTaker shots = new ShotTaker(config.chance(), rules.shot(), context);
        CarrierDecider.Finishing finishing = new CarrierDecider.Finishing(shots, config.chance().shooting());
        CarrierDecider decider = new CarrierDecider(config.decision(), config.carry(), context, finishing, motion,
                transitions);
        OutOfPlayRule outOfPlay = new OutOfPlayRule(geometry, config.restart().spots());
        RestartTakerPicker takers = new RestartTakerPicker(geometry, ranking, abilities);
        BackLineRule backLine = new BackLineRule(geometry, config.block(), plans);
        RestartPlacer placer = new RestartPlacer(geometry, config.restart(), ranking, motion, backLine,
                offsideLine);
        ChoreographyPicker choreographies = new SeededChoreographyPicker(geometry, config.restart().celebration(),
                stepSeconds, random);
        CelebrationDirector celebrations = new CelebrationDirector(choreographies, config.restart(), motion,
                stepSeconds);
        RestartRunner.Staff restartStaff = new RestartRunner.Staff(takers, placer, celebrations);
        RestartRunner restarts = new RestartRunner(geometry, config.restart(), restartStaff, ball, phases);
        BallContest contest = new BallContest(config.ball(), abilities, ranking, random);
        Kicker kicker = new Kicker(config.ball().flight(), config.chance().shooting(), offsideLine, abilities,
                random, geometry);
        FlightResolver.Referee referee = new FlightResolver.Referee(recorder, phases, restarts, outOfPlay, locator);
        FlightResolver.Actors actors = new FlightResolver.Actors(contest, kicker, shots, ranking, random);
        FlightResolver flights = new FlightResolver(geometry, config.ball(), rules.shot(), referee, actors);
        TakeOnResolver takeOns = new TakeOnResolver(config.takeOn(), context, ranking, motion);
        FreeKickDecider freeKicks = new FreeKickDecider(config.restart().freeKick(), context);
        FoulJudge judge = new FoulJudge(config.fouls(), config.restart().spots(), context, locator);
        FormationSpots spots = new FormationSpots(config.block());
        MinimumPlayersRule minimumPlayers = new MinimumPlayersRule();
        PlayerExchange exchange = new PlayerExchange(ball, restarts, takeOns, decider, geometry);
        LineupChanger changer = new LineupChanger(plans, squads.assessor(), spots, recorder, exchange);
        LineupRepair repair = new LineupRepair(rules.lineup());
        FoulSanctioner.Dismissals dismissals = dismissals(minimumPlayers, repair);
        FoulSanctioner fouls = new FoulSanctioner(judge, plans, recorder, restarts, changer, dismissals);
        InjuryJudge injuryJudge = new InjuryJudge(config.injuries(), rules.injury(), context, stepSeconds);
        InjuryHandler.Rules injuryRules = injuryRules(minimumPlayers, repair, random);
        InjuryHandler.Play play = new InjuryHandler.Play(ball, restarts);
        InjuryHandler injuries = new InjuryHandler(injuryJudge, injuryRules, plans, recorder, changer, play);
        CarrierActionExecutor.Tools tools = new CarrierActionExecutor.Tools(decider, takeOns, kicker, shots, restarts,
                freeKicks, fouls, injuries);
        CarrierActionExecutor carrierActions = new CarrierActionExecutor(ball, recorder, phases, tools);
        BallChaser chaser = new BallChaser(geometry, config.ball(), ranking, motion);
        KeeperPositioner keepers = new KeeperPositioner(geometry, config.chance().keeper());
        TeamBlock homeBlock = new TeamBlock(MatchSide.HOME, geometry, config.block(), stepSeconds, plans);
        TeamBlock awayBlock = new TeamBlock(MatchSide.AWAY, geometry, config.block(), stepSeconds, plans);
        SpotHoldingRule spotHolding = new SpotHoldingRule(config.block());
        DefensiveTasks defence = new DefensiveTasks(config.defence(), geometry, ranking, transitions, plans,
                stepSeconds);
        SupportRunPlanner supportRuns = new SupportRunPlanner(config.decision().support(), context, offsideLine,
                transitions, motion);
        OffBallPacer offBallPacer = new OffBallPacer(config.movement(), plans);
        AgentMatch.State state = new AgentMatch.State(agents, ball, recorder, transitions);
        AgentMatch.Shape shape = new AgentMatch.Shape(homeBlock, awayBlock, offsideLine, spotHolding, defence,
                supportRuns, offBallPacer);
        AgentMatch.BallActors ballActors = new AgentMatch.BallActors(decider, chaser, flights, restarts, keepers,
                takeOns, carrierActions);
        StoppageTime stoppage = new StoppageTime(rules.stoppage());
        MatchSchedule schedule = new MatchSchedule(format, rules.knockout(), stoppage);
        AgentMatch.Ground ground = new AgentMatch.Ground(geometry, motion, locator,
                config.ball().recording().circulationSeconds(), schedule);
        VoluntarySubstitutionRule substitutions = new VoluntarySubstitutionRule(rules.lineup());
        SectorMoveRule sectorMoves = new SectorMoveRule();
        FormationChangeRule formationChanges = new FormationChangeRule();
        InterventionRules interventionRules = new InterventionRules(substitutions, sectorMoves, formationChanges);
        InterventionHandler interventions = new InterventionHandler(interventionRules, plans, recorder, changer);
        RunningEnergy energy = new RunningEnergy(config.energy(), rules.fatigue(), plans, squads.assessor(),
                stepSeconds);
        ShootoutResolver shootoutResolver = new ShootoutResolver(rules.knockout(), random);
        ShootoutRunner.Stage stage = new ShootoutRunner.Stage(ball, phases, placer);
        int kicksPerSide = rules.knockout().kicksPerSide();
        ShootoutRunner shootout = new ShootoutRunner(shootoutResolver, kicksPerSide, plans, recorder, stage);
        AgentMatch.Management management = new AgentMatch.Management(interventions, energy, injuries, shootout);
        return new AgentMatch(state, shape, ballActors, ground, management);
    }

    private InjuryHandler.Rules injuryRules(MinimumPlayersRule minimumPlayers, LineupRepair repair,
            MatchRandom random) {
        InjurySubstitution substitution = new InjurySubstitution(rules.lineup());
        InjuryResolver resolver = new InjuryResolver(rules.injury(), random, substitution, minimumPlayers, repair,
                rules.playStyles());
        return new InjuryHandler.Rules(resolver, minimumPlayers);
    }

    private FoulSanctioner.Dismissals dismissals(MinimumPlayersRule minimumPlayers, LineupRepair repair) {
        DismissalResolver resolver = new DismissalResolver(minimumPlayers, repair);
        return new FoulSanctioner.Dismissals(resolver, minimumPlayers);
    }

    private MotionBroadcaster broadcasterFor(PitchAgents agents, BallInPlay ball) {
        int frameSteps = config.ball().recording().frameSteps();
        if (listener == null) {
            return MotionBroadcaster.silent(agents, ball, frameSteps, config.stepSeconds());
        }
        return MotionBroadcaster.to(listener, agents, ball, frameSteps, config.stepSeconds());
    }
}

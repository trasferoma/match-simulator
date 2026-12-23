package org.tasktelemetry.matchsimulator.engine;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.config.ShotConfig;
import org.tasktelemetry.matchsimulator.engine.knockout.ShootoutResolver;
import org.tasktelemetry.matchsimulator.engine.pitch.PitchLayout;
import org.tasktelemetry.matchsimulator.engine.resolution.CounterAttackResolver;
import org.tasktelemetry.matchsimulator.engine.resolution.Matchups;
import org.tasktelemetry.matchsimulator.engine.resolution.OutOfPositionPenalty;
import org.tasktelemetry.matchsimulator.engine.resolution.PlayerPicker;
import org.tasktelemetry.matchsimulator.engine.resolution.PossessionActionResolver;
import org.tasktelemetry.matchsimulator.engine.resolution.ZonePresence;
import org.tasktelemetry.matchsimulator.engine.resolution.fatigue.EnergyDrain;
import org.tasktelemetry.matchsimulator.engine.resolution.fatigue.FatiguePenalty;
import org.tasktelemetry.matchsimulator.engine.resolution.fatigue.HalfTimeRecovery;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.DismissalResolver;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.FormationChangeRule;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.InjuryResolver;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.InjurySubstitution;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.LineupRepair;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.MinimumPlayersRule;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.SectorMoveRule;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.StyleChangeRule;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.SubstitutionTimer;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.VoluntarySubstitutionRule;
import org.tasktelemetry.matchsimulator.engine.resolution.shot.CrossResolver;
import org.tasktelemetry.matchsimulator.engine.resolution.shot.ExpectedGoalsModel;
import org.tasktelemetry.matchsimulator.engine.resolution.shot.ShotQualityScale;
import org.tasktelemetry.matchsimulator.engine.resolution.shot.ShotResolver;
import org.tasktelemetry.matchsimulator.engine.resolution.stoppage.FoulResolver;
import org.tasktelemetry.matchsimulator.engine.resolution.stoppage.OffsideRule;
import org.tasktelemetry.matchsimulator.engine.resolution.stoppage.SetPieceResolver;
import org.tasktelemetry.matchsimulator.engine.resolution.stoppage.StoppageTime;
import org.tasktelemetry.matchsimulator.engine.state.TeamOnPitch;
import org.tasktelemetry.matchsimulator.engine.team.Team;

public final class MatchEngine {

    private final EngineConfig config;

    public MatchEngine(EngineConfig config) {
        this.config = Objects.requireNonNull(config, "config must not be null");
    }

    public Match start(Team home, Team away, long seed) {
        return startWithFormat(home, away, seed, MatchFormat.REGULAR);
    }

    public Match startKnockout(Team home, Team away, long seed) {
        return startWithFormat(home, away, seed, MatchFormat.KNOCKOUT);
    }

    private Match startWithFormat(Team home, Team away, long seed, MatchFormat format) {
        Objects.requireNonNull(home, "home team must not be null");
        Objects.requireNonNull(away, "away team must not be null");
        MatchRandom random = new MatchRandom(seed);
        PitchLayout layout = PitchLayout.standard();
        ActionResolvers resolvers = newActionResolvers(layout, random);
        Map<MatchSide, TeamOnPitch> teams = teamsOnPitch(home, away);
        return new Match(layout, teams, resolvers, format, config.knockout());
    }

    private ActionResolvers newActionResolvers(PitchLayout layout, MatchRandom random) {
        ZonePresence zonePresence = new ZonePresence(config.zonePresence());
        FatiguePenalty fatigue = new FatiguePenalty(config.fatigue());
        PlayerPicker picker = new PlayerPicker(random, zonePresence, fatigue);
        OutOfPositionPenalty outOfPosition = new OutOfPositionPenalty(config.lineup().outOfPositionMultiplier());
        Matchups matchups = new Matchups(layout, picker, zonePresence, config.playStyles(), config.homeAdvantage(),
                outOfPosition, fatigue);
        ShotResolver shotResolver = newShotResolver(layout, random, matchups);
        CrossResolver crossResolver = new CrossResolver(config.cross(), config.playStyles(), layout, random, picker,
                shotResolver, matchups, zonePresence);
        FoulResolver foulResolver = new FoulResolver(config.foul(), layout, random, outOfPosition, fatigue,
                config.playStyles());
        OffsideRule offsideRule = new OffsideRule(config.offside(), layout, random, picker, outOfPosition, fatigue);
        PossessionActionResolver possessionResolver = new PossessionActionResolver(config, layout, random, matchups,
                shotResolver, crossResolver, foulResolver, zonePresence);
        CounterAttackResolver counterAttackResolver = new CounterAttackResolver(config.counterAttack(),
                config.playStyles(), layout, random, matchups, shotResolver);
        SetPieceResolver setPieceResolver = new SetPieceResolver(config.setPiece(), layout, random, picker,
                crossResolver, shotResolver);
        LineupRepair lineupRepair = new LineupRepair(config.lineup());
        MinimumPlayersRule minimumPlayers = new MinimumPlayersRule();
        DismissalResolver dismissalResolver = new DismissalResolver(minimumPlayers, lineupRepair);
        InjurySubstitution injurySubstitution = new InjurySubstitution(config.lineup());
        InjuryResolver injuryResolver = new InjuryResolver(config.injury(), random, injurySubstitution,
                minimumPlayers, lineupRepair, config.playStyles());
        SubstitutionTimer substitutionTimer = new SubstitutionTimer(config.lineup(), random);
        VoluntarySubstitutionRule voluntarySubstitution = new VoluntarySubstitutionRule(config.lineup());
        StyleChangeRule styleChange = new StyleChangeRule(config.lineup());
        SectorMoveRule sectorMove = new SectorMoveRule();
        FormationChangeRule formationChange = new FormationChangeRule();
        StoppageTime stoppageTime = new StoppageTime(config.stoppage());
        EnergyDrain energyDrain = new EnergyDrain(config.fatigue(), config.playStyles());
        HalfTimeRecovery halfTimeRecovery = new HalfTimeRecovery(config.fatigue());
        ShootoutResolver shootoutResolver = new ShootoutResolver(config.knockout(), random);
        return new ActionResolvers(possessionResolver, counterAttackResolver, setPieceResolver, crossResolver,
                foulResolver, offsideRule, dismissalResolver, minimumPlayers, injuryResolver, substitutionTimer,
                voluntarySubstitution, styleChange, sectorMove, formationChange, stoppageTime, energyDrain,
                halfTimeRecovery, shootoutResolver);
    }

    private ShotResolver newShotResolver(PitchLayout layout, MatchRandom random, Matchups matchups) {
        ShotConfig shotConfig = config.shot();
        ExpectedGoalsModel model = new ExpectedGoalsModel(shotConfig);
        ShotQualityScale qualityScale = new ShotQualityScale(shotConfig);
        return new ShotResolver(shotConfig, layout, random, model, qualityScale, matchups);
    }

    private Map<MatchSide, TeamOnPitch> teamsOnPitch(Team home, Team away) {
        Map<MatchSide, TeamOnPitch> teams = new EnumMap<>(MatchSide.class);
        TeamOnPitch homeOnPitch = TeamOnPitch.startingWith(home);
        TeamOnPitch awayOnPitch = TeamOnPitch.startingWith(away);
        teams.put(MatchSide.HOME, homeOnPitch);
        teams.put(MatchSide.AWAY, awayOnPitch);
        return teams;
    }
}

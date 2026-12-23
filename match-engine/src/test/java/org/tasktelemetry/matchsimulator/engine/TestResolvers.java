package org.tasktelemetry.matchsimulator.engine;

import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.config.FoulConfig;
import org.tasktelemetry.matchsimulator.engine.config.PlayStyleModifiers;
import org.tasktelemetry.matchsimulator.engine.config.ShotConfig;
import org.tasktelemetry.matchsimulator.engine.pitch.PitchLayout;
import org.tasktelemetry.matchsimulator.engine.resolution.CounterAttackResolver;
import org.tasktelemetry.matchsimulator.engine.resolution.Matchups;
import org.tasktelemetry.matchsimulator.engine.resolution.OutOfPositionPenalty;
import org.tasktelemetry.matchsimulator.engine.resolution.PlayerPicker;
import org.tasktelemetry.matchsimulator.engine.resolution.PossessionActionResolver;
import org.tasktelemetry.matchsimulator.engine.resolution.ZonePresence;
import org.tasktelemetry.matchsimulator.engine.resolution.fatigue.FatiguePenalty;
import org.tasktelemetry.matchsimulator.engine.resolution.shot.CrossResolver;
import org.tasktelemetry.matchsimulator.engine.resolution.shot.ExpectedGoalsModel;
import org.tasktelemetry.matchsimulator.engine.resolution.shot.ShotQualityScale;
import org.tasktelemetry.matchsimulator.engine.resolution.shot.ShotResolver;
import org.tasktelemetry.matchsimulator.engine.resolution.stoppage.FoulResolver;

public final class TestResolvers {

    private TestResolvers() {
    }

    public static ShotResolver shotResolver(EngineConfig config, PitchLayout layout, MatchRandom random) {
        Matchups matchups = matchups(config, layout, random);
        return shotResolver(config.shot(), layout, random, matchups);
    }

    public static ShotResolver shotResolver(ShotConfig shotConfig, PitchLayout layout, MatchRandom random) {
        EngineConfig neutralVenue = TestConfigs.withoutHomeAdvantage(EngineConfig.defaults());
        Matchups matchups = matchups(neutralVenue, layout, random);
        return shotResolver(shotConfig, layout, random, matchups);
    }

    public static ShotResolver shotResolver(ShotConfig shotConfig, PitchLayout layout, MatchRandom random,
            Matchups matchups) {
        ExpectedGoalsModel model = new ExpectedGoalsModel(shotConfig);
        ShotQualityScale qualityScale = new ShotQualityScale(shotConfig);
        return new ShotResolver(shotConfig, layout, random, model, qualityScale, matchups);
    }

    public static CrossResolver crossResolver(EngineConfig config, PitchLayout layout, MatchRandom random,
            ShotResolver shotResolver) {
        ZonePresence zonePresence = zonePresence(config);
        PlayerPicker picker = playerPicker(config, random);
        Matchups matchups = matchups(config, layout, random);
        return new CrossResolver(config.cross(), config.playStyles(), layout, random, picker, shotResolver,
                matchups, zonePresence);
    }

    public static ZonePresence zonePresence(EngineConfig config) {
        return new ZonePresence(config.zonePresence());
    }

    public static PlayerPicker playerPicker(EngineConfig config, MatchRandom random) {
        return new PlayerPicker(random, zonePresence(config), fatiguePenalty(config));
    }

    public static FatiguePenalty fatiguePenalty(EngineConfig config) {
        return new FatiguePenalty(config.fatigue());
    }

    public static Matchups matchups(EngineConfig config, PitchLayout layout, MatchRandom random) {
        ZonePresence zonePresence = zonePresence(config);
        PlayerPicker picker = playerPicker(config, random);
        OutOfPositionPenalty outOfPosition = outOfPositionPenalty(config);
        FatiguePenalty fatigue = fatiguePenalty(config);
        return new Matchups(layout, picker, zonePresence, config.playStyles(), config.homeAdvantage(),
                outOfPosition, fatigue);
    }

    public static OutOfPositionPenalty outOfPositionPenalty(EngineConfig config) {
        return new OutOfPositionPenalty(config.lineup().outOfPositionMultiplier());
    }

    public static FoulResolver foulResolver(FoulConfig foulConfig, PitchLayout layout, MatchRandom random) {
        PlayStyleModifiers playStyles = EngineConfig.defaults().playStyles();
        return foulResolver(foulConfig, layout, random, playStyles);
    }

    public static FoulResolver foulResolver(FoulConfig foulConfig, PitchLayout layout, MatchRandom random,
            PlayStyleModifiers playStyles) {
        OutOfPositionPenalty outOfPosition = outOfPositionPenalty(EngineConfig.defaults());
        FatiguePenalty fatigue = fatiguePenalty(EngineConfig.defaults());
        return new FoulResolver(foulConfig, layout, random, outOfPosition, fatigue, playStyles);
    }

    public static CounterAttackResolver counterAttackResolver(EngineConfig config, PitchLayout layout,
            MatchRandom random, ShotResolver shotResolver) {
        Matchups matchups = matchups(config, layout, random);
        return new CounterAttackResolver(config.counterAttack(), config.playStyles(), layout, random, matchups,
                shotResolver);
    }

    public static PossessionActionResolver possessionResolver(EngineConfig config, PitchLayout layout,
            MatchRandom random) {
        Matchups matchups = matchups(config, layout, random);
        ShotResolver shotResolver = shotResolver(config, layout, random);
        CrossResolver crossResolver = crossResolver(config, layout, random, shotResolver);
        FoulResolver foulResolver = foulResolver(config.foul(), layout, random);
        ZonePresence zonePresence = zonePresence(config);
        return new PossessionActionResolver(config, layout, random, matchups, shotResolver, crossResolver,
                foulResolver, zonePresence);
    }
}

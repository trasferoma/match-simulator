package org.tasktelemetry.matchsimulator.league.generation;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.league.seed.SeedMixer;

public final class DevelopmentTraitsGenerator {

    private static final String TRAITS_STREAM = "development traits";

    private final DevelopmentTraitsProfile profile;

    public DevelopmentTraitsGenerator(DevelopmentTraitsProfile profile) {
        this.profile = Objects.requireNonNull(profile, "development traits profile must not be null");
    }

    public static DevelopmentTraitsGenerator standard() {
        DevelopmentTraitsProfile profile = DevelopmentTraitsProfile.defaults();
        return new DevelopmentTraitsGenerator(profile);
    }

    public DevelopmentTraits traitsFor(long seed, String teamName, String playerName) {
        Objects.requireNonNull(teamName, "team name must not be null");
        Objects.requireNonNull(playerName, "player name must not be null");
        MatchRandom random = randomOf(seed, teamName, playerName);
        int growth = drawBellShapedTrait(random);
        int resilience = drawBellShapedTrait(random);
        return new DevelopmentTraits(growth, resilience);
    }

    private MatchRandom randomOf(long seed, String teamName, String playerName) {
        long streamId = SeedMixer.ofText(TRAITS_STREAM);
        long streamSeed = SeedMixer.mix(seed, streamId);
        long teamId = SeedMixer.ofText(teamName);
        long teamSeed = SeedMixer.mix(streamSeed, teamId);
        long playerId = SeedMixer.ofText(playerName);
        long playerSeed = SeedMixer.mix(teamSeed, playerId);
        return new MatchRandom(playerSeed);
    }

    private int drawBellShapedTrait(MatchRandom random) {
        int minimum = profile.minimumTrait();
        int maximum = profile.maximumTrait();
        int firstLowest = minimum / 2;
        int firstHighest = maximum / 2;
        int first = random.nextIntInclusive(firstLowest, firstHighest);
        int second = random.nextIntInclusive(minimum - firstLowest, maximum - firstHighest);
        return first + second;
    }
}

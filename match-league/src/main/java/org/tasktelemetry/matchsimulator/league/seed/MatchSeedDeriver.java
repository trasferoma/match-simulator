package org.tasktelemetry.matchsimulator.league.seed;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.Fixture;

public final class MatchSeedDeriver {

    public long seedOf(long leagueSeed, int round, Fixture fixture) {
        Objects.requireNonNull(fixture, "fixture must not be null");
        long afterRound = SeedMixer.mix(leagueSeed, round);
        long homeId = SeedMixer.ofText(fixture.home());
        long afterHome = SeedMixer.mix(afterRound, homeId);
        long awayId = SeedMixer.ofText(fixture.away());
        return SeedMixer.mix(afterHome, awayId);
    }
}

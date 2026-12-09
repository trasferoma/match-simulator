package org.tasktelemetry.matchsimulator.league.seed;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.Fixture;

public final class MatchSeedDeriver {

    private static final String CUP_LABEL = "cup";
    private static final String CUP_DRAW_LABEL = "cup draw";

    public long seedOf(long leagueSeed, int round, Fixture fixture) {
        Objects.requireNonNull(fixture, "fixture must not be null");
        long afterRound = SeedMixer.mix(leagueSeed, round);
        long homeId = SeedMixer.ofText(fixture.home());
        long afterHome = SeedMixer.mix(afterRound, homeId);
        long awayId = SeedMixer.ofText(fixture.away());
        return SeedMixer.mix(afterHome, awayId);
    }

    public long cupSeedOf(long leagueSeed, int turn, int match) {
        long cupId = SeedMixer.ofText(CUP_LABEL);
        long afterCup = SeedMixer.mix(leagueSeed, cupId);
        long afterTurn = SeedMixer.mix(afterCup, turn);
        return SeedMixer.mix(afterTurn, match);
    }

    public long cupDrawSeedOf(long leagueSeed, int turn) {
        long drawId = SeedMixer.ofText(CUP_DRAW_LABEL);
        long afterDraw = SeedMixer.mix(leagueSeed, drawId);
        return SeedMixer.mix(afterDraw, turn);
    }

    public long youthSeedOf(long matchSeed, String teamName) {
        Objects.requireNonNull(teamName, "team name must not be null");
        long teamId = SeedMixer.ofText(teamName);
        return SeedMixer.mix(matchSeed, teamId);
    }
}

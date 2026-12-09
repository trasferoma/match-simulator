package org.tasktelemetry.matchsimulator.calibration;

import java.util.List;

import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.TierBand;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

public final class SmallLeagueProfile {

    public static final int TEAMS_PER_GROUP = 4;
    public static final int DIVISION_COUNT = 3;

    private SmallLeagueProfile() {
    }

    public static LeagueProfile create() {
        TierBand strong = new TierBand(TeamTier.STRONG, 1, 71, 80);
        TierBand medium = new TierBand(TeamTier.MEDIUM, 2, 62, 70);
        TierBand weak = new TierBand(TeamTier.WEAK, 1, 55, 61);
        List<TierBand> bands = List.of(strong, medium, weak);
        DivisionProfile first = new DivisionProfile("A", 1, bands, 0);
        DivisionProfile second = DivisionProfile.lowerThan(first, "B", -10);
        DivisionProfile third = DivisionProfile.lowerThan(first, "C", -20);
        List<DivisionProfile> divisions = List.of(first, second, third);
        AgeProfile ageProfile = AgeProfile.defaults();
        int individualVariation = 3;
        int minimumCoachReading = 40;
        int maximumCoachReading = 70;
        return new LeagueProfile(divisions, individualVariation, minimumCoachReading, maximumCoachReading,
                ageProfile);
    }
}

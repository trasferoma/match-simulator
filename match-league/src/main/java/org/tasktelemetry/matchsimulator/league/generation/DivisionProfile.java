package org.tasktelemetry.matchsimulator.league.generation;

import java.util.List;
import java.util.Objects;

public record DivisionProfile(String code, int groupCount, List<TierBand> bands, int levelShift) {

    public DivisionProfile {
        Objects.requireNonNull(code, "division code must not be null");
        Objects.requireNonNull(bands, "division bands must not be null");
        bands = List.copyOf(bands);
        requireCodeNotBlank(code);
        requireAtLeastOneGroup(code, groupCount);
        requireAtLeastOneBand(code, bands);
        requireEvenTeamsPerGroup(code, bands);
    }

    public static DivisionProfile lowerThan(DivisionProfile reference, String code, int levelShift) {
        Objects.requireNonNull(reference, "reference division must not be null");
        requireShiftAwayFromReference(code, levelShift);
        return new DivisionProfile(code, reference.groupCount(), reference.bands(), levelShift);
    }

    public int teamsPerGroup() {
        return countTeams(bands);
    }

    public int strengthOf(TierBand band, int teamIndex) {
        int bandStrength = band.strengthOf(teamIndex);
        return bandStrength + levelShift;
    }

    private static int countTeams(List<TierBand> bands) {
        return bands.stream()
                .mapToInt(TierBand::count)
                .sum();
    }

    private static void requireCodeNotBlank(String code) {
        if (code.isBlank()) {
            throw new IllegalArgumentException("division code must not be blank");
        }
    }

    private static void requireAtLeastOneGroup(String code, int groupCount) {
        if (groupCount < 1) {
            throw new IllegalArgumentException("division " + code + " needs at least one group, was " + groupCount);
        }
    }

    private static void requireAtLeastOneBand(String code, List<TierBand> bands) {
        if (bands.isEmpty()) {
            throw new IllegalArgumentException("division " + code + " needs at least one band");
        }
    }

    private static void requireEvenTeamsPerGroup(String code, List<TierBand> bands) {
        int teamsPerGroup = countTeams(bands);
        if (teamsPerGroup % 2 != 0) {
            throw new IllegalArgumentException(
                    "division " + code + " needs an even number of teams per group, was " + teamsPerGroup);
        }
    }

    private static void requireShiftAwayFromReference(String code, int levelShift) {
        if (levelShift == 0) {
            throw new IllegalArgumentException("division " + code + " needs a level shift other than zero");
        }
    }
}

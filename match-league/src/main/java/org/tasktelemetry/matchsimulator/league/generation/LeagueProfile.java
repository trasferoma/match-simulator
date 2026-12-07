package org.tasktelemetry.matchsimulator.league.generation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.league.generation.TalentProfile.TalentRule;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

public record LeagueProfile(
        List<DivisionProfile> divisions,
        int individualVariation,
        int minimumCoachReading,
        int maximumCoachReading,
        AgeProfile ageProfile,
        TalentProfile talents) {

    private static final TalentProfile NO_TALENTS = TalentProfile.none();

    public LeagueProfile {
        Objects.requireNonNull(divisions, "league divisions must not be null");
        Objects.requireNonNull(ageProfile, "age profile must not be null");
        Objects.requireNonNull(talents, "talent profile must not be null");
        divisions = List.copyOf(divisions);
        requireAtLeastOneDivision(divisions);
        requireUniqueCodes(divisions);
        requireLowerDivisionsShifted(divisions);
        requireSameTeamsPerGroup(divisions);
        requireValidCoachReadingRange(minimumCoachReading, maximumCoachReading);
        requireStrengthsInScale(divisions, individualVariation, ageProfile, talents);
    }

    public LeagueProfile(
            List<DivisionProfile> divisions,
            int individualVariation,
            int minimumCoachReading,
            int maximumCoachReading,
            AgeProfile ageProfile) {
        this(divisions, individualVariation, minimumCoachReading, maximumCoachReading, ageProfile, NO_TALENTS);
    }

    public static LeagueProfile defaults() {
        TierBand strong = new TierBand(TeamTier.STRONG, 4, 71, 80);
        TierBand medium = new TierBand(TeamTier.MEDIUM, 10, 62, 70);
        TierBand weak = new TierBand(TeamTier.WEAK, 6, 55, 61);
        List<TierBand> bands = List.of(strong, medium, weak);
        DivisionProfile first = new DivisionProfile("A", 1, bands, 0);
        DivisionProfile second = DivisionProfile.lowerThan(first, "B", -10);
        DivisionProfile third = DivisionProfile.lowerThan(first, "C", -20);
        List<DivisionProfile> divisions = List.of(first, second, third);
        AgeProfile ageProfile = AgeProfile.defaults();
        TalentProfile talents = TalentProfile.defaults();
        return new LeagueProfile(divisions, 3, 40, 70, ageProfile, talents);
    }

    public int weakestTypicalStrength() {
        return divisions.stream()
                .mapToInt(this::weakestTypicalStrengthOf)
                .min()
                .orElseThrow();
    }

    public int strongestTypicalStrength() {
        return divisions.stream()
                .mapToInt(this::strongestTypicalStrengthOf)
                .max()
                .orElseThrow();
    }

    private int weakestTypicalStrengthOf(DivisionProfile division) {
        return division.bands().stream()
                .mapToInt(band -> weakestTypicalStrengthOf(band, division.levelShift()))
                .min()
                .orElseThrow();
    }

    private int strongestTypicalStrengthOf(DivisionProfile division) {
        return division.bands().stream()
                .mapToInt(band -> strongestTypicalStrengthOf(band, division.levelShift()))
                .max()
                .orElseThrow();
    }

    private int weakestTypicalStrengthOf(TierBand band, int levelShift) {
        int bandStrength = band.weakestStrength() + levelShift;
        return bandStrength - individualShiftBelowCenter(band);
    }

    private int strongestTypicalStrengthOf(TierBand band, int levelShift) {
        int bandStrength = band.strongestStrength() + levelShift;
        return bandStrength + individualShiftAboveCenter(band);
    }

    private int individualShiftBelowCenter(TierBand band) {
        TalentRule rule = talents.ruleOf(band.tier());
        return ageProfile.maximumShift() + rule.maximumCompensation();
    }

    private int individualShiftAboveCenter(TierBand band) {
        TalentRule rule = talents.ruleOf(band.tier());
        return ageProfile.maximumShift() + rule.talentBonus();
    }

    private static void requireAtLeastOneDivision(List<DivisionProfile> divisions) {
        if (divisions.isEmpty()) {
            throw new IllegalArgumentException("a league profile needs at least one division");
        }
    }

    private static void requireUniqueCodes(List<DivisionProfile> divisions) {
        List<String> seen = new ArrayList<>();
        for (DivisionProfile division : divisions) {
            if (seen.contains(division.code())) {
                throw new IllegalArgumentException("division codes must be unique, repeated: " + division.code());
            }
            seen.add(division.code());
        }
    }

    private static void requireLowerDivisionsShifted(List<DivisionProfile> divisions) {
        List<DivisionProfile> lowerDivisions = divisions.subList(1, divisions.size());
        for (DivisionProfile division : lowerDivisions) {
            if (division.levelShift() == 0) {
                throw new IllegalArgumentException(
                        "division " + division.code() + " needs a level shift other than zero");
            }
        }
    }

    private static void requireSameTeamsPerGroup(List<DivisionProfile> divisions) {
        int expected = divisions.get(0).teamsPerGroup();
        for (DivisionProfile division : divisions) {
            int actual = division.teamsPerGroup();
            if (actual != expected) {
                throw new IllegalArgumentException("all divisions must have the same number of teams per group:"
                        + " division " + division.code() + " has " + actual + ", expected " + expected);
            }
        }
    }

    private static void requireValidCoachReadingRange(int minimum, int maximum) {
        boolean isValid = minimum >= PlayerAttributes.MIN_VALUE
                && maximum <= PlayerAttributes.MAX_VALUE
                && minimum <= maximum;
        if (!isValid) {
            throw new IllegalArgumentException("coach reading range must lie between " + PlayerAttributes.MIN_VALUE
                    + " and " + PlayerAttributes.MAX_VALUE + " with minimum not above maximum, was " + minimum
                    + " to " + maximum);
        }
    }

    private static void requireStrengthsInScale(
            List<DivisionProfile> divisions, int individualVariation, AgeProfile ageProfile, TalentProfile talents) {
        RoleProfiles roleProfiles = RoleProfiles.defaults();
        SquadGenerator generator = new SquadGenerator(individualVariation, roleProfiles, ageProfile, talents);
        for (DivisionProfile division : divisions) {
            for (TierBand band : division.bands()) {
                TalentRule rule = talents.ruleOf(band.tier());
                requireStrengthInScale(generator, division, band, band.weakestStrength(), rule);
                requireStrengthInScale(generator, division, band, band.strongestStrength(), rule);
            }
        }
    }

    private static void requireStrengthInScale(
            SquadGenerator generator, DivisionProfile division, TierBand band, int bandStrength, TalentRule rule) {
        int strength = bandStrength + division.levelShift();
        try {
            generator.requireStrengthInScale(strength, rule);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("division " + division.code() + ", band " + band.tier()
                    + ", strength " + strength + ": " + e.getMessage(), e);
        }
    }
}

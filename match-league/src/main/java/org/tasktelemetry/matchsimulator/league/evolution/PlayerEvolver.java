package org.tasktelemetry.matchsimulator.league.evolution;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.league.evolution.EvolutionProfile.AgeCurve;
import org.tasktelemetry.matchsimulator.league.evolution.EvolutionProfile.ResultsRule;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;

public final class PlayerEvolver {

    private static final int PER_MILLE = 1000;
    private static final int TENTHS_PER_POINT = 10;

    private final EvolutionProfile profile;

    public PlayerEvolver(EvolutionProfile profile) {
        this.profile = Objects.requireNonNull(profile, "evolution profile must not be null");
    }

    public PlayerEvolution evolve(Player player, SeasonPerformance performance, int teamMeanTenths,
            MatchRandom random) {
        Objects.requireNonNull(performance, "season performance must not be null");
        int resultsStep = resultsStepOf(performance, teamMeanTenths);
        return evolveWithResultsStep(player, resultsStep, random);
    }

    public PlayerEvolution evolveWithoutResults(Player player, MatchRandom random) {
        int noResultsStep = 0;
        return evolveWithResultsStep(player, noResultsStep, random);
    }

    private PlayerEvolution evolveWithResultsStep(Player player, int resultsStep, MatchRandom random) {
        requireCanGetOlder(player);
        AgeSteps ageSteps = drawAgeSteps(player, random);
        Player evolved = applySteps(player, ageSteps, resultsStep);
        return new PlayerEvolution(player, evolved, ageSteps, resultsStep);
    }

    private static void requireCanGetOlder(Player player) {
        if (player.age() >= Player.MAX_AGE) {
            throw new IllegalArgumentException("player " + player.name() + " is " + player.age()
                    + " and cannot get older than " + Player.MAX_AGE);
        }
    }

    private AgeSteps drawAgeSteps(Player player, MatchRandom random) {
        int age = player.age();
        DevelopmentTraits traits = player.traits();
        int physical = drawStep(profile.physical(), age, traits, random);
        int technical = drawStep(profile.technical(), age, traits, random);
        int experience = drawStep(profile.experience(), age, traits, random);
        return new AgeSteps(physical, technical, experience);
    }

    private int drawStep(AgeCurve curve, int age, DevelopmentTraits traits, MatchRandom random) {
        int baseStep = curve.baseStepAt(age);
        int scalePerMille = scalePerMilleOf(baseStep, traits);
        int stepPerMille = baseStep * scalePerMille;
        return roundProbabilistically(stepPerMille, random);
    }

    private int scalePerMilleOf(int baseStep, DevelopmentTraits traits) {
        if (baseStep >= 0) {
            return profile.talentScale().perMilleOf(traits.growth());
        }
        return profile.resilienceScale().perMilleOf(traits.resilience());
    }

    private static int roundProbabilistically(int valuePerMille, MatchRandom random) {
        int wholePart = Math.floorDiv(valuePerMille, PER_MILLE);
        int fractionPerMille = Math.floorMod(valuePerMille, PER_MILLE);
        double fraction = (double) fractionPerMille / PER_MILLE;
        boolean roundsUp = random.occurs(fraction);
        return roundsUp ? wholePart + 1 : wholePart;
    }

    private int resultsStepOf(SeasonPerformance performance, int teamMeanTenths) {
        if (!hasPlayedEnoughMinutes(performance)) {
            return 0;
        }
        return resultsStepFor(performance, teamMeanTenths);
    }

    private boolean hasPlayedEnoughMinutes(SeasonPerformance performance) {
        return performance.minutes() >= profile.results().minimumSeasonMinutes();
    }

    private int resultsStepFor(SeasonPerformance performance, int teamMeanTenths) {
        ResultsRule rule = profile.results();
        int gapTenths = performance.averageTenths() - teamMeanTenths;
        int stepTenths = gapTenths * rule.stepPerRatingPoint();
        int step = roundHalfAwayFromZero(stepTenths, TENTHS_PER_POINT);
        int maximumStep = rule.maximumStep();
        return Math.clamp(step, -maximumStep, maximumStep);
    }

    private static int roundHalfAwayFromZero(int value, int divisor) {
        int magnitude = (Math.abs(value) + divisor / 2) / divisor;
        return value < 0 ? -magnitude : magnitude;
    }

    private static Player applySteps(Player player, AgeSteps ageSteps, int resultsStep) {
        PlayerAttributes evolvedAttributes = shiftAttributes(player.attributes(), ageSteps, resultsStep);
        int olderAge = player.age() + 1;
        return new Player(player.name(), player.role(), olderAge, evolvedAttributes, player.traits());
    }

    private static PlayerAttributes shiftAttributes(PlayerAttributes attributes, AgeSteps ageSteps,
            int resultsStep) {
        int physicalChange = ageSteps.physical() + resultsStep;
        int technicalChange = ageSteps.technical() + resultsStep;
        int experienceChange = ageSteps.experience() + resultsStep;
        int passing = shifted(attributes.passing(), technicalChange);
        int dribbling = shifted(attributes.dribbling(), technicalChange);
        int shooting = shifted(attributes.shooting(), technicalChange);
        int tackling = shifted(attributes.tackling(), experienceChange);
        int positioning = shifted(attributes.positioning(), experienceChange);
        int pace = shifted(attributes.pace(), physicalChange);
        int aerial = shifted(attributes.aerial(), experienceChange);
        int goalkeeping = shifted(attributes.goalkeeping(), experienceChange);
        int stamina = shifted(attributes.stamina(), physicalChange);
        return new PlayerAttributes(passing, dribbling, shooting, tackling, positioning, pace, aerial,
                goalkeeping, stamina);
    }

    private static int shifted(int value, int change) {
        return Math.clamp(value + change, PlayerAttributes.MIN_VALUE, PlayerAttributes.MAX_VALUE);
    }
}

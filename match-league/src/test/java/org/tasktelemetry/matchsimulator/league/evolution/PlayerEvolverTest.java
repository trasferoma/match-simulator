package org.tasktelemetry.matchsimulator.league.evolution;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.within;

import java.util.function.ToIntFunction;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.evolution.EvolutionProfile.ResultsRule;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;

class PlayerEvolverTest {

    private static final int SEEDS = 2000;
    private static final int GROWING_AGE = 22;
    private static final int STABLE_AGE = 27;
    private static final int DECLINING_AGE = 33;
    private static final int TEAM_MEAN_TENTHS = 60;
    private static final int FULL_SEASON_MINUTES = 900;

    private final EvolutionProfile profile = EvolutionProfile.defaults();
    private final PlayerEvolver evolver = new PlayerEvolver(profile);

    @Test
    void theTalentScaleIsPiecewiseLinearWithOneThousandAtTheNeutralValue() {
        assertThat(profile.talentScale().perMilleOf(1)).isEqualTo(400);
        assertThat(profile.talentScale().perMilleOf(15)).isEqualTo(571);
        assertThat(profile.talentScale().perMilleOf(50)).isEqualTo(1000);
        assertThat(profile.talentScale().perMilleOf(90)).isEqualTo(1480);
        assertThat(profile.talentScale().perMilleOf(100)).isEqualTo(1600);
    }

    @Test
    void theResilienceScaleIsPiecewiseLinearAndFallsAsResilienceRises() {
        assertThat(profile.resilienceScale().perMilleOf(1)).isEqualTo(1600);
        assertThat(profile.resilienceScale().perMilleOf(50)).isEqualTo(1000);
        assertThat(profile.resilienceScale().perMilleOf(80)).isEqualTo(640);
        assertThat(profile.resilienceScale().perMilleOf(100)).isEqualTo(400);
    }

    @Test
    void withNeutralTraitsTheStepsAreTheOnesOfTheGroupCurves() {
        PlayerEvolution growing = evolve(playerOf(GROWING_AGE, DevelopmentTraits.NEUTRAL), 1);
        PlayerEvolution stable = evolve(playerOf(STABLE_AGE, DevelopmentTraits.NEUTRAL), 1);
        PlayerEvolution declining = evolve(playerOf(DECLINING_AGE, DevelopmentTraits.NEUTRAL), 1);

        assertThat(growing.ageSteps()).isEqualTo(new AgeSteps(1, 1, 1));
        assertThat(stable.ageSteps()).isEqualTo(new AgeSteps(0, 0, 0));
        assertThat(declining.ageSteps()).isEqualTo(new AgeSteps(-2, -1, -1));
    }

    @Test
    void theMeanStepWithNeutralTraitsStaysOnTheCurveAcrossManySeeds() {
        Player growing = playerOf(GROWING_AGE, DevelopmentTraits.NEUTRAL);
        Player declining = playerOf(DECLINING_AGE, DevelopmentTraits.NEUTRAL);

        assertThat(meanStep(growing, step -> step.ageSteps().physical())).isCloseTo(1.0, within(0.05));
        assertThat(meanStep(growing, step -> step.ageSteps().technical())).isCloseTo(1.0, within(0.05));
        assertThat(meanStep(declining, step -> step.ageSteps().physical())).isCloseTo(-2.0, within(0.05));
        assertThat(meanStep(declining, step -> step.ageSteps().experience())).isCloseTo(-1.0, within(0.05));
    }

    @Test
    void aHighTalentGrowsMoreThanALowTalentOnAverage() {
        Player gifted = playerOf(GROWING_AGE, new DevelopmentTraits(90, 50));
        Player modest = playerOf(GROWING_AGE, new DevelopmentTraits(10, 50));

        double giftedMean = meanStep(gifted, step -> step.ageSteps().physical());
        double modestMean = meanStep(modest, step -> step.ageSteps().physical());

        assertThat(giftedMean).isGreaterThan(modestMean);
        assertThat(giftedMean).isCloseTo(1.48, within(0.1));
        assertThat(modestMean).isCloseTo(0.52, within(0.1));
    }

    @Test
    void aHighResilienceDeclinesLessThanALowResilienceOnAverage() {
        Player resilient = playerOf(DECLINING_AGE, new DevelopmentTraits(50, 100));
        Player fragile = playerOf(DECLINING_AGE, new DevelopmentTraits(50, 1));

        double resilientMean = meanStep(resilient, step -> step.ageSteps().physical());
        double fragileMean = meanStep(fragile, step -> step.ageSteps().physical());

        assertThat(resilientMean).isGreaterThan(fragileMean);
        assertThat(resilientMean).isCloseTo(-0.8, within(0.1));
        assertThat(fragileMean).isCloseTo(-3.2, within(0.1));
    }

    @Test
    void talentDoesNotScaleADeclineAndResilienceDoesNotScaleAGrowth() {
        Player gifted = playerOf(DECLINING_AGE, new DevelopmentTraits(100, 50));
        Player resilient = playerOf(GROWING_AGE, new DevelopmentTraits(50, 100));

        assertThat(meanStep(gifted, step -> step.ageSteps().physical())).isCloseTo(-2.0, within(0.05));
        assertThat(meanStep(resilient, step -> step.ageSteps().physical())).isCloseTo(1.0, within(0.05));
    }

    @Test
    void eachGroupDrawsOnceInTheOrderPhysicalTechnicalExperience() {
        MatchRandom random = new MatchRandom(7);
        MatchRandom reference = new MatchRandom(7);
        Player player = playerOf(GROWING_AGE, new DevelopmentTraits(90, 50));

        PlayerEvolution evolution = evolver.evolveWithoutResults(player, random);

        boolean physicalRoundsUp = reference.nextDouble() < 0.48;
        boolean technicalRoundsUp = reference.nextDouble() < 0.48;
        boolean experienceRoundsUp = reference.nextDouble() < 0.48;
        assertThat(evolution.ageSteps()).isEqualTo(new AgeSteps(physicalRoundsUp ? 2 : 1,
                technicalRoundsUp ? 2 : 1, experienceRoundsUp ? 2 : 1));
        assertThat(random.nextDouble()).isEqualTo(reference.nextDouble());
    }

    @Test
    void theSameRandomGivesTheSameEvolution() {
        Player player = playerOf(DECLINING_AGE, new DevelopmentTraits(30, 70));

        PlayerEvolution first = evolver.evolveWithoutResults(player, new MatchRandom(99));
        PlayerEvolution second = evolver.evolveWithoutResults(player, new MatchRandom(99));

        assertThat(second).isEqualTo(first);
    }

    @Test
    void theEvolvedPlayerIsOneYearOlderAndKeepsNameRoleAndTraits() {
        DevelopmentTraits traits = new DevelopmentTraits(70, 30);
        Player player = playerOf(GROWING_AGE, traits);

        Player evolved = evolve(player, 5).after();

        assertThat(evolved.age()).isEqualTo(GROWING_AGE + 1);
        assertThat(evolved.name()).isEqualTo(player.name());
        assertThat(evolved.role()).isEqualTo(player.role());
        assertThat(evolved.traits()).isEqualTo(traits);
    }

    @Test
    void eachGroupChangesOnlyItsOwnAttributes() {
        PlayerAttributes attributes = new PlayerAttributes(50, 51, 52, 53, 54, 55, 56, 57, 58);
        Player player = new Player("Rossi", Role.FORWARD, DECLINING_AGE, attributes);

        PlayerAttributes evolved = evolve(player, 1).after().attributes();

        assertThat(evolved).isEqualTo(new PlayerAttributes(49, 50, 51, 52, 53, 53, 55, 56, 56));
    }

    @Test
    void valuesAreClampedBetweenOneAndOneHundred() {
        PlayerAttributes top = new PlayerAttributes(100, 100, 100, 100, 100, 100, 100, 100, 100);
        PlayerAttributes bottom = new PlayerAttributes(1, 1, 1, 1, 1, 1, 1, 1, 1);

        PlayerAttributes grown = evolve(new Player("Alto", Role.MIDFIELDER, GROWING_AGE, top), 1)
                .after()
                .attributes();
        PlayerAttributes declined = evolve(new Player("Basso", Role.MIDFIELDER, DECLINING_AGE, bottom), 1)
                .after()
                .attributes();

        assertThat(grown).isEqualTo(top);
        assertThat(declined).isEqualTo(bottom);
    }

    @Test
    void aPlayerAtTheMaximumAgeCannotEvolve() {
        Player oldest = playerOf(Player.MAX_AGE, DevelopmentTraits.NEUTRAL);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> evolve(oldest, 1))
                .withMessageContaining(String.valueOf(Player.MAX_AGE));
    }

    @Test
    void withoutResultsOrBelowTheMinimumMinutesTheResultsStepIsZero() {
        Player player = playerOf(STABLE_AGE, DevelopmentTraits.NEUTRAL);
        SeasonPerformance fewMinutes = performanceOf(FULL_SEASON_MINUTES - 1, 100);

        PlayerEvolution withoutResults = evolver.evolveWithoutResults(player, new MatchRandom(1));
        PlayerEvolution withFewMinutes = evolver.evolve(player, fewMinutes, TEAM_MEAN_TENTHS, new MatchRandom(1));

        assertThat(withoutResults.resultsStep()).isZero();
        assertThat(withFewMinutes.resultsStep()).isZero();
        assertThat(withFewMinutes).isEqualTo(withoutResults);
    }

    @Test
    void theResultsStepFollowsTheGapFromTheTeamMeanAndIsLimited() {
        assertThat(resultsStepFor(100, 60)).isEqualTo(2);
        assertThat(resultsStepFor(70, 60)).isEqualTo(2);
        assertThat(resultsStepFor(65, 60)).isEqualTo(1);
        assertThat(resultsStepFor(63, 60)).isEqualTo(1);
        assertThat(resultsStepFor(62, 60)).isZero();
        assertThat(resultsStepFor(60, 60)).isZero();
        assertThat(resultsStepFor(58, 60)).isZero();
        assertThat(resultsStepFor(55, 60)).isEqualTo(-1);
        assertThat(resultsStepFor(40, 60)).isEqualTo(-2);
    }

    @Test
    void theResultsStepRoundsHalfAwayFromZero() {
        ResultsRule steepRule = new ResultsRule(FULL_SEASON_MINUTES, 5, 10);
        PlayerEvolver steepEvolver = new PlayerEvolver(withResults(steepRule));
        Player player = playerOf(STABLE_AGE, DevelopmentTraits.NEUTRAL);

        PlayerEvolution above = steepEvolver.evolve(player, performanceOf(FULL_SEASON_MINUTES, 61),
                TEAM_MEAN_TENTHS, new MatchRandom(1));
        PlayerEvolution below = steepEvolver.evolve(player, performanceOf(FULL_SEASON_MINUTES, 59),
                TEAM_MEAN_TENTHS, new MatchRandom(1));

        assertThat(above.resultsStep()).isEqualTo(1);
        assertThat(below.resultsStep()).isEqualTo(-1);
    }

    @Test
    void theResultsStepMovesAllNineValuesTogether() {
        Player player = playerOf(STABLE_AGE, DevelopmentTraits.NEUTRAL);
        SeasonPerformance brilliant = performanceOf(FULL_SEASON_MINUTES, 80);

        PlayerEvolution evolution = evolver.evolve(player, brilliant, TEAM_MEAN_TENTHS, new MatchRandom(1));

        assertThat(evolution.resultsStep()).isEqualTo(2);
        assertThat(evolution.after().attributes())
                .isEqualTo(new PlayerAttributes(52, 52, 52, 52, 52, 52, 52, 52, 52));
    }

    private int resultsStepFor(int averageTenths, int teamMeanTenths) {
        Player player = playerOf(STABLE_AGE, DevelopmentTraits.NEUTRAL);
        SeasonPerformance performance = performanceOf(FULL_SEASON_MINUTES, averageTenths);
        return evolver.evolve(player, performance, teamMeanTenths, new MatchRandom(1)).resultsStep();
    }

    private PlayerEvolution evolve(Player player, long seed) {
        return evolver.evolveWithoutResults(player, new MatchRandom(seed));
    }

    private double meanStep(Player player, ToIntFunction<PlayerEvolution> step) {
        return IntStream.rangeClosed(1, SEEDS)
                .mapToObj(seed -> evolve(player, seed))
                .mapToInt(step)
                .average()
                .orElseThrow();
    }

    private static EvolutionProfile withResults(ResultsRule results) {
        EvolutionProfile defaults = EvolutionProfile.defaults();
        return new EvolutionProfile(defaults.physical(), defaults.technical(), defaults.experience(),
                defaults.talentScale(), defaults.resilienceScale(), results, defaults.retirement());
    }

    private static SeasonPerformance performanceOf(int minutes, int averageTenths) {
        long ratingMinutesSum = (long) minutes * averageTenths;
        return new SeasonPerformance(10, minutes, ratingMinutesSum);
    }

    private static Player playerOf(int age, DevelopmentTraits traits) {
        PlayerAttributes attributes = new PlayerAttributes(50, 50, 50, 50, 50, 50, 50, 50, 50);
        return new Player("Rossi", Role.MIDFIELDER, age, attributes, traits);
    }
}

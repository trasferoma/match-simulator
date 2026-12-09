package org.tasktelemetry.matchsimulator.league.generation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;

class DevelopmentTraitsGeneratorTest {

    private static final long SEED = 20261209L;
    private static final String TEAM = "Rossi FC";
    private static final int SAMPLE_SIZE = 3000;

    private final DevelopmentTraitsGenerator generator = DevelopmentTraitsGenerator.standard();

    @Test
    void theSameSeedTeamAndPlayerGiveTheSameTraits() {
        DevelopmentTraits first = generator.traitsFor(SEED, TEAM, "Mario Bianchi");
        DevelopmentTraits second = generator.traitsFor(SEED, TEAM, "Mario Bianchi");

        assertThat(second).isEqualTo(first);
    }

    @Test
    void theTraitsDoNotDependOnTheOrderOfTheCalls() {
        DevelopmentTraits askedFirst = generator.traitsFor(SEED, TEAM, "Mario Bianchi");
        generator.traitsFor(SEED, TEAM, "Luca Verdi");
        generator.traitsFor(SEED, "Altro FC", "Mario Bianchi");
        DevelopmentTraits askedLast = generator.traitsFor(SEED, TEAM, "Mario Bianchi");

        assertThat(askedLast).isEqualTo(askedFirst);
    }

    @Test
    void everyTraitStaysBetweenTheMinimumAndTheMaximumOfTheProfile() {
        DevelopmentTraitsProfile profile = DevelopmentTraitsProfile.defaults();

        for (DevelopmentTraits traits : sampleOfTraits()) {
            assertThat(traits.growth()).isBetween(profile.minimumTrait(), profile.maximumTrait());
            assertThat(traits.resilience()).isBetween(profile.minimumTrait(), profile.maximumTrait());
        }
    }

    @Test
    void theMeanOfTheTraitsIsCloseToTheCenterOfTheProfile() {
        List<DevelopmentTraits> sample = sampleOfTraits();

        double growthMean = meanOf(sample.stream().mapToInt(DevelopmentTraits::growth).toArray());
        double resilienceMean = meanOf(sample.stream().mapToInt(DevelopmentTraits::resilience).toArray());

        assertThat(growthMean).isBetween(49.0, 51.0);
        assertThat(resilienceMean).isBetween(49.0, 51.0);
    }

    @Test
    void theTraitsAreBellShapedWithMoreValuesNearTheCenterThanAtTheEdges() {
        List<DevelopmentTraits> sample = sampleOfTraits();

        long nearTheCenter = sample.stream()
                .filter(traits -> Math.abs(traits.growth() - 50) <= 10)
                .count();
        long nearTheEdges = sample.stream()
                .filter(traits -> Math.abs(traits.growth() - 50) >= 20)
                .count();

        assertThat(nearTheCenter).isGreaterThan(nearTheEdges);
    }

    @Test
    void growthAndResilienceAreNotCorrelated() {
        List<DevelopmentTraits> sample = sampleOfTraits();
        double[] growth = sample.stream().mapToDouble(DevelopmentTraits::growth).toArray();
        double[] resilience = sample.stream().mapToDouble(DevelopmentTraits::resilience).toArray();

        double correlation = CorrelationOf.pearson(growth, resilience);

        assertThat(Math.abs(correlation)).isLessThan(0.1);
    }

    @Test
    void differentSeedsGiveDifferentTraitsForTheSamePlayer() {
        List<DevelopmentTraits> traitsBySeed = new ArrayList<>();
        for (long seed = 1; seed <= 50; seed++) {
            traitsBySeed.add(generator.traitsFor(seed, TEAM, "Mario Bianchi"));
        }

        assertThat(traitsBySeed.stream().distinct().count()).isGreaterThan(10);
    }

    @Test
    void differentPlayersOfTheSameTeamGetDifferentTraits() {
        List<DevelopmentTraits> traitsByPlayer = new ArrayList<>();
        for (int index = 0; index < 50; index++) {
            traitsByPlayer.add(generator.traitsFor(SEED, TEAM, "Giocatore " + index));
        }

        assertThat(traitsByPlayer.stream().distinct().count()).isGreaterThan(10);
    }

    @Test
    void aProfileOfASingleValueGivesThatValueToBothTraits() {
        DevelopmentTraitsGenerator fixed = new DevelopmentTraitsGenerator(new DevelopmentTraitsProfile(37, 37));

        DevelopmentTraits traits = fixed.traitsFor(SEED, TEAM, "Mario Bianchi");

        assertThat(traits).isEqualTo(new DevelopmentTraits(37, 37));
    }

    @Test
    void anOddRangeStaysInsideTheProfile() {
        DevelopmentTraitsGenerator odd = new DevelopmentTraitsGenerator(new DevelopmentTraitsProfile(21, 79));

        for (int index = 0; index < SAMPLE_SIZE; index++) {
            DevelopmentTraits traits = odd.traitsFor(SEED, TEAM, "Giocatore " + index);
            assertThat(traits.growth()).isBetween(21, 79);
            assertThat(traits.resilience()).isBetween(21, 79);
        }
    }

    @Test
    void aNullProfileIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> new DevelopmentTraitsGenerator(null));
    }

    @Test
    void aNullTeamOrPlayerNameIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> generator.traitsFor(SEED, null, "Mario Bianchi"));
        assertThatNullPointerException().isThrownBy(() -> generator.traitsFor(SEED, TEAM, null));
    }

    private List<DevelopmentTraits> sampleOfTraits() {
        List<DevelopmentTraits> sample = new ArrayList<>();
        for (int index = 0; index < SAMPLE_SIZE; index++) {
            sample.add(generator.traitsFor(SEED, TEAM, "Giocatore " + index));
        }
        return sample;
    }

    private double meanOf(int[] values) {
        double sum = 0;
        for (int value : values) {
            sum += value;
        }
        return sum / values.length;
    }
}

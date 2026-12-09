package org.tasktelemetry.matchsimulator.calibration.league;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.List;

import org.junit.jupiter.api.Test;

class EvolutionStopCriteriaTest {

    private final EvolutionStopCriteria criteria = EvolutionStopCriteria.defaults();

    @Test
    void aSmallShiftAndFewClippedAttributesHold() {
        SeasonChain chain = chainWith(60.0, 62.0, 0.01);

        List<CriterionOutcome> outcomes = criteria.evaluate(List.of(chain));

        assertThat(outcomes).hasSize(2);
        assertThat(outcomes.get(0).measured()).isCloseTo(2.0, within(1e-9));
        assertThat(outcomes).allMatch(CriterionOutcome::holds);
    }

    @Test
    void theLargestShiftOfAnyChainDecides() {
        SeasonChain steady = chainWith(60.0, 61.0, 0.01);
        SeasonChain drifting = chainWith(60.0, 55.5, 0.01);

        List<CriterionOutcome> outcomes = criteria.evaluate(List.of(steady, drifting));

        assertThat(outcomes.get(0).measured()).isCloseTo(4.5, within(1e-9));
        assertThat(outcomes.get(0).holds()).isFalse();
        assertThat(outcomes.get(1).holds()).isTrue();
    }

    @Test
    void tooManyClippedAttributesInAnySeasonDoNotHold() {
        SeasonChain chain = chainWith(60.0, 60.5, 0.03);

        List<CriterionOutcome> outcomes = criteria.evaluate(List.of(chain));

        assertThat(outcomes.get(0).holds()).isTrue();
        assertThat(outcomes.get(1).measured()).isCloseTo(0.03, within(1e-9));
        assertThat(outcomes.get(1).holds()).isFalse();
    }

    @Test
    void chainsWithoutEvolutionMeasuresGiveNoOutcome() {
        SeasonChain unmeasured = new SeasonChain(1L, List.of(summaryWith(1, 60.0)));

        List<CriterionOutcome> outcomes = criteria.evaluate(List.of(unmeasured));

        assertThat(outcomes).isEmpty();
    }

    @Test
    void aChainRefusesEvolutionMeasuresThatAreNotOnePerSeason() {
        List<SeasonSummary> seasons = List.of(summaryWith(1, 60.0), summaryWith(2, 61.0));
        List<EvolutionMeasure> oneMeasure = List.of(measureWith(1, 0.01));

        assertThatThrownBy(() -> new SeasonChain(1L, seasons, oneMeasure))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("one per season or none");
    }

    @Test
    void theRenderedLineStatesTheVerdict() {
        CriterionOutcome holds = new CriterionOutcome("prova", 1.0, 3.0);
        CriterionOutcome doesNotHold = new CriterionOutcome("prova", 4.0, 3.0);

        assertThat(holds.render()).contains("regge");
        assertThat(doesNotHold.render()).contains("NON REGGE");
    }

    private SeasonChain chainWith(double firstStrength, double lastStrength, double clippedShare) {
        List<SeasonSummary> seasons = List.of(summaryWith(1, firstStrength), summaryWith(2, lastStrength));
        List<EvolutionMeasure> evolutions = List.of(measureWith(1, clippedShare), measureWith(2, clippedShare));
        return new SeasonChain(1L, seasons, evolutions);
    }

    private SeasonSummary summaryWith(int seasonNumber, double strength) {
        List<DivisionStrength> strengths = List.of(new DivisionStrength("A", strength));
        return new SeasonSummary(seasonNumber, 1L, 0, 0, strengths, 1, 1, "Alfa", "A", 1, 0, 0);
    }

    private EvolutionMeasure measureWith(int seasonNumber, double clippedShare) {
        return new EvolutionMeasure(seasonNumber, 25.0, 1, 1, 10.0, 0.1, clippedShare);
    }
}

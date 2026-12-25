package org.tasktelemetry.matchsimulator.engine.agents.duel;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SkillCurveTest {

    private final SkillCurve curve = new SkillCurve(2.5, 0.15, 0.8);

    @ParameterizedTest
    @CsvSource({"-100, -1", "-1, -0.2", "-0.2, 0", "0, 0.2", "0.2, 1", "1, 100"})
    void moreSkillHelpsButNeverBeyondTheBounds(double weaker, double stronger) {
        assertThat(curve.probability(stronger))
                .isGreaterThan(curve.probability(weaker))
                .isBetween(0.15, 0.8);
        assertThat(curve.probability(weaker)).isBetween(0.15, 0.8);
    }
}

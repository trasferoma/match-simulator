package org.tasktelemetry.matchsimulator.engine.agents.duel;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.config.agents.CarryConfig;

class CarrierCourseTest {

    private static final double ATTACKING = 2;
    private static final double CONTAINING = 5;
    private static final double FAR = 12;

    private final CarryConfig.Course config = CarryConfig.defaults().course();
    private final CarrierCourse course = new CarrierCourse(config, new MatchRandom(1));

    @ParameterizedTest(name = "turning to {0}, {1}")
    @CsvSource({"-4, 3", "4, -3"})
    void aCarrierUnderAttackStopsAndPassesInsteadOfTurningBack(double alongX, double alongY) {
        course.begin(3, 3);

        boolean setsOff = course.follow(alongX, alongY, ATTACKING, 0);

        assertThat(setsOff).isFalse();
        assertThat(course.isReleaseDue(config.releaseSteps() - 1)).isFalse();
        assertThat(course.isReleaseDue(config.releaseSteps() + config.releaseSpreadSteps())).isTrue();
    }

    @Test
    void theDirectionTakenInOpenSpaceIsKeptWhenAnOpponentArrives() {
        course.follow(4, 3, FAR, 0);

        assertThat(course.follow(-4, 3, CONTAINING, 1)).isFalse();
    }

    @Test
    void aCarrierNobodyAttacksWaitsAsLongAsHeLikes() {
        course.begin(3, 3);

        for (int step = 0; step < 100; step++) {
            assertThat(course.follow(-4, 3, CONTAINING, step)).isFalse();
            assertThat(course.isReleaseDue(step)).isFalse();
        }
        assertThat(course.follow(4, 3, CONTAINING, 100)).isTrue();
    }

    @Test
    void theDirectionIsFreeAgainAwayFromOpponentsOrAfterBeatingOne() {
        course.begin(3, 3);
        assertThat(course.follow(-4, -3, FAR, 0)).isTrue();

        course.follow(-4, -3, CONTAINING, 1);
        course.reset();

        assertThat(course.follow(4, 3, CONTAINING, 2)).isTrue();
    }
}

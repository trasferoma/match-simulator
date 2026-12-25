package org.tasktelemetry.matchsimulator.engine.agents.tactics;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import org.tasktelemetry.matchsimulator.engine.config.agents.GamePlanConfig;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;

class GamePlanCatalogTest {

    private final GamePlanConfig config = GamePlanConfig.defaults();
    private final GamePlanCatalog catalog = new GamePlanCatalog(config);

    @Test
    void theBalancedPlanShiftsNothing() {
        GamePlan.Height height = new GamePlan.Height(0, 0);
        GamePlan.Pressing pressing = new GamePlan.Pressing(0, 0);
        GamePlan.Width width = new GamePlan.Width(0, 0);
        GamePlan.Commitment commitment = new GamePlan.Commitment(GamePlan.ForwardRunners.FORWARDS,
                GamePlan.Outlets.FAR_SIDE_FORWARDS);
        GamePlan.Verticality verticality = new GamePlan.Verticality(0, 0);
        GamePlan.Discipline discipline = new GamePlan.Discipline(1);
        GamePlan.Exertion exertion = new GamePlan.Exertion(1, 1);
        GamePlan neutral = new GamePlan(height, pressing, width, commitment, verticality, discipline, exertion);

        GamePlan balanced = catalog.planOf(PlayStyle.BALANCED);

        assertThat(balanced).isEqualTo(neutral);
    }

    @ParameterizedTest
    @EnumSource(value = PlayStyle.class, mode = EnumSource.Mode.EXCLUDE, names = "BALANCED")
    void everyOtherStyleHasAPlanOfItsOwn(PlayStyle style) {
        GamePlan balanced = catalog.planOf(PlayStyle.BALANCED);

        GamePlan plan = catalog.planOf(style);

        assertThat(plan).isNotEqualTo(balanced);
    }
}

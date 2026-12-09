package org.tasktelemetry.matchsimulator.engine.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class KnockoutConfigTest {

    private static final double EXACT = 1e-12;

    private final KnockoutConfig defaults = KnockoutConfig.defaults();

    @Test
    void theDefaultsAreOrientationValuesThatSatisfyEveryGuard() {
        assertThat(defaults.extraTimeStoppageMinutes()).isPositive();
        assertThat(defaults.kicksPerSide()).isPositive();
        assertThat(defaults.baseScoringProbability())
                .isBetween(defaults.minimumScoringProbability(), defaults.maximumScoringProbability());
        assertThat(defaults.shooterWeight()).isPositive();
        assertThat(defaults.goalkeeperWeight()).isPositive();
        assertThat(defaults.offTargetShare()).isBetween(0.0, 1.0);
    }

    @Test
    void theEngineConfigurationCarriesTheKnockoutDefaultsAndRejectsNone() {
        EngineConfig engineDefaults = EngineConfig.defaults();

        assertThat(engineDefaults.knockout()).isEqualTo(KnockoutConfig.defaults());
        assertThatThrownBy(() -> withKnockout(engineDefaults, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("knockout configuration");
    }

    @Test
    void theCompleteConstructorOfBeforeUsesTheKnockoutDefaults() {
        EngineConfig base = EngineConfig.defaults();

        EngineConfig config = new EngineConfig(base.buildUpAndMidfieldDuration(), base.attackingThirdDuration(),
                base.dribbleProbability(), base.noTeammateDribbleThreshold(), base.stoppage(), base.shot(),
                base.setPiece(), base.cross(), base.counterAttack(), base.playStyles(), base.foul(), base.offside(),
                base.injury(), base.lineup(), base.zonePresence(), base.fatigue(), base.homeAdvantage());

        assertThat(config.knockout()).isEqualTo(KnockoutConfig.defaults());
    }

    @Test
    void aNeutralShooterAgainstANeutralGoalkeeperScoresWithTheBaseProbability() {
        double probability = defaults.scoringProbabilityOf(defaults.neutralAttribute(), defaults.neutralAttribute());

        assertThat(probability).isCloseTo(defaults.baseScoringProbability(), within(EXACT));
    }

    @Test
    void theProbabilityRisesWithTheShooterAndFallsWithTheGoalkeeper() {
        int neutral = defaults.neutralAttribute();

        double neutralProbability = defaults.scoringProbabilityOf(neutral, neutral);
        double betterShooter = defaults.scoringProbabilityOf(neutral + 10, neutral);
        double betterGoalkeeper = defaults.scoringProbabilityOf(neutral, neutral + 10);

        assertThat(betterShooter).isGreaterThan(neutralProbability);
        assertThat(betterGoalkeeper).isLessThan(neutralProbability);
    }

    @Test
    void theProbabilityIsKeptBetweenTheMinimumAndTheMaximum() {
        KnockoutConfig steep = new KnockoutConfig(1, 5, 0.75, 0.05, 0.05, 50, 0.60, 0.90, 0.30);

        assertThat(steep.scoringProbabilityOf(100, 1)).isEqualTo(0.90);
        assertThat(steep.scoringProbabilityOf(1, 100)).isEqualTo(0.60);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void rejectsAnExtraTimeStoppageAndAKicksPerSideBelowOne(int value) {
        assertThatThrownBy(() -> new KnockoutConfig(value, 5, 0.75, 0.002, 0.001, 50, 0.45, 0.95, 0.30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("extra time stoppage minutes must be at least 1");
        assertThatThrownBy(() -> new KnockoutConfig(1, value, 0.75, 0.002, 0.001, 50, 0.45, 0.95, 0.30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("kicks per side must be at least 1");
    }

    @ParameterizedTest
    @ValueSource(doubles = {-0.01, 1.01})
    void rejectsAProbabilityOutsideZeroAndOne(double value) {
        assertThatThrownBy(() -> new KnockoutConfig(1, 5, value, 0.002, 0.001, 50, 0.0, 1.0, 0.30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("base scoring probability must be between 0.0 and 1.0");
        assertThatThrownBy(() -> new KnockoutConfig(1, 5, 0.75, 0.002, 0.001, 50, value, 1.0, 0.30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("minimum scoring probability must be between 0.0 and 1.0");
        assertThatThrownBy(() -> new KnockoutConfig(1, 5, 0.75, 0.002, 0.001, 50, 0.0, value, 0.30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("maximum scoring probability must be between 0.0 and 1.0");
        assertThatThrownBy(() -> new KnockoutConfig(1, 5, 0.75, 0.002, 0.001, 50, 0.45, 0.95, value))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("off-target share must be between 0.0 and 1.0");
    }

    @Test
    void rejectsAMinimumAboveTheMaximumAndABaseOutsideThem() {
        assertThatThrownBy(() -> new KnockoutConfig(1, 5, 0.75, 0.002, 0.001, 50, 0.90, 0.60, 0.30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("minimum scoring probability must not exceed the maximum");
        assertThatThrownBy(() -> new KnockoutConfig(1, 5, 0.99, 0.002, 0.001, 50, 0.45, 0.95, 0.30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("base scoring probability must be between the minimum");
    }

    @Test
    void rejectsNegativeWeightsAndANeutralAttributeOutsideTheScale() {
        assertThatThrownBy(() -> new KnockoutConfig(1, 5, 0.75, -0.1, 0.001, 50, 0.45, 0.95, 0.30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("shooter weight");
        assertThatThrownBy(() -> new KnockoutConfig(1, 5, 0.75, 0.002, -0.1, 50, 0.45, 0.95, 0.30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("goalkeeper weight");
        assertThatThrownBy(() -> new KnockoutConfig(1, 5, 0.75, 0.002, 0.001, 0, 0.45, 0.95, 0.30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("neutral attribute");
    }

    private EngineConfig withKnockout(EngineConfig base, KnockoutConfig knockout) {
        return new EngineConfig(base.buildUpAndMidfieldDuration(), base.attackingThirdDuration(),
                base.dribbleProbability(), base.noTeammateDribbleThreshold(), base.stoppage(), base.shot(),
                base.setPiece(), base.cross(), base.counterAttack(), base.playStyles(), base.foul(), base.offside(),
                base.injury(), base.lineup(), base.zonePresence(), base.fatigue(), base.homeAdvantage(), knockout);
    }
}

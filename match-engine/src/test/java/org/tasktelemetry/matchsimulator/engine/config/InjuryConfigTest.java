package org.tasktelemetry.matchsimulator.engine.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.EnumMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tasktelemetry.matchsimulator.engine.event.FoulSeverity;

class InjuryConfigTest {

    private static final DurationRange DURATION = new DurationRange(60, 150);
    private static final double EXACT = 1e-12;

    @Test
    void defaultsGiveAnInjuryProbabilityAboveZeroAndBelowOne() {
        assertThat(InjuryConfig.defaults().probabilityPerAction()).isStrictlyBetween(0.0, 1.0);
    }

    @Test
    void defaultsTakeBetweenSixtyAndOneHundredFiftySecondsPerInjury() {
        assertThat(InjuryConfig.defaults().duration()).isEqualTo(new DurationRange(60, 150));
    }

    @Test
    void defaultsHoldTheSeverityShares() {
        InjuryConfig defaults = InjuryConfig.defaults();

        assertThat(defaults.lightShare()).isEqualTo(0.60, within(EXACT));
        assertThat(defaults.mediumShare()).isEqualTo(0.30, within(EXACT));
        assertThat(defaults.seriousShare()).isEqualTo(0.10, within(EXACT));
    }

    @Test
    void defaultsHoldTheNeutralStaminaAndTheSlope() {
        InjuryConfig defaults = InjuryConfig.defaults();

        assertThat(defaults.neutralStamina()).isEqualTo(70);
        assertThat(defaults.staminaSlope()).isEqualTo(0.03, within(EXACT));
    }

    @Test
    void defaultsHoldAFoulInjuryProbabilityForEverySeverityOfFoul() {
        Map<FoulSeverity, Double> probability = InjuryConfig.defaults().foulInjuryProbability();

        assertThat(probability).containsOnlyKeys(FoulSeverity.values());
        assertThat(probability.get(FoulSeverity.LIGHT)).isEqualTo(0.003, within(EXACT));
        assertThat(probability.get(FoulSeverity.HARD)).isEqualTo(0.012, within(EXACT));
        assertThat(probability.get(FoulSeverity.RECKLESS)).isEqualTo(0.040, within(EXACT));
    }

    @Test
    void theTwoArgumentConstructorUsesTheDefaultsForTheOtherComponents() {
        InjuryConfig config = new InjuryConfig(0.01, DURATION);

        assertThat(config).isEqualTo(new InjuryConfig(0.01, DURATION, 0.60, 0.30, 70, 0.03,
                InjuryConfig.defaults().foulInjuryProbability()));
    }

    @Test
    void aZeroProbabilityIsAcceptedSoThatPartiesWithoutInjuriesCanBeConfigured() {
        assertThat(new InjuryConfig(0.0, DURATION).probabilityPerAction()).isZero();
    }

    @ParameterizedTest
    @ValueSource(doubles = {-0.1, 1.0, 1.1, Double.NaN})
    void rejectsAProbabilityOutsideZeroIncludedAndOneExcluded(double probability) {
        assertThatThrownBy(() -> new InjuryConfig(probability, DURATION))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("injury probability per action must be at least 0.0 and below 1.0");
    }

    @Test
    void rejectsAMissingDuration() {
        assertThatThrownBy(() -> new InjuryConfig(0.1, null)).isInstanceOf(NullPointerException.class);
    }

    @ParameterizedTest
    @ValueSource(doubles = {-0.1, 1.0, 1.1, Double.NaN})
    void rejectsALightShareOutsideZeroIncludedAndOneExcluded(double share) {
        assertThatThrownBy(() -> configWith(share, 0.0, 70, 0.03, foulProbability(0.003, 0.012, 0.040)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("light share must be at least 0.0 and below 1.0");
    }

    @ParameterizedTest
    @ValueSource(doubles = {-0.1, 1.1, Double.NaN})
    void rejectsAMediumShareOutsideZeroAndOne(double share) {
        assertThatThrownBy(() -> configWith(0.5, share, 70, 0.03, foulProbability(0.003, 0.012, 0.040)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("medium share must be between 0.0 and 1.0");
    }

    @Test
    void rejectsSharesThatAddUpToMoreThanOne() {
        assertThatThrownBy(() -> configWith(0.6, 0.5, 70, 0.03, foulProbability(0.003, 0.012, 0.040)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("light and medium shares must not add up to more than 1.0");
    }

    @Test
    void acceptsSharesThatAddUpToExactlyOne() {
        InjuryConfig config = configWith(0.6, 0.4, 70, 0.03, foulProbability(0.003, 0.012, 0.040));

        assertThat(config.seriousShare()).isZero();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 101})
    void rejectsANeutralStaminaOutsideTheScale(int neutralStamina) {
        assertThatThrownBy(() -> configWith(0.6, 0.3, neutralStamina, 0.03, foulProbability(0.003, 0.012, 0.040)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("neutral stamina must be between 1 and 100");
    }

    @ParameterizedTest
    @ValueSource(doubles = {-0.01, Double.POSITIVE_INFINITY, Double.NaN})
    void rejectsASlopeThatIsNegativeOrNotFinite(double slope) {
        assertThatThrownBy(() -> configWith(0.6, 0.3, 70, slope, foulProbability(0.003, 0.012, 0.040)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("stamina slope must not be negative and must be finite");
    }

    @Test
    void acceptsAZeroSlope() {
        assertThat(configWith(0.6, 0.3, 70, 0.0, foulProbability(0.003, 0.012, 0.040)).staminaSlope()).isZero();
    }

    @Test
    void rejectsAMissingFoulInjuryProbabilityMap() {
        assertThatThrownBy(() -> configWith(0.6, 0.3, 70, 0.03, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("foul injury probability must not be null");
    }

    @ParameterizedTest
    @ValueSource(strings = {"LIGHT", "HARD", "RECKLESS"})
    void rejectsAFoulInjuryProbabilityMapMissingASeverity(String missing) {
        Map<FoulSeverity, Double> incomplete = foulProbability(0.003, 0.012, 0.040);
        incomplete.remove(FoulSeverity.valueOf(missing));

        assertThatThrownBy(() -> configWith(0.6, 0.3, 70, 0.03, incomplete))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("foul injury probability needs a value for " + missing);
    }

    @ParameterizedTest
    @ValueSource(doubles = {-0.1, 1.0, Double.NaN})
    void rejectsAFoulInjuryProbabilityOutsideZeroIncludedAndOneExcluded(double probability) {
        Map<FoulSeverity, Double> invalid = foulProbability(0.003, probability, 0.040);

        assertThatThrownBy(() -> configWith(0.6, 0.3, 70, 0.03, invalid))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("foul injury probability for HARD must be at least 0.0 and below 1.0");
    }

    @Test
    void theFoulInjuryProbabilityMapIsACopyThatCannotBeChanged() {
        Map<FoulSeverity, Double> source = foulProbability(0.003, 0.012, 0.040);
        InjuryConfig config = configWith(0.6, 0.3, 70, 0.03, source);

        source.put(FoulSeverity.LIGHT, 0.5);

        assertThat(config.foulInjuryProbability().get(FoulSeverity.LIGHT)).isEqualTo(0.003, within(EXACT));
        assertThatThrownBy(() -> config.foulInjuryProbability().put(FoulSeverity.LIGHT, 0.1))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    private InjuryConfig configWith(double lightShare, double mediumShare, int neutralStamina, double slope,
            Map<FoulSeverity, Double> foulInjuryProbability) {
        return new InjuryConfig(0.002, DURATION, lightShare, mediumShare, neutralStamina, slope,
                foulInjuryProbability);
    }

    private Map<FoulSeverity, Double> foulProbability(double light, double hard, double reckless) {
        Map<FoulSeverity, Double> probability = new EnumMap<>(FoulSeverity.class);
        probability.put(FoulSeverity.LIGHT, light);
        probability.put(FoulSeverity.HARD, hard);
        probability.put(FoulSeverity.RECKLESS, reckless);
        return probability;
    }
}

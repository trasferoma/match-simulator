package org.tasktelemetry.matchsimulator.league.evolution;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.within;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.evolution.EvolutionProfile.RetirementCurve;

class RetirementRuleTest {

    private static final int DRAWS = 20000;
    private static final double ONE_POINT = 0.01;
    private static final PlayerAttributes BALANCED = new PlayerAttributes(50, 50, 50, 50, 50, 50, 50, 50, 50);

    private final EvolutionProfile profile = EvolutionProfile.defaults();
    private final RetirementRule rule = new RetirementRule(profile);

    @Test
    void beforeTheStartAgeNobodyRetiresAndNoRandomnessIsConsumed() {
        MatchRandom random = new MatchRandom(5);
        MatchRandom reference = new MatchRandom(5);
        Player player = playerOf(32, DevelopmentTraits.NEUTRAL, BALANCED);

        boolean retires = rule.retires(player, random);

        assertThat(retires).isFalse();
        assertThat(random.nextDouble()).isEqualTo(reference.nextDouble());
    }

    @Test
    void fromTheCertainAgeEveryoneRetiresEvenWithTheBestTraitsAndNoRandomnessIsConsumed() {
        DevelopmentTraits resilient = new DevelopmentTraits(100, 100);
        PlayerAttributes top = new PlayerAttributes(100, 100, 100, 100, 100, 100, 100, 100, 100);
        MatchRandom random = new MatchRandom(5);
        MatchRandom reference = new MatchRandom(5);

        assertThat(rule.retires(playerOf(35, resilient, top), random)).isTrue();
        assertThat(rule.retires(playerOf(36, resilient, top), random)).isTrue();
        assertThat(rule.retires(playerOf(Player.MAX_AGE, resilient, top), random)).isTrue();
        assertThat(random.nextDouble()).isEqualTo(reference.nextDouble());
    }

    @Test
    void insideTheWindowTheDecisionConsumesOneDraw() {
        MatchRandom random = new MatchRandom(11);
        MatchRandom reference = new MatchRandom(11);
        Player player = playerOf(33, DevelopmentTraits.NEUTRAL, BALANCED);

        boolean retires = rule.retires(player, random);

        assertThat(retires).isEqualTo(reference.nextDouble() < 0.15);
        assertThat(random.nextDouble()).isEqualTo(reference.nextDouble());
    }

    @Test
    void withNeutralTraitsAndBalancedValuesTheProbabilityIsTheOneOfTheAge() {
        Player atStart = playerOf(33, DevelopmentTraits.NEUTRAL, BALANCED);
        Player afterwards = playerOf(34, DevelopmentTraits.NEUTRAL, BALANCED);

        assertThat(frequencyOfRetirement(atStart)).isCloseTo(0.15, within(ONE_POINT));
        assertThat(frequencyOfRetirement(afterwards)).isCloseTo(0.35, within(ONE_POINT));
    }

    @Test
    void resilienceScalesTheProbabilityOfTheAge() {
        Player resilient = playerOf(34, new DevelopmentTraits(50, 80), BALANCED);
        Player fragile = playerOf(34, new DevelopmentTraits(50, 1), BALANCED);

        assertThat(frequencyOfRetirement(resilient)).isCloseTo(0.224, within(ONE_POINT));
        assertThat(frequencyOfRetirement(fragile)).isCloseTo(0.56, within(ONE_POINT));
    }

    @Test
    void aPhysicalDeclineRaisesTheProbabilityUpToTheLimit() {
        PlayerAttributes slightlyBehind = new PlayerAttributes(62, 62, 62, 62, 62, 60, 62, 62, 60);
        PlayerAttributes farBehind = new PlayerAttributes(70, 70, 70, 70, 70, 40, 70, 70, 40);

        Player slightly = playerOf(33, DevelopmentTraits.NEUTRAL, slightlyBehind);
        Player far = playerOf(34, DevelopmentTraits.NEUTRAL, farBehind);

        assertThat(frequencyOfRetirement(slightly)).isCloseTo(0.1967, within(ONE_POINT));
        assertThat(frequencyOfRetirement(far)).isCloseTo(0.60, within(ONE_POINT));
    }

    @Test
    void aPhysicalAheadOfTheRestLowersTheProbabilityUpToTheLimit() {
        PlayerAttributes physicalAhead = new PlayerAttributes(40, 40, 40, 40, 40, 80, 40, 40, 80);

        Player player = playerOf(34, DevelopmentTraits.NEUTRAL, physicalAhead);

        assertThat(frequencyOfRetirement(player)).isCloseTo(0.10, within(ONE_POINT));
    }

    @Test
    void aProfileWithLowAgesForcesTheRetirement() {
        RetirementCurve lowCurve = new RetirementCurve(20, 21, List.of(1000), 0, 0);
        EvolutionProfile defaults = EvolutionProfile.defaults();
        EvolutionProfile lowProfile = new EvolutionProfile(defaults.physical(), defaults.technical(),
                defaults.experience(), defaults.talentScale(), defaults.resilienceScale(), defaults.results(),
                lowCurve);
        RetirementRule lowRule = new RetirementRule(lowProfile);
        Player player = playerOf(20, DevelopmentTraits.NEUTRAL, BALANCED);

        assertThat(lowRule.retires(player, new MatchRandom(3))).isTrue();
    }

    @Test
    void theRetirementCurveRejectsAgesOutOfOrderOrBeyondTheMaximumPlayerAge() {
        List<Integer> oneAge = List.of(100);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new RetirementCurve(34, 33, List.of(), 30, 250));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new RetirementCurve(44, Player.MAX_AGE + 1, oneAge, 30, 250));
    }

    @Test
    void theRetirementCurveNeedsOneProbabilityForEachAgeBeforeTheCertainAge() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new RetirementCurve(33, 35, List.of(150), 30, 250));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new RetirementCurve(33, 34, List.of(1001), 30, 250));
    }

    private double frequencyOfRetirement(Player player) {
        MatchRandom random = new MatchRandom(2024);
        int retirements = 0;
        for (int draw = 0; draw < DRAWS; draw++) {
            if (rule.retires(player, random)) {
                retirements++;
            }
        }
        return (double) retirements / DRAWS;
    }

    private static Player playerOf(int age, DevelopmentTraits traits, PlayerAttributes attributes) {
        return new Player("Rossi", Role.DEFENDER, age, attributes, traits);
    }
}

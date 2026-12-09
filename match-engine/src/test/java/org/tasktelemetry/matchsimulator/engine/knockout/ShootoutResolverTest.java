package org.tasktelemetry.matchsimulator.engine.knockout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.TestTeams;
import org.tasktelemetry.matchsimulator.engine.config.KnockoutConfig;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class ShootoutResolverTest {

    private static final int TRIALS = 5000;
    private static final int NEUTRAL = 50;
    private static final int STRONG = 95;
    private static final int WEAK = 20;
    private static final double EXACT = 1e-12;

    private final KnockoutConfig config = KnockoutConfig.defaults();

    @Test
    void theProbabilityOfScoringIsTheBaseOneForANeutralShooterAgainstANeutralGoalkeeper() {
        ShootoutResolver resolver = resolverWithSeed(1L);

        double probability = resolver.scoringProbability(shooter(NEUTRAL), goalkeeper(NEUTRAL));

        assertThat(probability).isCloseTo(config.baseScoringProbability(), within(EXACT));
    }

    @Test
    void theProbabilityStaysBetweenTheMinimumAndTheMaximumOfTheConfiguration() {
        KnockoutConfig narrow = narrowConfig();
        ShootoutResolver resolver = new ShootoutResolver(narrow, new MatchRandom(1L));

        double best = resolver.scoringProbability(shooter(PlayerAttributes.MAX_VALUE),
                goalkeeper(PlayerAttributes.MIN_VALUE));
        double worst = resolver.scoringProbability(shooter(PlayerAttributes.MIN_VALUE),
                goalkeeper(PlayerAttributes.MAX_VALUE));

        assertThat(best).isEqualTo(narrow.maximumScoringProbability());
        assertThat(worst).isEqualTo(narrow.minimumScoringProbability());
    }

    @Test
    void theBetterShooterScoresMoreOverManyKicks() {
        ShootoutResolver resolver = resolverWithSeed(7L);

        int strongScored = countOutcome(resolver, shooter(STRONG), goalkeeper(NEUTRAL), ShootoutKickOutcome.SCORED);
        int weakScored = countOutcome(resolver, shooter(WEAK), goalkeeper(NEUTRAL), ShootoutKickOutcome.SCORED);

        assertThat(strongScored).isGreaterThan(weakScored);
    }

    @Test
    void theBetterGoalkeeperSavesMoreOverManyKicks() {
        ShootoutResolver resolver = resolverWithSeed(11L);

        int strongSaves = countOutcome(resolver, shooter(NEUTRAL), goalkeeper(STRONG), ShootoutKickOutcome.SAVED);
        int weakSaves = countOutcome(resolver, shooter(NEUTRAL), goalkeeper(WEAK), ShootoutKickOutcome.SAVED);

        assertThat(strongSaves).isGreaterThan(weakSaves);
    }

    @Test
    void everyOutcomeOfTheKickHappensOverManyKicks() {
        ShootoutResolver resolver = resolverWithSeed(3L);

        for (ShootoutKickOutcome outcome : ShootoutKickOutcome.values()) {
            int count = countOutcome(resolver, shooter(NEUTRAL), goalkeeper(NEUTRAL), outcome);

            assertThat(count).as(outcome.name()).isPositive();
        }
    }

    @Test
    void theSameSeedGivesTheSameOutcomesAndAnotherSeedGivesOthers() {
        List<ShootoutKickOutcome> first = outcomesOf(resolverWithSeed(5L));
        List<ShootoutKickOutcome> second = outcomesOf(resolverWithSeed(5L));
        List<ShootoutKickOutcome> other = outcomesOf(resolverWithSeed(6L));

        assertThat(first).containsExactlyElementsOf(second);
        assertThat(other).isNotEqualTo(first);
    }

    private KnockoutConfig narrowConfig() {
        return new KnockoutConfig(config.extraTimeStoppageMinutes(), config.kicksPerSide(),
                config.baseScoringProbability(), config.shooterWeight() * 10, config.goalkeeperWeight() * 10,
                config.neutralAttribute(), 0.70, 0.80, config.offTargetShare());
    }

    private ShootoutResolver resolverWithSeed(long seed) {
        return new ShootoutResolver(config, new MatchRandom(seed));
    }

    private int countOutcome(ShootoutResolver resolver, Player shooter, Player goalkeeper,
            ShootoutKickOutcome wanted) {
        int count = 0;
        for (int trial = 0; trial < TRIALS; trial++) {
            ShootoutKickOutcome outcome = resolver.resolveKick(shooter, goalkeeper);
            count += outcome == wanted ? 1 : 0;
        }
        return count;
    }

    private List<ShootoutKickOutcome> outcomesOf(ShootoutResolver resolver) {
        List<ShootoutKickOutcome> outcomes = new ArrayList<>();
        for (int trial = 0; trial < 100; trial++) {
            outcomes.add(resolver.resolveKick(shooter(NEUTRAL), goalkeeper(NEUTRAL)));
        }
        return outcomes;
    }

    private Player shooter(int shooting) {
        PlayerAttributes attributes = TestTeams.withShootingAndGoalkeeping(shooting, NEUTRAL);
        return TestTeams.player("shooter", Role.FORWARD, attributes);
    }

    private Player goalkeeper(int goalkeeping) {
        PlayerAttributes attributes = TestTeams.withShootingAndGoalkeeping(NEUTRAL, goalkeeping);
        return TestTeams.player("goalkeeper", Role.GOALKEEPER, attributes);
    }
}

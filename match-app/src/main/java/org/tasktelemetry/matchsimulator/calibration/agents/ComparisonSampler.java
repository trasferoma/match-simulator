package org.tasktelemetry.matchsimulator.calibration.agents;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.random.RandomGenerator;
import java.util.random.RandomGeneratorFactory;

import org.tasktelemetry.matchsimulator.calibration.LeagueGenerator;
import org.tasktelemetry.matchsimulator.calibration.tactics.TacticVariant;
import org.tasktelemetry.matchsimulator.calibration.tactics.TacticalMatchPreparation;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;

final class ComparisonSampler {

    private static final String SEED_ALGORITHM = "L64X128MixRandom";
    private static final int TESTED_TEAM_INDEX = 0;
    private static final int OPPONENT_TEAM_INDEX = 1;

    private final LeagueGenerator generator;
    private final long seed;

    ComparisonSampler(LeagueGenerator generator, long seed) {
        this.generator = Objects.requireNonNull(generator, "generator must not be null");
        this.seed = seed;
    }

    record Pairing(Squad tested, Squad opponent, MatchSide testedSide, long matchSeed) {

        PreparedMatch preparedWith(TacticalMatchPreparation preparation, TacticVariant testedTactic,
                TacticVariant opponentTactic) {
            return switch (testedSide) {
                case HOME -> preparation.prepare(tested, testedTactic, opponent, opponentTactic);
                case AWAY -> preparation.prepare(opponent, opponentTactic, tested, testedTactic);
            };
        }
    }

    List<Pairing> draw(int count, int testedStrength, int opponentStrength) {
        RandomGeneratorFactory<RandomGenerator> factory = RandomGeneratorFactory.of(SEED_ALGORITHM);
        RandomGenerator seeds = factory.create(seed);
        List<Pairing> pairings = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            long squadSeed = seeds.nextLong();
            long matchSeed = seeds.nextLong();
            MatchRandom squadRandom = new MatchRandom(squadSeed);
            Squad tested = generator.generateSquad(TESTED_TEAM_INDEX, testedStrength, squadRandom);
            Squad opponent = generator.generateSquad(OPPONENT_TEAM_INDEX, opponentStrength, squadRandom);
            MatchSide testedSide = index % 2 == 0 ? MatchSide.HOME : MatchSide.AWAY;
            Pairing pairing = new Pairing(tested, opponent, testedSide, matchSeed);
            pairings.add(pairing);
        }
        return pairings;
    }
}

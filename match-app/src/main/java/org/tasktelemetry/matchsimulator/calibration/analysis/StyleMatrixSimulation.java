package org.tasktelemetry.matchsimulator.calibration.analysis;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.random.RandomGenerator;

import org.tasktelemetry.matchsimulator.calibration.LeagueGenerator;
import org.tasktelemetry.matchsimulator.coach.Coach;
import org.tasktelemetry.matchsimulator.coach.MatchCoaches;
import org.tasktelemetry.matchsimulator.coach.lineup.PreMatchDecision;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.live.LiveMatch;
import org.tasktelemetry.matchsimulator.live.MatchObserver;
import org.tasktelemetry.matchsimulator.live.MatchPreparation;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.live.SilentObserver;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.MatchSummaryCalculator;

final class StyleMatrixSimulation {

    private static final int TESTED_TEAM_INDEX = 0;
    private static final int OPPONENT_TEAM_INDEX = 1;

    private final AnalysisBenchConfig config;
    private final LeagueGenerator generator;
    private final MatchPreparation preparation;
    private final LiveMatch liveMatch;
    private final MatchObserver silentObserver;
    private final MatchSummaryCalculator summaryCalculator;

    StyleMatrixSimulation(AnalysisBenchConfig config, LeagueGenerator generator, MatchPreparation preparation,
            LiveMatch liveMatch) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.generator = Objects.requireNonNull(generator, "generator must not be null");
        this.preparation = Objects.requireNonNull(preparation, "match preparation must not be null");
        this.liveMatch = Objects.requireNonNull(liveMatch, "live match must not be null");
        this.silentObserver = new SilentObserver();
        this.summaryCalculator = new MatchSummaryCalculator();
    }

    StyleMatrixMeasurement simulate() {
        RandomGenerator seeds = config.newSeedSequence();
        Map<StylePair, List<Double>> advantages = emptyAdvantages();
        for (int index = 0; index < config.matrixSamples(); index++) {
            MatrixSample sample = drawSample(index, seeds);
            PreparedMatch automatic = prepareAutomatically(sample);
            collectAdvantages(sample, automatic, advantages);
        }
        return new StyleMatrixMeasurement(advantages);
    }

    private Map<StylePair, List<Double>> emptyAdvantages() {
        Map<StylePair, List<Double>> advantages = new LinkedHashMap<>();
        for (StylePair pair : StylePair.all()) {
            List<Double> samples = new ArrayList<>();
            advantages.put(pair, samples);
        }
        return advantages;
    }

    private MatrixSample drawSample(int index, RandomGenerator seeds) {
        long squadSeed = seeds.nextLong();
        long matchSeed = seeds.nextLong();
        MatchRandom squadRandom = new MatchRandom(squadSeed);
        int strength = config.matrixStrength();
        Squad tested = generator.generateSquad(TESTED_TEAM_INDEX, strength, squadRandom);
        Squad opponent = generator.generateSquad(OPPONENT_TEAM_INDEX, strength, squadRandom);
        boolean isTestedAtHome = index % 2 == 0;
        return new MatrixSample(tested, opponent, isTestedAtHome, matchSeed);
    }

    private PreparedMatch prepareAutomatically(MatrixSample sample) {
        if (sample.isTestedAtHome()) {
            return preparation.prepare(sample.tested(), sample.opponent());
        }
        return preparation.prepare(sample.opponent(), sample.tested());
    }

    private void collectAdvantages(MatrixSample sample, PreparedMatch automatic,
            Map<StylePair, List<Double>> advantages) {
        for (StylePair pair : StylePair.all()) {
            double advantage = measureAdvantage(sample, automatic, pair);
            List<Double> samples = advantages.get(pair);
            samples.add(advantage);
        }
    }

    private double measureAdvantage(MatrixSample sample, PreparedMatch automatic, StylePair pair) {
        double playingFirst = testedGoalDifference(sample, automatic, pair.first(), pair.second());
        double playingSecond = testedGoalDifference(sample, automatic, pair.second(), pair.first());
        return (playingFirst - playingSecond) / 2;
    }

    private double testedGoalDifference(MatrixSample sample, PreparedMatch automatic, PlayStyle testedStyle,
            PlayStyle opponentStyle) {
        PreparedMatch prepared = imposeStyles(automatic, sample.isTestedAtHome(), testedStyle, opponentStyle);
        List<MatchEvent> events = liveMatch.play(prepared, sample.matchSeed(), silentObserver);
        MatchSummary summary = summaryCalculator.summarize(events);
        Score fieldScore = summary.fieldScore();
        MatchSide testedSide = sample.isTestedAtHome() ? MatchSide.HOME : MatchSide.AWAY;
        return fieldScore.leadOf(testedSide);
    }

    private PreparedMatch imposeStyles(PreparedMatch automatic, boolean isTestedAtHome, PlayStyle testedStyle,
            PlayStyle opponentStyle) {
        PlayStyle homeStyle = isTestedAtHome ? testedStyle : opponentStyle;
        PlayStyle awayStyle = isTestedAtHome ? opponentStyle : testedStyle;
        PreMatchDecision homeDecision = restyle(automatic.homeDecision(), homeStyle);
        PreMatchDecision awayDecision = restyle(automatic.awayDecision(), awayStyle);
        MatchCoaches coaches = hireIdleCoaches();
        return new PreparedMatch(homeDecision, awayDecision, automatic.names(), coaches);
    }

    private PreMatchDecision restyle(PreMatchDecision decision, PlayStyle style) {
        Team team = decision.team();
        Team restyled = new Team(team.name(), style, team.starters(), team.bench(), team.startingSectors());
        return new PreMatchDecision(restyled, decision.evaluation(), decision.band(), decision.formation(),
                decision.rosterOrder());
    }

    private MatchCoaches hireIdleCoaches() {
        Coach homeCoach = new IdleCoach();
        Coach awayCoach = new IdleCoach();
        return new MatchCoaches(homeCoach, awayCoach);
    }

    private record MatrixSample(Squad tested, Squad opponent, boolean isTestedAtHome, long matchSeed) {

        MatrixSample {
            Objects.requireNonNull(tested, "tested squad must not be null");
            Objects.requireNonNull(opponent, "opponent squad must not be null");
        }
    }
}

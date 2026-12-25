package org.tasktelemetry.matchsimulator.calibration.agents;

import static org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.number;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.calibration.agents.ComparisonSampler.Pairing;
import org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.Outcome;
import org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.Row;
import org.tasktelemetry.matchsimulator.calibration.tactics.TacticVariant;
import org.tasktelemetry.matchsimulator.calibration.tactics.TacticalMatchPreparation;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.SimulationEngine;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;

final class StrengthCurveMeter {

    private static final String CRITERION = "8";
    private static final double MAXIMUM_OUTCOME_GAP = 5.0;
    private static final double MAXIMUM_SIDE_GAP = 4.0;
    private static final int EQUAL_STRENGTH = 65;
    private static final int SIDE_BALANCE_MULTIPLIER = 2;
    private static final double NEUTRAL_HOME_ADVANTAGE = 1.0;
    private static final double PERCENT = 100.0;
    private static final StrengthPair EVEN_PAIR = new StrengthPair(65, 65);
    private static final StrengthPair SLIGHT_EDGE_PAIR = new StrengthPair(69, 65);
    private static final StrengthPair CLEAR_EDGE_PAIR = new StrengthPair(75, 60);
    private static final List<StrengthPair> PAIRS = List.of(EVEN_PAIR, SLIGHT_EDGE_PAIR, CLEAR_EDGE_PAIR);

    private final ComparisonSampler sampler;
    private final MatchRunner runner;
    private final TacticalMatchPreparation preparation;
    private final TacticVariant reference;

    StrengthCurveMeter(ComparisonSampler sampler, MatchRunner runner, TacticalMatchPreparation preparation,
            TacticVariant reference) {
        this.sampler = Objects.requireNonNull(sampler, "sampler must not be null");
        this.runner = Objects.requireNonNull(runner, "match runner must not be null");
        this.preparation = Objects.requireNonNull(preparation, "match preparation must not be null");
        this.reference = Objects.requireNonNull(reference, "reference tactic must not be null");
    }

    private record StrengthPair(int tested, int opponent) {

        private String label() {
            return tested + "-" + opponent;
        }
    }

    private record Balance(int matches, int wins, int draws, int losses, int goals, int shots) {

        private Balance plus(Balance other) {
            return new Balance(matches + other.matches, wins + other.wins, draws + other.draws,
                    losses + other.losses, goals + other.goals, shots + other.shots);
        }

        private double winPercent() {
            return PERCENT * wins / matches;
        }

        private double drawPercent() {
            return PERCENT * draws / matches;
        }

        private double lossPercent() {
            return PERCENT * losses / matches;
        }

        private double largestGapTo(Balance other) {
            double winDifference = winPercent() - other.winPercent();
            double drawDifference = drawPercent() - other.drawPercent();
            double lossDifference = lossPercent() - other.lossPercent();
            double winGap = Math.abs(winDifference);
            double drawGap = Math.abs(drawDifference);
            double lossGap = Math.abs(lossDifference);
            double largerOfTwo = Math.max(winGap, drawGap);
            return Math.max(largerOfTwo, lossGap);
        }

        private String outcomes() {
            double winPercent = winPercent();
            double drawPercent = drawPercent();
            double lossPercent = lossPercent();
            String winText = number(winPercent, 1);
            String drawText = number(drawPercent, 1);
            String lossText = number(lossPercent, 1);
            return winText + "/" + drawText + "/" + lossText;
        }

        private String volume() {
            String goalsText = number((double) goals / matches, 2);
            String shotsText = number((double) shots / matches, 1);
            return "gol " + goalsText + ", tiri " + shotsText;
        }
    }

    List<Row> measure(int matchesPerPair) {
        List<Row> rows = new ArrayList<>();
        for (StrengthPair pair : PAIRS) {
            List<Row> pairRows = measurePair(pair, matchesPerPair);
            rows.addAll(pairRows);
        }
        List<Row> sideRows = measureSides(matchesPerPair * SIDE_BALANCE_MULTIPLIER);
        rows.addAll(sideRows);
        return rows;
    }

    private List<Row> measurePair(StrengthPair pair, int matches) {
        List<Pairing> pairings = sampler.draw(matches, pair.tested(), pair.opponent());
        EngineConfig rules = EngineConfig.defaults();
        Balance current = balanceOfTested(pairings, EngineChoice.CURRENT, rules);
        Balance agents = balanceOfTested(pairings, EngineChoice.AGENTS, rules);
        double gap = agents.largestGapTo(current);
        String label = pair.label();
        String threshold = "scarto massimo <= " + number(MAXIMUM_OUTCOME_GAP, 1) + " punti";
        String value = "nuovo " + agents.outcomes() + " | attuale " + current.outcomes() + ", scarto "
                + number(gap, 1);
        Outcome outcome = Outcome.of(gap <= MAXIMUM_OUTCOME_GAP);
        Row outcomes = new Row(CRITERION, "vittorie/pari/sconfitte % " + label, threshold, value, outcome);
        String volumes = "nuovo " + agents.volume() + " | attuale " + current.volume();
        Row volume = Row.info(CRITERION, "gol e tiri a partita " + label + " (bersaglio di massima 2-4 e 18-32)",
                volumes);
        return List.of(outcomes, volume);
    }

    private List<Row> measureSides(int matches) {
        List<Pairing> pairings = sampler.draw(matches, EQUAL_STRENGTH, EQUAL_STRENGTH);
        EngineConfig rules = neutralRules();
        Balance agents = balanceOfHome(pairings, EngineChoice.AGENTS, rules);
        Balance current = balanceOfHome(pairings, EngineChoice.CURRENT, rules);
        double sideDifference = agents.winPercent() - agents.lossPercent();
        double gap = Math.abs(sideDifference);
        String measure = "casa/pari/trasferta % a parità, senza fattore campo";
        String threshold = "scarto fra i lati <= " + number(MAXIMUM_SIDE_GAP, 1) + " punti";
        String value = agents.outcomes() + ", scarto " + number(gap, 1);
        Outcome outcome = Outcome.of(gap <= MAXIMUM_SIDE_GAP);
        Row agentRow = new Row(CRITERION, measure + " (nuovo)", threshold, value, outcome);
        String currentValue = current.outcomes();
        Row currentRow = Row.info(CRITERION, measure + " (attuale)", currentValue);
        return List.of(agentRow, currentRow);
    }

    private Balance balanceOfTested(List<Pairing> pairings, EngineChoice choice, EngineConfig rules) {
        SimulationEngine engine = choice.create(rules);
        List<Balance> balances = runner.measureAll(pairings,
                pairing -> balanceOf(pairing, engine, pairing.testedSide()));
        return total(balances);
    }

    private Balance balanceOfHome(List<Pairing> pairings, EngineChoice choice, EngineConfig rules) {
        SimulationEngine engine = choice.create(rules);
        List<Balance> balances = runner.measureAll(pairings,
                pairing -> balanceOf(pairing, engine, MatchSide.HOME));
        return total(balances);
    }

    private Balance balanceOf(Pairing pairing, SimulationEngine engine, MatchSide observed) {
        PreparedMatch prepared = pairing.preparedWith(preparation, reference, reference);
        MatchSummary summary = runner.summaryOf(engine, prepared, pairing.matchSeed());
        Score score = summary.officialScore();
        int lead = score.leadOf(observed);
        int wins = lead > 0 ? 1 : 0;
        int draws = lead == 0 ? 1 : 0;
        int losses = lead < 0 ? 1 : 0;
        int goals = score.home() + score.away();
        int shots = summary.home().shots() + summary.away().shots();
        return new Balance(1, wins, draws, losses, goals, shots);
    }

    private Balance total(List<Balance> balances) {
        return balances.stream()
                .reduce(Balance::plus)
                .orElseThrow();
    }

    private static EngineConfig neutralRules() {
        EngineConfig base = EngineConfig.defaults();
        return new EngineConfig(base.buildUpAndMidfieldDuration(), base.attackingThirdDuration(),
                base.dribbleProbability(), base.noTeammateDribbleThreshold(), base.stoppage(), base.shot(),
                base.setPiece(), base.cross(), base.counterAttack(), base.playStyles(), base.foul(), base.offside(),
                base.injury(), base.lineup(), base.zonePresence(), base.fatigue(), NEUTRAL_HOME_ADVANTAGE,
                base.knockout());
    }
}

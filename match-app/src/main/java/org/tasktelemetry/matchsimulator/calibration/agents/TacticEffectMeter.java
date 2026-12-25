package org.tasktelemetry.matchsimulator.calibration.agents;

import static org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.number;
import static org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.signed;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.DoubleStream;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.calibration.agents.ComparisonSampler.Pairing;
import org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.Outcome;
import org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.Row;
import org.tasktelemetry.matchsimulator.calibration.tactics.TacticVariant;
import org.tasktelemetry.matchsimulator.calibration.tactics.TacticVariants;
import org.tasktelemetry.matchsimulator.calibration.tactics.TacticalMatchPreparation;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.SimulationEngine;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.summary.ContourCounters;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;

final class TacticEffectMeter {

    private static final String STYLE_CRITERION = "9";
    private static final String FORMATION_CRITERION = "22";
    private static final double MINIMUM_SHIFT = 0.08;
    private static final double MAXIMUM_SHIFT = 0.35;
    private static final double MAXIMUM_CAUTIOUS_SHARE = 2.0 / 3.0;
    private static final int WIN_POINTS = 3;
    private static final int DRAW_POINTS = 1;

    private final ComparisonSampler sampler;
    private final MatchRunner runner;
    private final TacticalMatchPreparation preparation;
    private final TacticVariants variants;
    private final Map<ReferenceKey, Tally> referenceTallies = new LinkedHashMap<>();

    TacticEffectMeter(ComparisonSampler sampler, MatchRunner runner, TacticalMatchPreparation preparation,
            TacticVariants variants) {
        this.sampler = Objects.requireNonNull(sampler, "sampler must not be null");
        this.runner = Objects.requireNonNull(runner, "match runner must not be null");
        this.preparation = Objects.requireNonNull(preparation, "match preparation must not be null");
        this.variants = Objects.requireNonNull(variants, "variants must not be null");
    }

    private enum Opposition {
        WEAKER(69, 65),
        EVEN(65, 65),
        STRONGER(65, 69);

        private final int tested;
        private final int opponent;

        Opposition(int tested, int opponent) {
            this.tested = tested;
            this.opponent = opponent;
        }
    }

    private record ReferenceKey(EngineChoice engine, Opposition opposition, int matches) {
    }

    private record Tally(int matches, int points, int cautions, int injuries) {

        private Tally plus(Tally other) {
            return new Tally(matches + other.matches, points + other.points, cautions + other.cautions,
                    injuries + other.injuries);
        }

        private static Tally sum(List<Tally> tallies) {
            return tallies.stream()
                    .reduce(Tally::plus)
                    .orElseThrow();
        }
    }

    private record Effect(List<Tally> tried, List<Tally> reference) {

        private double shiftAgainst(Opposition opposition) {
            Tally variant = tried.get(opposition.ordinal());
            Tally baseline = reference.get(opposition.ordinal());
            return (double) (variant.points() - baseline.points()) / variant.matches();
        }

        private DoubleStream shifts() {
            return Stream.of(Opposition.values())
                    .mapToDouble(this::shiftAgainst);
        }

        private double bestShift() {
            return shifts().max().orElseThrow();
        }

        private double worstShift() {
            return shifts().min().orElseThrow();
        }

        private double meanShift() {
            return shifts().average().orElseThrow();
        }

        private double largestShift() {
            double bestShift = bestShift();
            double worstShift = worstShift();
            double best = Math.abs(bestShift);
            double worst = Math.abs(worstShift);
            return Math.max(best, worst);
        }

        private String describeShifts() {
            return shifts()
                    .mapToObj(EngineComparisonReport::signed)
                    .collect(Collectors.joining(" / "));
        }
    }

    List<Row> measureStyles(int matches, Set<PlayStyle> wanted) {
        PlayStyle referenceStyle = variants.reference().style();
        List<TacticVariant> styleVariants = variants.all().stream()
                .filter(variant -> variant.style() != referenceStyle)
                .filter(variant -> wanted.contains(variant.style()))
                .toList();
        List<Row> rows = new ArrayList<>();
        for (TacticVariant variant : styleVariants) {
            Effect agents = effectOf(variant, EngineChoice.AGENTS, matches);
            List<Row> agentRows = judgeStyle(variant.style(), agents);
            rows.addAll(agentRows);
            Effect current = effectOf(variant, EngineChoice.CURRENT, matches);
            String measure = "stile " + variant.style() + " (attuale), punti contro più debole / pari / più forte";
            String value = describeStyle(current);
            Row currentRow = Row.info(STYLE_CRITERION, measure, value);
            rows.add(currentRow);
        }
        return rows;
    }

    List<Row> measureFormations(int matches) {
        TacticVariant reference = variants.reference();
        List<TacticVariant> formationVariants = variants.all().stream()
                .filter(variant -> !variant.formation().equals(reference.formation()))
                .toList();
        List<Row> rows = new ArrayList<>();
        List<Effect> agentEffects = new ArrayList<>();
        for (TacticVariant variant : formationVariants) {
            Effect agents = effectOf(variant, EngineChoice.AGENTS, matches);
            agentEffects.add(agents);
            Effect current = effectOf(variant, EngineChoice.CURRENT, matches);
            String label = variant.formation().label();
            Row agentRow = judgeFormation(label, agents);
            rows.add(agentRow);
            String measure = "modulo " + label + " (attuale), punti contro più debole / pari / più forte";
            String value = current.describeShifts();
            Row currentRow = Row.info(FORMATION_CRITERION, measure, value);
            rows.add(currentRow);
        }
        List<Row> overall = judgeFormationsTogether(agentEffects);
        rows.addAll(overall);
        return rows;
    }

    private List<Row> judgeStyle(PlayStyle style, Effect effect) {
        if (style.isSituational()) {
            return judgeCaution(style, effect);
        }
        String measure = "stile " + style + " (nuovo), punti contro più debole / pari / più forte";
        String threshold = "+" + number(MINIMUM_SHIFT, 2) + " in un caso, -" + number(MINIMUM_SHIFT, 2)
                + " in un altro, mai oltre " + number(MAXIMUM_SHIFT, 2);
        boolean passed = effect.bestShift() >= MINIMUM_SHIFT && effect.worstShift() <= -MINIMUM_SHIFT
                && effect.largestShift() <= MAXIMUM_SHIFT;
        String value = describeStyle(effect);
        Outcome outcome = Outcome.of(passed);
        Row row = new Row(STYLE_CRITERION, measure, threshold, value, outcome);
        if (style != PlayStyle.ATTACKING) {
            return List.of(row);
        }
        Row weakerSideRow = judgeAttackingWhenWeaker(effect);
        return List.of(row, weakerSideRow);
    }

    private Row judgeAttackingWhenWeaker(Effect effect) {
        double shift = effect.shiftAgainst(Opposition.STRONGER);
        String value = signed(shift);
        Outcome outcome = Outcome.of(shift <= 0);
        return new Row(STYLE_CRITERION, "l'offensivo non conviene alla squadra più debole", "<= 0", value, outcome);
    }

    private List<Row> judgeCaution(PlayStyle style, Effect effect) {
        double meanShift = effect.meanShift();
        String measure = "stile " + style + " (nuovo)";
        String value = describeStyle(effect);
        Outcome costOutcome = Outcome.of(meanShift < 0);
        Row cost = new Row(STYLE_CRITERION, measure + " costa punti", "media dei tre casi < 0", value, costOutcome);
        Tally tried = Tally.sum(effect.tried());
        Tally reference = Tally.sum(effect.reference());
        Row cautions = judgeReduction(measure + ", ammonizioni", tried.cautions(), reference.cautions());
        Row injuries = judgeReduction(measure + ", infortuni", tried.injuries(), reference.injuries());
        return List.of(cost, cautions, injuries);
    }

    private Row judgeReduction(String measure, int tried, int reference) {
        String threshold = "almeno un terzo in meno dell'equilibrato";
        String value = tried + " contro " + reference;
        if (reference == 0) {
            return new Row(STYLE_CRITERION, measure, threshold, value, Outcome.NOT_MEASURABLE);
        }
        Outcome outcome = Outcome.of(tried <= MAXIMUM_CAUTIOUS_SHARE * reference);
        return new Row(STYLE_CRITERION, measure, threshold, value, outcome);
    }

    private String describeStyle(Effect effect) {
        Tally tried = Tally.sum(effect.tried());
        Tally reference = Tally.sum(effect.reference());
        String shifts = effect.describeShifts();
        String cautions = perMatch(tried.cautions(), tried.matches());
        String referenceCautions = perMatch(reference.cautions(), reference.matches());
        String injuries = perMatch(tried.injuries(), tried.matches());
        String referenceInjuries = perMatch(reference.injuries(), reference.matches());
        return shifts + "; a partita ammonizioni " + cautions + " (equilibrato " + referenceCautions
                + "), infortuni " + injuries + " (equilibrato " + referenceInjuries + ")";
    }

    private String perMatch(int total, int matches) {
        return number((double) total / matches, 2);
    }

    private Row judgeFormation(String label, Effect effect) {
        double largest = effect.largestShift();
        String measure = "modulo " + label + " (nuovo), punti contro più debole / pari / più forte";
        String threshold = "almeno " + number(MINIMUM_SHIFT, 2) + " in un caso, mai oltre "
                + number(MAXIMUM_SHIFT, 2);
        String value = effect.describeShifts();
        Outcome outcome = Outcome.of(largest >= MINIMUM_SHIFT && largest <= MAXIMUM_SHIFT);
        return new Row(FORMATION_CRITERION, measure, threshold, value, outcome);
    }

    private List<Row> judgeFormationsTogether(List<Effect> effects) {
        double best = effects.stream()
                .mapToDouble(Effect::bestShift)
                .max()
                .orElseThrow();
        double worst = effects.stream()
                .mapToDouble(Effect::worstShift)
                .min()
                .orElseThrow();
        String bestValue = signed(best);
        String worstValue = signed(worst);
        Outcome gaining = Outcome.of(best >= MINIMUM_SHIFT);
        Outcome losing = Outcome.of(worst <= -MINIMUM_SHIFT);
        String gainThreshold = ">= +" + number(MINIMUM_SHIFT, 2);
        String lossThreshold = "<= -" + number(MINIMUM_SHIFT, 2);
        Row gain = new Row(FORMATION_CRITERION, "almeno un modulo guadagna", gainThreshold, bestValue, gaining);
        Row loss = new Row(FORMATION_CRITERION, "almeno un modulo perde", lossThreshold, worstValue, losing);
        return List.of(gain, loss);
    }

    private Effect effectOf(TacticVariant variant, EngineChoice choice, int matches) {
        EngineConfig rules = EngineConfig.defaults();
        SimulationEngine engine = choice.create(rules);
        List<Tally> tried = new ArrayList<>();
        List<Tally> reference = new ArrayList<>();
        for (Opposition opposition : Opposition.values()) {
            List<Pairing> pairings = sampler.draw(matches, opposition.tested, opposition.opponent);
            Tally variantTally = play(pairings, engine, variant);
            ReferenceKey key = new ReferenceKey(choice, opposition, matches);
            Tally referenceTally = referenceTallies.computeIfAbsent(key,
                    absent -> play(pairings, engine, variants.reference()));
            tried.add(variantTally);
            reference.add(referenceTally);
        }
        return new Effect(tried, reference);
    }

    private Tally play(List<Pairing> pairings, SimulationEngine engine, TacticVariant tested) {
        List<Tally> tallies = runner.measureAll(pairings, pairing -> tallyOf(pairing, engine, tested));
        return Tally.sum(tallies);
    }

    private Tally tallyOf(Pairing pairing, SimulationEngine engine, TacticVariant tested) {
        PreparedMatch prepared = pairing.preparedWith(preparation, tested, variants.reference());
        MatchSummary summary = runner.summaryOf(engine, prepared, pairing.matchSeed());
        MatchSide side = pairing.testedSide();
        Score score = summary.officialScore();
        int lead = score.leadOf(side);
        int points = pointsFor(lead);
        ContourCounters contour = summary.statisticsOf(side).contour();
        return new Tally(1, points, contour.yellowCards(), contour.injuries());
    }

    private static int pointsFor(int lead) {
        if (lead > 0) {
            return WIN_POINTS;
        }
        return lead == 0 ? DRAW_POINTS : 0;
    }
}

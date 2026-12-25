package org.tasktelemetry.matchsimulator.calibration.agents;

import static org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.number;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.calibration.agents.ComparisonSampler.Pairing;
import org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.Row;
import org.tasktelemetry.matchsimulator.calibration.tactics.TacticVariant;
import org.tasktelemetry.matchsimulator.calibration.tactics.TacticalMatchPreparation;
import org.tasktelemetry.matchsimulator.engine.SimulationEngine;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;

final class TimingMeter {

    private static final String CRITERION = "14";
    private static final int STRENGTH = 65;
    private static final int WARM_UP_MATCHES = 5;
    private static final double NANOS_PER_SECOND = 1_000_000_000.0;

    private final ComparisonSampler sampler;
    private final MatchRunner runner;
    private final TacticalMatchPreparation preparation;
    private final TacticVariant reference;

    TimingMeter(ComparisonSampler sampler, MatchRunner runner, TacticalMatchPreparation preparation,
            TacticVariant reference) {
        this.sampler = Objects.requireNonNull(sampler, "sampler must not be null");
        this.runner = Objects.requireNonNull(runner, "match runner must not be null");
        this.preparation = Objects.requireNonNull(preparation, "match preparation must not be null");
        this.reference = Objects.requireNonNull(reference, "reference tactic must not be null");
    }

    private record Fixture(PreparedMatch prepared, long seed) {
    }

    List<Row> measure(int matches) {
        List<Fixture> warmUp = prepareFixtures(WARM_UP_MATCHES);
        List<Fixture> fixtures = prepareFixtures(matches);
        List<Row> rows = new ArrayList<>();
        for (EngineChoice choice : EngineChoice.values()) {
            EngineConfig rules = EngineConfig.defaults();
            SimulationEngine engine = choice.create(rules);
            warmUp.forEach(fixture -> play(fixture, engine));
            List<Row> engineRows = measureEngine(fixtures, engine, choice.label());
            rows.addAll(engineRows);
        }
        return rows;
    }

    private List<Fixture> prepareFixtures(int matches) {
        List<Pairing> pairings = sampler.draw(matches, STRENGTH, STRENGTH);
        return pairings.stream()
                .map(this::fixtureOf)
                .toList();
    }

    private Fixture fixtureOf(Pairing pairing) {
        PreparedMatch prepared = pairing.preparedWith(preparation, reference, reference);
        return new Fixture(prepared, pairing.matchSeed());
    }

    private List<Row> measureEngine(List<Fixture> fixtures, SimulationEngine engine, String label) {
        long started = System.nanoTime();
        fixtures.forEach(fixture -> play(fixture, engine));
        long oneByOne = System.nanoTime();
        runner.measureAll(fixtures, fixture -> play(fixture, engine));
        long together = System.nanoTime();
        double perMatch = (oneByOne - started) / NANOS_PER_SECOND / fixtures.size();
        double batch = (together - oneByOne) / NANOS_PER_SECOND;
        String singleValue = number(perMatch, 3) + " s";
        String batchValue = number(batch, 2) + " s";
        String singleMeasure = "PC, solo motore " + label
                + ", a partita su un thread (soglia 0,3 s: Pixel 7, partita completa)";
        String batchMeasure = "PC, solo motore " + label + ", " + fixtures.size() + " partite su "
                + runner.threads() + " thread";
        Row single = Row.info(CRITERION, singleMeasure, singleValue);
        Row parallel = Row.info(CRITERION, batchMeasure, batchValue);
        return List.of(single, parallel);
    }

    private List<MatchEvent> play(Fixture fixture, SimulationEngine engine) {
        return runner.play(engine, fixture.prepared(), fixture.seed());
    }
}

package org.tasktelemetry.matchsimulator.calibration.agents;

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
import org.tasktelemetry.matchsimulator.engine.motion.MotionListener;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;

final class BehaviourSurveyor {

    private static final int STRENGTH = 65;

    private final ComparisonSampler sampler;
    private final MatchRunner runner;
    private final TacticalMatchPreparation preparation;
    private final TacticVariant reference;

    BehaviourSurveyor(ComparisonSampler sampler, MatchRunner runner, TacticalMatchPreparation preparation,
            TacticVariant reference) {
        this.sampler = Objects.requireNonNull(sampler, "sampler must not be null");
        this.runner = Objects.requireNonNull(runner, "match runner must not be null");
        this.preparation = Objects.requireNonNull(preparation, "match preparation must not be null");
        this.reference = Objects.requireNonNull(reference, "reference tactic must not be null");
    }

    private record Observation(MotionBehaviourMeter.Tally motion, AerialPlayMeter.Tally aerial,
            CarrierSwayDetector.Tally sway, CarrierWaitDetector.Tally waits, RhythmMeter.Tally rhythm) {

        private Observation plus(Observation other) {
            MotionBehaviourMeter.Tally motionSum = motion.plus(other.motion);
            AerialPlayMeter.Tally aerialSum = aerial.plus(other.aerial);
            CarrierSwayDetector.Tally swaySum = sway.plus(other.sway);
            CarrierWaitDetector.Tally waitSum = waits.plus(other.waits);
            RhythmMeter.Tally rhythmSum = rhythm.plus(other.rhythm);
            return new Observation(motionSum, aerialSum, swaySum, waitSum, rhythmSum);
        }

        private List<Row> rows() {
            List<Row> motionRows = motion.rows();
            List<Row> rows = new ArrayList<>(motionRows);
            List<Row> aerialRows = aerial.rows();
            rows.addAll(aerialRows);
            List<Row> swayRows = sway.rows();
            rows.addAll(swayRows);
            List<Row> waitRows = waits.rows();
            rows.addAll(waitRows);
            List<Row> rhythmRows = rhythm.rows();
            rows.addAll(rhythmRows);
            return rows;
        }
    }

    List<Row> measure(int matches) {
        List<Pairing> pairings = sampler.draw(matches, STRENGTH, STRENGTH);
        List<Observation> observations = runner.measureAll(pairings, this::observe);
        Observation total = observations.stream()
                .reduce(Observation::plus)
                .orElseThrow();
        return total.rows();
    }

    private Observation observe(Pairing pairing) {
        MotionBehaviourMeter motion = new MotionBehaviourMeter();
        AerialPlayMeter aerial = new AerialPlayMeter();
        CarrierSwayDetector sway = new CarrierSwayDetector();
        CarrierWaitDetector waits = new CarrierWaitDetector();
        RhythmMeter rhythm = new RhythmMeter();
        List<MotionListener> meters = List.of(motion, aerial, sway, waits, rhythm);
        MotionListener everyMeter = frame -> meters.forEach(meter -> meter.frameRecorded(frame));
        EngineConfig rules = EngineConfig.defaults();
        SimulationEngine engine = EngineChoice.watchedAgents(rules, everyMeter);
        PreparedMatch prepared = pairing.preparedWith(preparation, reference, reference);
        List<MatchEvent> events = runner.play(engine, prepared, pairing.matchSeed());
        motion.finish();
        MotionBehaviourMeter.Tally motionTally = motion.tally();
        AerialPlayMeter.Tally aerialTally = aerial.tally(events);
        CarrierSwayDetector.Tally swayTally = sway.finish();
        CarrierWaitDetector.Tally waitTally = waits.tally();
        RhythmMeter.Tally rhythmTally = rhythm.tally(events);
        return new Observation(motionTally, aerialTally, swayTally, waitTally, rhythmTally);
    }
}

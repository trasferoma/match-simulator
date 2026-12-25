package org.tasktelemetry.matchsimulator.calibration.agents;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.Outcome;
import org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.Row;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.motion.PlayerSpot;

class MotionBehaviourMeterTest {

    private final MotionBehaviourMeter meter = new MotionBehaviourMeter();

    @Test
    void aLongButNarrowSideFailsOnTheWidthWithoutTheBall() {
        List<PlayerSpot> players = List.of(
                MotionFrames.outfield("a", MatchSide.HOME, 20, 10),
                MotionFrames.outfield("b", MatchSide.HOME, 50, 50),
                MotionFrames.outfield("c", MatchSide.AWAY, 40, 20),
                MotionFrames.outfield("d", MatchSide.AWAY, 70, 40));
        MotionFrames.feedLoose(meter, 0, false, players);
        MotionFrames.feedLoose(meter, 1, false, players);
        meter.finish();

        MotionBehaviourMeter.Tally tally = meter.tally();

        assertThat(tally.medianLength()).isEqualTo(30);
        assertThat(tally.medianWidthWithBall()).isEqualTo(40);
        assertThat(tally.medianWidthWithoutBall()).isEqualTo(20);
        assertThat(tally.rows())
                .filteredOn(row -> row.measure().equals("larghezza mediana senza palla"))
                .extracting(Row::outcome)
                .containsExactly(Outcome.FAIL);
    }

    @Test
    void theTimeSpentShorterThanEighteenMetresIsAShareOfThePlay() {
        List<PlayerSpot> longBlock = blockOfLength(30);
        List<PlayerSpot> shortBlock = blockOfLength(10);
        MotionFrames.feedLoose(meter, 0, false, longBlock);
        MotionFrames.feedLoose(meter, 1, false, longBlock);
        MotionFrames.feedLoose(meter, 2, false, longBlock);
        MotionFrames.feedLoose(meter, 3, false, longBlock);
        MotionFrames.feedLoose(meter, 4, false, shortBlock);

        MotionBehaviourMeter.Tally tally = meter.tally();

        assertThat(tally.medianLength()).isEqualTo(30);
        assertThat(tally.shortShare()).isEqualTo(0.25);
    }

    @Test
    void aFullBoxWhileACornerIsWaitingIsNotCrowding() {
        List<PlayerSpot> spread = fourMatesApartBy(10);
        List<PlayerSpot> packed = fourMatesApartBy(1);
        MotionFrames.feedLoose(meter, 0, false, spread);
        MotionFrames.feedLoose(meter, 1, false, packed);
        MotionFrames.feedLoose(meter, 2, false, spread);
        MotionFrames.feedLoose(meter, 3, true, packed);

        double crowded = meter.tally().crowdedShare();

        assertThat(crowded).isEqualTo(0.5);
    }

    @Test
    void theGoalkeeperIsOneOfTheMatesOfACrowd() {
        List<PlayerSpot> packed = List.of(
                MotionFrames.keeper("keeper", MatchSide.HOME, 5, 34),
                MotionFrames.outfield("a", MatchSide.HOME, 6, 34),
                MotionFrames.outfield("b", MatchSide.HOME, 5, 35),
                MotionFrames.outfield("c", MatchSide.HOME, 6, 35));
        MotionFrames.feedLoose(meter, 0, false, packed);
        MotionFrames.feedLoose(meter, 1, false, packed);

        double crowded = meter.tally().crowdedShare();

        assertThat(crowded).isEqualTo(1);
    }

    @Test
    void floatingCountsOnlyTheSlowPlayersFarFromTheBallWhileThePlayIsOn() {
        List<PlayerSpot> start = walkersAt(0, 0);
        List<PlayerSpot> moved = walkersAt(0.2, 0.6);
        List<PlayerSpot> paused = walkersAt(0.4, 0.8);
        MotionFrames.feedLoose(meter, 0, false, start);
        MotionFrames.feedLoose(meter, 1, false, moved);
        MotionFrames.feedLoose(meter, 2, true, paused);

        double slow = meter.tally().slowShare();

        assertThat(slow).isEqualTo(0.5);
    }

    private List<PlayerSpot> blockOfLength(double length) {
        return List.of(
                MotionFrames.outfield("a", MatchSide.HOME, 20, 10),
                MotionFrames.outfield("b", MatchSide.HOME, 20 + length, 50));
    }

    private List<PlayerSpot> fourMatesApartBy(double metres) {
        return List.of(
                MotionFrames.outfield("a", MatchSide.HOME, 50, 10),
                MotionFrames.outfield("b", MatchSide.HOME, 50, 10 + metres),
                MotionFrames.outfield("c", MatchSide.HOME, 50 + metres, 10),
                MotionFrames.outfield("d", MatchSide.HOME, 50 + metres, 10 + metres));
    }

    private List<PlayerSpot> walkersAt(double slowRun, double quickRun) {
        return List.of(
                MotionFrames.outfield("slow", MatchSide.HOME, 50 + slowRun, 10),
                MotionFrames.outfield("quick", MatchSide.HOME, 80 + quickRun, 20),
                MotionFrames.outfield("near", MatchSide.HOME, 5 + slowRun, 0),
                MotionFrames.keeper("keeper", MatchSide.HOME, 30 + slowRun, 30));
    }
}

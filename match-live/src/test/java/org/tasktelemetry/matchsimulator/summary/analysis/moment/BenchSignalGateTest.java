package org.tasktelemetry.matchsimulator.summary.analysis.moment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.BenchSignalGate.GateChange;

class BenchSignalGateTest {

    private static final MomentReadingConfig CONFIG = MomentReadingConfig.defaults();
    private static final int QUIET_MINUTES = CONFIG.quietMinutes().get(MomentKind.MIDFIELD);

    @ParameterizedTest(name = "{0} per {1} con punto di vista HOME: segnale {2}")
    @CsvSource({"NOTICE,AWAY,false", "CRITICAL,HOME,false", "CRITICAL,AWAY,true"})
    void onlyACriticalFindingAgainstTheViewpointBecomesASignal(MomentLevel level, MatchSide beneficiary,
            boolean isRaised) {
        BenchSignalGate gate = new BenchSignalGate(MatchSide.HOME, CONFIG);
        MomentFinding finding = finding(MomentKind.MIDFIELD, beneficiary, level, 1.5);

        GateChange change = gate.consider(List.of(finding), 20);

        assertEquals(isRaised, change.raised().isPresent());
        assertFalse(change.cleared());
    }

    @ParameterizedTest(name = "beneficiario {0} con punto di vista AWAY: segnale {1}")
    @CsvSource({"HOME,true", "AWAY,false"})
    void againstTheViewpointIsDecidedByTheViewpointOfTheGate(MatchSide beneficiary, boolean isRaised) {
        BenchSignalGate gate = new BenchSignalGate(MatchSide.AWAY, CONFIG);
        MomentFinding finding = finding(MomentKind.MIDFIELD, beneficiary, MomentLevel.CRITICAL, 1.5);

        GateChange change = gate.consider(List.of(finding), 20);

        assertEquals(isRaised, change.raised().isPresent());
    }

    @Test
    void theMostSevereAmongTheCandidatesWinsNotTheMostSevereOverall() {
        BenchSignalGate gate = new BenchSignalGate(MatchSide.HOME, CONFIG);
        MomentFinding midfield = againstCritical(MomentKind.MIDFIELD, 2.0);
        gate.consider(List.of(midfield), 10);
        MomentFinding attack = againstCritical(MomentKind.ATTACK, 1.1);

        GateChange change = gate.consider(List.of(midfield, attack), 12);

        assertEquals(Optional.of(new BenchSignal(MomentKind.ATTACK, 12)), change.raised());
    }

    @Test
    void withFourCriticalKindsTogetherTheSignalIsTheMostSevere() {
        BenchSignalGate gate = new BenchSignalGate(MatchSide.HOME, CONFIG);
        List<MomentFinding> allFindings = List.of(
                againstCritical(MomentKind.MIDFIELD, 1.2),
                againstCritical(MomentKind.ATTACK, 1.3),
                againstCritical(MomentKind.DEFENCE, 1.4),
                againstCritical(MomentKind.CHANCES, 3.0));

        GateChange change = gate.consider(allFindings, 30);

        assertEquals(Optional.of(new BenchSignal(MomentKind.CHANCES, 30)), change.raised());
    }

    @Test
    void aKindStillCriticalDoesNotRaiseAgainEvenAfterTheQuietPeriod() {
        BenchSignalGate gate = new BenchSignalGate(MatchSide.HOME, CONFIG);
        MomentFinding critical = againstCritical(MomentKind.MIDFIELD, 1.5);
        gate.consider(List.of(critical), 10);

        GateChange afterQuietPeriod = gate.consider(List.of(critical), 10 + QUIET_MINUTES + 5);

        assertTrue(afterQuietPeriod.raised().isEmpty());
        assertFalse(afterQuietPeriod.cleared());
        assertEquals(Optional.of(new BenchSignal(MomentKind.MIDFIELD, 10)), gate.current());
    }

    @Test
    void aRearmedKindWaitsForTheQuietPeriodBeforeRaisingAgain() {
        BenchSignalGate gate = new BenchSignalGate(MatchSide.HOME, CONFIG);
        MomentFinding critical = againstCritical(MomentKind.MIDFIELD, 1.5);
        gate.consider(List.of(critical), 10);
        gate.consider(List.of(), 12);

        GateChange tooSoon = gate.consider(List.of(critical), 10 + QUIET_MINUTES - 1);
        GateChange onTime = gate.consider(List.of(critical), 10 + QUIET_MINUTES);

        assertTrue(tooSoon.raised().isEmpty());
        assertEquals(Optional.of(new BenchSignal(MomentKind.MIDFIELD, 10 + QUIET_MINUTES)), onTime.raised());
    }

    @Test
    void aDifferentKindReplacesTheLitSignalWithoutClearingIt() {
        BenchSignalGate gate = new BenchSignalGate(MatchSide.HOME, CONFIG);
        MomentFinding midfield = againstCritical(MomentKind.MIDFIELD, 1.5);
        gate.consider(List.of(midfield), 10);
        MomentFinding attack = againstCritical(MomentKind.ATTACK, 1.5);

        GateChange change = gate.consider(List.of(midfield, attack), 12);

        assertEquals(Optional.of(new BenchSignal(MomentKind.ATTACK, 12)), change.raised());
        assertFalse(change.cleared());
        assertEquals(change.raised(), gate.current());
    }

    @Test
    void theSignalGoesOutWhenTheKindIsNoLongerCriticalAgainstTheViewpoint() {
        BenchSignalGate gate = new BenchSignalGate(MatchSide.HOME, CONFIG);
        gate.consider(List.of(againstCritical(MomentKind.MIDFIELD, 1.5)), 10);
        MomentFinding noticeOnly = finding(MomentKind.MIDFIELD, MatchSide.AWAY, MomentLevel.NOTICE, 0.8);

        GateChange change = gate.consider(List.of(noticeOnly), 15);

        assertTrue(change.cleared());
        assertTrue(change.raised().isEmpty());
        assertTrue(gate.current().isEmpty());
    }

    @Test
    void openingTheBenchTurnsTheSignalOffOnce() {
        BenchSignalGate gate = new BenchSignalGate(MatchSide.HOME, CONFIG);
        gate.consider(List.of(againstCritical(MomentKind.MIDFIELD, 1.5)), 10);

        boolean firstOpening = gate.benchOpened();
        boolean secondOpening = gate.benchOpened();

        assertTrue(firstOpening);
        assertFalse(secondOpening);
        assertTrue(gate.current().isEmpty());
    }

    @Test
    void openingTheBenchKeepsTheKindDisarmedAndTheQuietPeriodRunning() {
        BenchSignalGate gate = new BenchSignalGate(MatchSide.HOME, CONFIG);
        MomentFinding critical = againstCritical(MomentKind.MIDFIELD, 1.5);
        gate.consider(List.of(critical), 10);
        gate.benchOpened();

        GateChange stillCritical = gate.consider(List.of(critical), 11);
        gate.consider(List.of(), 12);
        GateChange rearmedTooSoon = gate.consider(List.of(critical), 14);
        GateChange rearmedAfterQuietPeriod = gate.consider(List.of(critical), 10 + QUIET_MINUTES);

        assertTrue(stillCritical.raised().isEmpty());
        assertFalse(stillCritical.cleared());
        assertTrue(rearmedTooSoon.raised().isEmpty());
        assertEquals(Optional.of(new BenchSignal(MomentKind.MIDFIELD, 10 + QUIET_MINUTES)),
                rearmedAfterQuietPeriod.raised());
    }

    private static MomentFinding againstCritical(MomentKind kind, double ratioToCriticalThreshold) {
        return finding(kind, MatchSide.AWAY, MomentLevel.CRITICAL, ratioToCriticalThreshold);
    }

    private static MomentFinding finding(MomentKind kind, MatchSide beneficiary, MomentLevel level,
            double ratioToCriticalThreshold) {
        MomentThresholds recent = CONFIG.thresholds().get(kind).recent();
        double value = ratioToCriticalThreshold * recent.critical();
        return new MomentFinding(kind, beneficiary, level, value, List.of(), Optional.empty(), Optional.empty(),
                Optional.empty());
    }
}

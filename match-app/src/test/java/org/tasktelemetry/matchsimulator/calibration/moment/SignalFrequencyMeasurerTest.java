package org.tasktelemetry.matchsimulator.calibration.moment;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.BenchSignal;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentKind;

class SignalFrequencyMeasurerTest {

    private static final List<BenchSignal> NO_SIGNALS = List.of();

    @Test
    void teamMatchesAreSharedOutByHowManySignalsTheyHad() {
        BenchSignal midfield = signal(MomentKind.MIDFIELD, 30);
        BenchSignal attack = signal(MomentKind.ATTACK, 50);
        List<List<BenchSignal>> signals = List.of(NO_SIGNALS, NO_SIGNALS, List.of(midfield),
                List.of(midfield, attack));
        SignalFrequencyMeasurer measurer = new SignalFrequencyMeasurer(signals);

        assertThat(measurer.teamMatchCount()).isEqualTo(4);
        assertThat(measurer.maximumSignalCount()).isEqualTo(2);
        assertThat(measurer.shareOfTeamMatchesWithSignalCount(0)).isEqualTo(0.5);
        assertThat(measurer.shareOfTeamMatchesWithSignalCount(1)).isEqualTo(0.25);
        assertThat(measurer.shareOfTeamMatchesWithSignalCount(2)).isEqualTo(0.25);
    }

    @Test
    void signalsAreCountedPerTeamMatchAndPerKind() {
        BenchSignal firstMidfield = signal(MomentKind.MIDFIELD, 30);
        BenchSignal attack = signal(MomentKind.ATTACK, 50);
        BenchSignal secondMidfield = signal(MomentKind.MIDFIELD, 70);
        List<List<BenchSignal>> signals = List.of(List.of(firstMidfield, attack), List.of(secondMidfield),
                NO_SIGNALS);
        SignalFrequencyMeasurer measurer = new SignalFrequencyMeasurer(signals);

        assertThat(measurer.signalsPerTeamMatch()).isEqualTo(1.0);
        assertThat(measurer.signalCountOfKind(MomentKind.MIDFIELD)).isEqualTo(2);
        assertThat(measurer.signalsPerTeamMatchOfKind(MomentKind.MIDFIELD)).isEqualTo(2.0 / 3.0);
        assertThat(measurer.signalCountOfKind(MomentKind.DEFENCE)).isZero();
    }

    @Test
    void theAverageMinuteIsTheMeanOfTheMinutesAtWhichAKindWasRaised() {
        BenchSignal early = signal(MomentKind.MIDFIELD, 30);
        BenchSignal late = signal(MomentKind.MIDFIELD, 70);
        BenchSignal other = signal(MomentKind.ATTACK, 10);
        List<List<BenchSignal>> signals = List.of(List.of(early, other), List.of(late));
        SignalFrequencyMeasurer measurer = new SignalFrequencyMeasurer(signals);

        assertThat(measurer.averageRaisedMinuteOfKind(MomentKind.MIDFIELD)).isEqualTo(50.0);
        assertThat(measurer.averageRaisedMinuteOfKind(MomentKind.CHANCES)).isNaN();
    }

    private BenchSignal signal(MomentKind kind, int raisedAtMinute) {
        return new BenchSignal(kind, raisedAtMinute);
    }
}

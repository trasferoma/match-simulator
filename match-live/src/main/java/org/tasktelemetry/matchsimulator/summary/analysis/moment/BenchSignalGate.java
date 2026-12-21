package org.tasktelemetry.matchsimulator.summary.analysis.moment;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.tasktelemetry.matchsimulator.engine.MatchSide;

public class BenchSignalGate {

    public record GateChange(Optional<BenchSignal> raised, boolean cleared) {

        private static final GateChange UNCHANGED = new GateChange(Optional.empty(), false);
        private static final GateChange CLEARED = new GateChange(Optional.empty(), true);

        public GateChange {
            Objects.requireNonNull(raised, "gate change raised must not be null");
            if (raised.isPresent() && cleared) {
                throw new IllegalArgumentException("a gate change cannot both raise and clear the signal");
            }
        }

        static GateChange none() {
            return UNCHANGED;
        }

        static GateChange clearing() {
            return CLEARED;
        }

        static GateChange raising(BenchSignal signal) {
            Optional<BenchSignal> raised = Optional.of(signal);
            return new GateChange(raised, false);
        }
    }

    private final MatchSide viewpoint;
    private final MomentReadingConfig config;
    private final Set<MomentKind> disarmedKinds = EnumSet.noneOf(MomentKind.class);
    private final Map<MomentKind, Integer> lastRaisedMinute = new EnumMap<>(MomentKind.class);
    private Optional<BenchSignal> current = Optional.empty();

    public BenchSignalGate(MatchSide viewpoint, MomentReadingConfig config) {
        this.viewpoint = Objects.requireNonNull(viewpoint, "viewpoint must not be null");
        this.config = Objects.requireNonNull(config, "config must not be null");
    }

    public GateChange consider(List<MomentFinding> allFindings, int playedMinute) {
        Objects.requireNonNull(allFindings, "findings must not be null");
        Map<MomentKind, MomentFinding> criticalAgainst = criticalFindingsAgainst(allFindings);
        rearmKindsNoLongerCritical(criticalAgainst);
        Optional<MomentFinding> mostSevere = mostSevereCandidate(criticalAgainst, playedMinute);
        if (mostSevere.isPresent()) {
            return raiseSignalFor(mostSevere.get(), playedMinute);
        }
        return clearSignalIfKindRecovered(criticalAgainst);
    }

    public boolean benchOpened() {
        boolean wasLit = current.isPresent();
        current = Optional.empty();
        return wasLit;
    }

    public Optional<BenchSignal> current() {
        return current;
    }

    private Map<MomentKind, MomentFinding> criticalFindingsAgainst(List<MomentFinding> allFindings) {
        Map<MomentKind, MomentFinding> criticalAgainst = new EnumMap<>(MomentKind.class);
        for (MomentFinding finding : allFindings) {
            if (isCriticalAgainst(finding)) {
                criticalAgainst.putIfAbsent(finding.kind(), finding);
            }
        }
        return criticalAgainst;
    }

    private boolean isCriticalAgainst(MomentFinding finding) {
        boolean isCritical = finding.level() == MomentLevel.CRITICAL;
        boolean isAgainstViewpoint = finding.beneficiary() != viewpoint;
        return isCritical && isAgainstViewpoint;
    }

    private void rearmKindsNoLongerCritical(Map<MomentKind, MomentFinding> criticalAgainst) {
        disarmedKinds.removeIf(kind -> !criticalAgainst.containsKey(kind));
    }

    private Optional<MomentFinding> mostSevereCandidate(Map<MomentKind, MomentFinding> criticalAgainst,
            int playedMinute) {
        Comparator<MomentFinding> bySeverity = Comparator.comparingDouble(this::ratioToCriticalThreshold)
                .reversed()
                .thenComparingInt(finding -> config.priority().indexOf(finding.kind()));
        return criticalAgainst.values().stream()
                .filter(finding -> isArmedAndOutsideQuietPeriod(finding.kind(), playedMinute))
                .min(bySeverity);
    }

    private double ratioToCriticalThreshold(MomentFinding finding) {
        MomentThresholds recent = config.thresholds().get(finding.kind()).recent();
        return finding.value() / recent.critical();
    }

    private boolean isArmedAndOutsideQuietPeriod(MomentKind kind, int playedMinute) {
        boolean isArmed = !disarmedKinds.contains(kind);
        return isArmed && isOutsideQuietPeriod(kind, playedMinute);
    }

    private boolean isOutsideQuietPeriod(MomentKind kind, int playedMinute) {
        Integer lastMinute = lastRaisedMinute.get(kind);
        if (lastMinute == null) {
            return true;
        }
        int quietMinutes = config.quietMinutes().get(kind);
        return playedMinute - lastMinute >= quietMinutes;
    }

    private GateChange raiseSignalFor(MomentFinding finding, int playedMinute) {
        MomentKind kind = finding.kind();
        BenchSignal signal = new BenchSignal(kind, playedMinute);
        disarmedKinds.add(kind);
        lastRaisedMinute.put(kind, playedMinute);
        current = Optional.of(signal);
        return GateChange.raising(signal);
    }

    private GateChange clearSignalIfKindRecovered(Map<MomentKind, MomentFinding> criticalAgainst) {
        boolean hasRecovered = current.isPresent() && !criticalAgainst.containsKey(current.get().kind());
        if (!hasRecovered) {
            return GateChange.none();
        }
        current = Optional.empty();
        return GateChange.clearing();
    }
}

package org.tasktelemetry.matchsimulator.summary.analysis.moment;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;

public record MomentReading(ReadingScope scope, MatchSide viewpoint, int playedMinutes, int coveredMinutes,
        List<MomentFinding> findings, List<MomentFinding> allFindings, MomentBaseFigures baseFigures,
        boolean tooEarly) {

    public MomentReading {
        Objects.requireNonNull(scope, "reading scope must not be null");
        Objects.requireNonNull(viewpoint, "reading viewpoint must not be null");
        Objects.requireNonNull(findings, "reading findings must not be null");
        Objects.requireNonNull(allFindings, "reading all findings must not be null");
        Objects.requireNonNull(baseFigures, "reading base figures must not be null");
        requireNotNegative("played minutes", playedMinutes);
        requireNotNegative("covered minutes", coveredMinutes);
        findings = List.copyOf(findings);
        allFindings = List.copyOf(allFindings);
        requirePrefix(findings, allFindings);
    }

    private static void requireNotNegative(String name, int value) {
        if (value < 0) {
            throw new IllegalArgumentException(name + " must not be negative, was " + value);
        }
    }

    private static void requirePrefix(List<MomentFinding> findings, List<MomentFinding> allFindings) {
        if (!isPrefix(findings, allFindings)) {
            throw new IllegalArgumentException("findings must be the leading part of all findings");
        }
    }

    private static boolean isPrefix(List<MomentFinding> findings, List<MomentFinding> allFindings) {
        boolean isShorterOrEqual = findings.size() <= allFindings.size();
        if (!isShorterOrEqual) {
            return false;
        }
        List<MomentFinding> leadingPart = allFindings.subList(0, findings.size());
        return leadingPart.equals(findings);
    }
}

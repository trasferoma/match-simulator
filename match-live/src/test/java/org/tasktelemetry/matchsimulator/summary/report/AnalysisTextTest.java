package org.tasktelemetry.matchsimulator.summary.report;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.message.UserMessages;
import org.tasktelemetry.matchsimulator.summary.analysis.CauseKind;
import org.tasktelemetry.matchsimulator.summary.analysis.CauseSeverity;
import org.tasktelemetry.matchsimulator.summary.analysis.MatchCause;

class AnalysisTextTest {

    private static final MatchSide VIEWPOINT = MatchSide.HOME;
    private static final Set<CauseKind> KINDS_WITH_AFFECTED_SIDE = EnumSet.of(CauseKind.DISMISSAL, CauseKind.INJURY);
    private static final Object[] SAMPLE_ARGUMENTS = { "a", "b", "c", "d", "e", "f", "g", "h", "i" };

    private final UserMessages italian = UserMessages.italian();

    @Test
    void everyAnalysisTextHasItsItalianMessage() {
        for (AnalysisText text : AnalysisText.values()) {
            assertThat(italian.has(text)).as(text.name()).isTrue();
        }
    }

    @ParameterizedTest
    @EnumSource(CauseKind.class)
    void everyCombinationOfSideAndSeverityHasItsOwnTitleAndFiguresText(CauseKind kind) {
        List<MatchCause> causes = causesOf(kind);

        List<String> titles = causes.stream()
                .map(cause -> italian.text(AnalysisText.titleOf(cause, VIEWPOINT), SAMPLE_ARGUMENTS))
                .toList();
        List<String> figures = causes.stream()
                .map(cause -> italian.text(AnalysisText.figuresOf(cause, VIEWPOINT), SAMPLE_ARGUMENTS))
                .toList();

        assertThat(titles).hasSameSizeAs(causes).doesNotHaveDuplicates();
        assertThat(figures).hasSameSizeAs(causes).doesNotHaveDuplicates();
    }

    private static List<MatchCause> causesOf(CauseKind kind) {
        List<MatchCause> causes = new ArrayList<>();
        for (MatchSide beneficiary : MatchSide.values()) {
            for (CauseSeverity severity : CauseSeverity.values()) {
                causes.addAll(causesOf(kind, beneficiary, severity));
            }
        }
        return causes;
    }

    private static List<MatchCause> causesOf(CauseKind kind, MatchSide beneficiary, CauseSeverity severity) {
        if (!KINDS_WITH_AFFECTED_SIDE.contains(kind)) {
            return List.of(cause(kind, beneficiary, severity, Optional.empty()));
        }
        List<MatchCause> causes = new ArrayList<>();
        for (MatchSide affected : MatchSide.values()) {
            causes.add(cause(kind, beneficiary, severity, Optional.of(affected)));
        }
        return causes;
    }

    private static MatchCause cause(CauseKind kind, MatchSide beneficiary, CauseSeverity severity,
            Optional<MatchSide> affectedSide) {
        return new MatchCause(kind, beneficiary, severity, Optional.empty(), Optional.empty(), Optional.empty(),
                List.of(), Optional.empty(), Optional.empty(), affectedSide);
    }
}

package org.tasktelemetry.matchsimulator.summary.report;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.message.UserMessages;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentFinding;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentKind;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentLevel;

class MomentTextTest {

    private static final MatchSide VIEWPOINT = MatchSide.HOME;
    private static final int LONGEST_LABEL = 24;
    private static final Object[] SAMPLE_ARGUMENTS = { "a", "b", "c", "d" };

    private final UserMessages italian = UserMessages.italian();

    @Test
    void everyMomentTextHasItsItalianMessage() {
        for (MomentText text : MomentText.values()) {
            assertThat(italian.has(text)).as(text.name()).isTrue();
        }
    }

    @ParameterizedTest
    @EnumSource(MomentKind.class)
    void everyCombinationOfBeneficiaryAndLevelHasItsOwnText(MomentKind kind) {
        List<MomentFinding> findings = findingsOf(kind);

        List<String> texts = findings.stream()
                .map(finding -> italian.text(MomentText.findingOf(finding, VIEWPOINT), SAMPLE_ARGUMENTS))
                .toList();

        assertThat(texts).hasSize(MatchSide.values().length * MomentLevel.values().length).doesNotHaveDuplicates();
    }

    @Test
    void everySignalLabelIsDistinctAndShort() {
        List<String> labels = new ArrayList<>();
        for (MomentKind kind : MomentKind.values()) {
            labels.add(italian.text(MomentText.labelOf(kind)));
        }

        assertThat(labels).doesNotHaveDuplicates().allSatisfy(label -> assertThat(label.length())
                .isLessThanOrEqualTo(LONGEST_LABEL));
    }

    private static List<MomentFinding> findingsOf(MomentKind kind) {
        List<MomentFinding> findings = new ArrayList<>();
        for (MatchSide beneficiary : MatchSide.values()) {
            for (MomentLevel level : MomentLevel.values()) {
                findings.add(new MomentFinding(kind, beneficiary, level, 0.1, List.of(), Optional.empty(),
                        Optional.empty(), Optional.empty()));
            }
        }
        return findings;
    }
}

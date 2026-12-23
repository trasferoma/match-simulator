package org.tasktelemetry.matchsimulator.engine.resolution.lineup;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.config.DurationRange;
import org.tasktelemetry.matchsimulator.engine.config.LineupConfig;
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason;
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention;
import org.tasktelemetry.matchsimulator.engine.intervention.RefusalReason;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;

class StyleChangeRuleTest {

    private static final int MINIMUM_LEAD = 3;

    private final LineupConfig config = new LineupConfig(5, 0.90, new DurationRange(30, 45), MINIMUM_LEAD);
    private final StyleChangeRule rule = new StyleChangeRule(config);

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 2})
    void precautionIsRefusedBelowTheMinimumLead(int lead) {
        Optional<RefusalReason> refusal = rule.refusalOf(change(PlayStyle.PRECAUTION), lead);

        assertThat(refusal).contains(RefusalReason.PRECAUTION_NEEDS_A_LEAD);
    }

    @ParameterizedTest
    @ValueSource(ints = {MINIMUM_LEAD, MINIMUM_LEAD + 1})
    void precautionIsAcceptedFromTheMinimumLeadUp(int lead) {
        Optional<RefusalReason> refusal = rule.refusalOf(change(PlayStyle.PRECAUTION), lead);

        assertThat(refusal).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(value = PlayStyle.class, names = "PRECAUTION", mode = EnumSource.Mode.EXCLUDE)
    void everyOtherStyleIsNeverRefusedByTheRuleEvenWhenTrailing(PlayStyle style) {
        Optional<RefusalReason> refusal = rule.refusalOf(change(style), -MINIMUM_LEAD);

        assertThat(refusal).isEmpty();
    }

    @Test
    void theMinimumLeadComesFromTheConfiguration() {
        LineupConfig oneGoal = new LineupConfig(5, 0.90, new DurationRange(30, 45), 1);

        Optional<RefusalReason> refusal = new StyleChangeRule(oneGoal).refusalOf(change(PlayStyle.PRECAUTION), 1);

        assertThat(refusal).isEmpty();
    }

    private Intervention.StyleChange change(PlayStyle style) {
        return new Intervention.StyleChange(MatchSide.HOME, style, ChangeReason.PROTECT_LEAD);
    }
}

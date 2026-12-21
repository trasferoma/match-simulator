package org.tasktelemetry.matchsimulator.summary.report;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentFinding;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentKind;

enum MomentText {
    TITLE_FIRST_HALF,
    TITLE_RECENT,
    EMPTY_TOO_EARLY,
    EMPTY_NO_SIGNAL,
    BASE_LINE,
    SHARE_WITH_ARTICLE,
    SHARE_WITH_ELIDED_ARTICLE,
    LABEL_MIDFIELD,
    LABEL_ATTACK,
    LABEL_DEFENCE,
    LABEL_CHANCES,
    FINDING_MIDFIELD_FAVOUR_NOTICE,
    FINDING_MIDFIELD_FAVOUR_CRITICAL,
    FINDING_MIDFIELD_AGAINST_NOTICE,
    FINDING_MIDFIELD_AGAINST_CRITICAL,
    FINDING_ATTACK_FAVOUR_NOTICE,
    FINDING_ATTACK_FAVOUR_CRITICAL,
    FINDING_ATTACK_AGAINST_NOTICE,
    FINDING_ATTACK_AGAINST_CRITICAL,
    FINDING_DEFENCE_FAVOUR_NOTICE,
    FINDING_DEFENCE_FAVOUR_CRITICAL,
    FINDING_DEFENCE_AGAINST_NOTICE,
    FINDING_DEFENCE_AGAINST_CRITICAL,
    FINDING_CHANCES_FAVOUR_NOTICE,
    FINDING_CHANCES_FAVOUR_CRITICAL,
    FINDING_CHANCES_AGAINST_NOTICE,
    FINDING_CHANCES_AGAINST_CRITICAL;

    private static final String FINDING_PART = "FINDING";
    private static final String LABEL_PART = "LABEL";
    private static final String FAVOUR_PART = "FAVOUR";
    private static final String AGAINST_PART = "AGAINST";

    static MomentText findingOf(MomentFinding finding, MatchSide viewpoint) {
        String sidePart = finding.beneficiary() == viewpoint ? FAVOUR_PART : AGAINST_PART;
        String name = FINDING_PART + "_" + finding.kind() + "_" + sidePart + "_" + finding.level();
        return valueOf(name);
    }

    static MomentText labelOf(MomentKind kind) {
        return valueOf(LABEL_PART + "_" + kind);
    }
}

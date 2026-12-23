package org.tasktelemetry.matchsimulator.coach.decision;

import java.util.Optional;

import org.tasktelemetry.matchsimulator.coach.config.ResultTimingConfig;
import org.tasktelemetry.matchsimulator.coach.config.StylePrudenceScale;
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason;
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;

final class PrecautionRules {

    private final StylePrudenceScale scale;
    private final ResultTimingConfig resultTiming;

    PrecautionRules(StylePrudenceScale scale, ResultTimingConfig resultTiming) {
        this.scale = scale;
        this.resultTiming = resultTiming;
    }

    Optional<Intervention> decide(TeamNow team, int lead, int minute) {
        if (team.style() == PlayStyle.PRECAUTION) {
            return leaveWhenTheLeadShrinks(team, lead);
        }
        return enterWhenTheMatchIsDecided(team, lead, minute);
    }

    private Optional<Intervention> enterWhenTheMatchIsDecided(TeamNow team, int lead, int minute) {
        boolean isLeadSafe = lead >= resultTiming.precautionLeadToEnter();
        boolean isLateEnough = minute >= resultTiming.precautionMinuteToEnter();
        if (isLeadSafe && isLateEnough) {
            Intervention entry = protectTheLeadWith(PlayStyle.PRECAUTION, team);
            return Optional.of(entry);
        }
        return Optional.empty();
    }

    private Optional<Intervention> leaveWhenTheLeadShrinks(TeamNow team, int lead) {
        boolean isLeadShrunk = lead < resultTiming.precautionLeadBelowWhichToLeave();
        if (!isLeadShrunk) {
            return Optional.empty();
        }
        Optional<PlayStyle> ordinaryStyle = scale.moreOffensiveThan(PlayStyle.PRECAUTION);
        return ordinaryStyle.map(style -> protectTheLeadWith(style, team));
    }

    private Intervention protectTheLeadWith(PlayStyle style, TeamNow team) {
        return new Intervention.StyleChange(team.side(), style, ChangeReason.PROTECT_LEAD);
    }
}

package org.tasktelemetry.matchsimulator.engine.intervention;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.Score;

public final class InterventionQueue {

    private record PendingIntervention(Intervention intervention, Score scoreAtRequest) {
    }

    private final Map<MatchSide, PendingIntervention> pendingInterventions = new EnumMap<>(MatchSide.class);

    public Optional<RefusalReason> refusalOfRequest(MatchSide side, MatchPeriod period) {
        if (!period.isInProgress()) {
            return Optional.of(RefusalReason.MATCH_NOT_IN_PLAY);
        }
        if (pendingInterventions.containsKey(side)) {
            return Optional.of(RefusalReason.INTERVENTION_ALREADY_PENDING);
        }
        return Optional.empty();
    }

    public InterventionResult keep(Intervention intervention, Score score) {
        PendingIntervention pending = new PendingIntervention(intervention, score);
        pendingInterventions.put(intervention.side(), pending);
        return InterventionResult.pending();
    }

    public void settle(Score score, Predicate<Intervention> isStillAllowed, Consumer<Intervention> execution) {
        if (pendingInterventions.isEmpty()) {
            return;
        }
        List<PendingIntervention> due = List.copyOf(pendingInterventions.values());
        pendingInterventions.clear();
        for (PendingIntervention pending : due) {
            Intervention intervention = pending.intervention();
            boolean isOutdatedByAGoal = !score.equals(pending.scoreAtRequest());
            if (!isOutdatedByAGoal && isStillAllowed.test(intervention)) {
                execution.accept(intervention);
            }
        }
    }
}

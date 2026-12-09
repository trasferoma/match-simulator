package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Objects;

public record SeasonStructureReport(List<SeasonChain> chains, CupCostComparison cost,
        EvolutionStopCriteria criteria) {

    public SeasonStructureReport {
        Objects.requireNonNull(chains, "chains must not be null");
        Objects.requireNonNull(cost, "cost must not be null");
        Objects.requireNonNull(criteria, "criteria must not be null");
        chains = List.copyOf(chains);
    }

    public SeasonStructureReport(List<SeasonChain> chains, CupCostComparison cost) {
        this(chains, cost, EvolutionStopCriteria.defaults());
    }

    public List<CriterionOutcome> stopCriteria() {
        return criteria.evaluate(chains);
    }

    public String render() {
        StringBuilder text = new StringBuilder();
        for (SeasonChain chain : chains) {
            String chainText = chain.render();
            text.append(chainText);
        }
        for (CriterionOutcome outcome : stopCriteria()) {
            String outcomeText = outcome.render();
            text.append(outcomeText);
        }
        String costLine = cost.render();
        text.append(costLine);
        return text.toString();
    }
}

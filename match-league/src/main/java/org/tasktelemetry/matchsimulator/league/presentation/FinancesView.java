package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record FinancesView(
        String title,
        String balanceLine,
        String bandLine,
        String payrollLine,
        String expiringLine,
        String movementsTitle,
        List<FinancesLineView> movementLines,
        String managementLine) {

    public FinancesView {
        Objects.requireNonNull(title, "finances title must not be null");
        Objects.requireNonNull(balanceLine, "finances balance line must not be null");
        Objects.requireNonNull(bandLine, "finances band line must not be null");
        Objects.requireNonNull(payrollLine, "finances payroll line must not be null");
        Objects.requireNonNull(expiringLine, "finances expiring line must not be null");
        Objects.requireNonNull(movementsTitle, "finances movements title must not be null");
        Objects.requireNonNull(movementLines, "finances movement lines must not be null");
        Objects.requireNonNull(managementLine, "finances management line must not be null");
        movementLines = List.copyOf(movementLines);
    }
}

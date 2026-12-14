package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record ContractView(
        String contractLine,
        String expiryLine,
        String demandLine,
        String yearsLine,
        List<String> motiveLines,
        boolean renewalOffered,
        String renewalLabel) {

    public ContractView {
        Objects.requireNonNull(contractLine, "contract line must not be null");
        Objects.requireNonNull(expiryLine, "contract expiry line must not be null");
        Objects.requireNonNull(demandLine, "contract demand line must not be null");
        Objects.requireNonNull(yearsLine, "contract years line must not be null");
        Objects.requireNonNull(motiveLines, "contract motive lines must not be null");
        Objects.requireNonNull(renewalLabel, "contract renewal label must not be null");
        motiveLines = List.copyOf(motiveLines);
    }

    public static ContractView none() {
        List<String> noMotives = List.of();
        return new ContractView("", "", "", "", noMotives, false, "");
    }
}

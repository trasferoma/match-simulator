package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record TransferSectionView(
        String priceLine,
        String sellerLine,
        String listedLine,
        String contractLine,
        String salaryNowLine,
        String totalLine,
        boolean purchaseOffered,
        String purchaseLabel,
        String refusalLine) {

    public TransferSectionView {
        Objects.requireNonNull(priceLine, "transfer price line must not be null");
        Objects.requireNonNull(sellerLine, "transfer seller line must not be null");
        Objects.requireNonNull(listedLine, "transfer listed line must not be null");
        Objects.requireNonNull(contractLine, "transfer contract line must not be null");
        Objects.requireNonNull(salaryNowLine, "transfer salary line must not be null");
        Objects.requireNonNull(totalLine, "transfer total line must not be null");
        Objects.requireNonNull(purchaseLabel, "transfer purchase label must not be null");
        Objects.requireNonNull(refusalLine, "transfer refusal line must not be null");
    }

    public static TransferSectionView none() {
        return new TransferSectionView("", "", "", "", "", "", false, "", "");
    }
}

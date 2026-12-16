package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record SaleSectionView(
        boolean saleOffered,
        List<SaleOptionView> options,
        String refusalLine,
        boolean listed,
        String listedLine,
        String withdrawLabel) {

    public SaleSectionView {
        Objects.requireNonNull(options, "sale options must not be null");
        Objects.requireNonNull(refusalLine, "sale refusal line must not be null");
        Objects.requireNonNull(listedLine, "sale listed line must not be null");
        Objects.requireNonNull(withdrawLabel, "sale withdraw label must not be null");
        options = List.copyOf(options);
    }

    public static SaleSectionView none() {
        List<SaleOptionView> noOptions = List.of();
        return new SaleSectionView(false, noOptions, "", false, "", "");
    }
}

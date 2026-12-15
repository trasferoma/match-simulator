package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record NegotiationView(
        String moodLine,
        String requestLine,
        int selectedYears,
        List<TermOptionView> termOptions,
        List<OfferOptionView> offerOptions,
        List<String> motiveLines,
        String reopenLine,
        boolean offerEnabled,
        boolean reopenEnabled,
        String reopenLabel) {

    public NegotiationView {
        Objects.requireNonNull(moodLine, "negotiation mood line must not be null");
        Objects.requireNonNull(requestLine, "negotiation request line must not be null");
        Objects.requireNonNull(termOptions, "negotiation term options must not be null");
        Objects.requireNonNull(offerOptions, "negotiation offer options must not be null");
        Objects.requireNonNull(motiveLines, "negotiation motive lines must not be null");
        Objects.requireNonNull(reopenLine, "negotiation reopen line must not be null");
        Objects.requireNonNull(reopenLabel, "negotiation reopen label must not be null");
        requireNotNegativeYears(selectedYears);
        termOptions = List.copyOf(termOptions);
        offerOptions = List.copyOf(offerOptions);
        motiveLines = List.copyOf(motiveLines);
    }

    public static NegotiationView none() {
        List<TermOptionView> noTerms = List.of();
        List<OfferOptionView> noOffers = List.of();
        List<String> noMotives = List.of();
        return new NegotiationView("", "", 0, noTerms, noOffers, noMotives, "", false, false, "");
    }

    private static void requireNotNegativeYears(int selectedYears) {
        if (selectedYears < 0) {
            throw new IllegalArgumentException("negotiation selected years must not be negative, found "
                    + selectedYears);
        }
    }
}

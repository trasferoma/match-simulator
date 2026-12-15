package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import java.util.List;
import java.util.Objects;

public record NegotiationProfile(
        PatienceProfile patience,
        OfferProfile offers,
        ReopeningProfile reopening,
        TermDistanceProfile term,
        AttachmentProfile attachment) {

    public NegotiationProfile {
        Objects.requireNonNull(patience, "patience profile must not be null");
        Objects.requireNonNull(offers, "offer profile must not be null");
        Objects.requireNonNull(reopening, "reopening profile must not be null");
        Objects.requireNonNull(term, "term distance profile must not be null");
        Objects.requireNonNull(attachment, "attachment profile must not be null");
    }

    public static NegotiationProfile defaults() {
        PatienceProfile patience = defaultPatience();
        OfferProfile offers = defaultOffers();
        ReopeningProfile reopening = defaultReopening();
        TermDistanceProfile term = defaultTerm();
        AttachmentProfile attachment = defaultAttachment();
        return new NegotiationProfile(patience, offers, reopening, term, attachment);
    }

    private static PatienceProfile defaultPatience() {
        int startPatience = 3;
        int attachedBonus = 1;
        int outgrownPenalty = 1;
        int bonusThresholdPoints = 5;
        int impatientAt = 2;
        int tiredAt = 1;
        return new PatienceProfile(startPatience, attachedBonus, outgrownPenalty, bonusThresholdPoints,
                impatientAt, tiredAt);
    }

    private static OfferProfile defaultOffers() {
        int offensiveBelowPercent = 60;
        int offensiveCost = 2;
        int normalCost = 1;
        int closeFromPercent = 90;
        int closeGapClosedPercent = 50;
        int nearFromPercent = 75;
        int nearGapClosedPercent = 25;
        List<Integer> offerStepsPercent = List.of(100, 95, 90, 80, 70);
        return new OfferProfile(offensiveBelowPercent, offensiveCost, normalCost, closeFromPercent,
                closeGapClosedPercent, nearFromPercent, nearGapClosedPercent, offerStepsPercent);
    }

    private static ReopeningProfile defaultReopening() {
        int waitRounds = 4;
        int risePercentPerBreak = 10;
        int maxBreaks = 2;
        return new ReopeningProfile(waitRounds, risePercentPerBreak, maxBreaks);
    }

    private static TermDistanceProfile defaultTerm() {
        int pointsPerYearOfDistance = 8;
        int floorPercentOfValue = 80;
        return new TermDistanceProfile(pointsPerYearOfDistance, floorPercentOfValue);
    }

    private static AttachmentProfile defaultAttachment() {
        int neutralPlayedPercent = 50;
        int playedMaxPoints = 5;
        int comfortableLevelGapPercent = 5;
        int outgrownLevelGapPercent = 25;
        int levelMaxPoints = 5;
        int minutesPerRound = 90;
        return new AttachmentProfile(neutralPlayedPercent, playedMaxPoints, comfortableLevelGapPercent,
                outgrownLevelGapPercent, levelMaxPoints, minutesPerRound);
    }
}

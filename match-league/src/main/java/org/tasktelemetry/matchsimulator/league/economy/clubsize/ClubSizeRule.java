package org.tasktelemetry.matchsimulator.league.economy.clubsize;

import java.util.Objects;
import java.util.OptionalInt;

import org.tasktelemetry.matchsimulator.league.economy.ClubSize;
import org.tasktelemetry.matchsimulator.league.economy.ClubSizeTrack;

public final class ClubSizeRule {

    private final ClubSizeProfile profile;

    private ClubSizeRule(ClubSizeProfile profile) {
        this.profile = profile;
    }

    public static ClubSizeRule standard() {
        ClubSizeProfile defaults = ClubSizeProfile.defaults();
        return of(defaults);
    }

    public static ClubSizeRule of(ClubSizeProfile profile) {
        Objects.requireNonNull(profile, "club size profile must not be null");
        return new ClubSizeRule(profile);
    }

    public ClubSizeVerdict verdictOf(ClubSize size, ClubSizeTrack track, ClubSeasonOutcome outcome) {
        Objects.requireNonNull(size, "club size must not be null");
        Objects.requireNonNull(track, "club size track must not be null");
        Objects.requireNonNull(outcome, "club season outcome must not be null");
        ClubSizeTrack updatedTrack = updatedTrackOf(size, track, outcome);
        ClubSizeChangeReason reason = reasonOf(size, updatedTrack, outcome);
        ClubSize newSize = sizeAfter(size, reason);
        ClubSizeTrack newTrack = trackAfter(reason, updatedTrack);
        return new ClubSizeVerdict(size, newSize, reason, newTrack, outcome);
    }

    private ClubSizeTrack updatedTrackOf(ClubSize size, ClubSizeTrack track, ClubSeasonOutcome outcome) {
        int seasonsFarBelow = isFarBelowExpectations(size, outcome) ? track.seasonsFarBelowExpectations() + 1 : 0;
        boolean largeInLowestSeries = size == ClubSize.LARGE && outcome.stayedInLowestSeries();
        int seasonsLargeInLowestSeries = largeInLowestSeries ? track.seasonsLargeInLowestSeries() + 1 : 0;
        return new ClubSizeTrack(seasonsFarBelow, seasonsLargeInLowestSeries);
    }

    private ClubSizeChangeReason reasonOf(ClubSize size, ClubSizeTrack updatedTrack, ClubSeasonOutcome outcome) {
        boolean canGrow = size != ClubSize.LARGE;
        boolean canShrink = size != ClubSize.SMALL;
        boolean farBelowLongEnough = updatedTrack.seasonsFarBelowExpectations() >= profile.belowSeasonsForDescent();
        boolean lowestSeriesLongEnough = updatedTrack.seasonsLargeInLowestSeries()
                >= profile.lowestSeriesSeasonsForLargeDescent();
        if (canGrow && isUnexpectedPromotion(outcome)) {
            return ClubSizeChangeReason.UNEXPECTED_PROMOTION;
        }
        if (canGrow && isFarAboveExpectations(size, outcome)) {
            return ClubSizeChangeReason.FAR_ABOVE_EXPECTATIONS;
        }
        if (canShrink && farBelowLongEnough) {
            return ClubSizeChangeReason.FAR_BELOW_EXPECTATIONS;
        }
        if (size == ClubSize.LARGE && lowestSeriesLongEnough) {
            return ClubSizeChangeReason.LONG_STAY_IN_LOWEST_SERIES;
        }
        return ClubSizeChangeReason.UNCHANGED;
    }

    private boolean isUnexpectedPromotion(ClubSeasonOutcome outcome) {
        int positionsOutsidePromotionZone = outcome.expectedPosition() - outcome.promotionPlaces();
        boolean farOutsidePromotionZone = positionsOutsidePromotionZone
                >= profile.unexpectedPromotionMarginPositions();
        return outcome.hasExpectation() && outcome.promoted() && farOutsidePromotionZone;
    }

    private boolean isFarAboveExpectations(ClubSize size, ClubSeasonOutcome outcome) {
        OptionalInt growthPositions = profile.growthPositionsOf(size);
        return outcome.hasExpectation() && growthPositions.isPresent()
                && gapOf(outcome) <= -growthPositions.getAsInt();
    }

    private boolean isFarBelowExpectations(ClubSize size, ClubSeasonOutcome outcome) {
        OptionalInt descentPositions = profile.descentPositionsOf(size);
        return outcome.hasExpectation() && descentPositions.isPresent()
                && gapOf(outcome) >= descentPositions.getAsInt();
    }

    private static int gapOf(ClubSeasonOutcome outcome) {
        return outcome.finalPosition() - outcome.expectedPosition();
    }

    private static ClubSize sizeAfter(ClubSize size, ClubSizeChangeReason reason) {
        return switch (reason) {
            case UNEXPECTED_PROMOTION, FAR_ABOVE_EXPECTATIONS -> ClubSize.values()[size.ordinal() + 1];
            case FAR_BELOW_EXPECTATIONS, LONG_STAY_IN_LOWEST_SERIES -> ClubSize.values()[size.ordinal() - 1];
            case UNCHANGED -> size;
        };
    }

    private static ClubSizeTrack trackAfter(ClubSizeChangeReason reason, ClubSizeTrack updatedTrack) {
        if (reason == ClubSizeChangeReason.UNCHANGED) {
            return updatedTrack;
        }
        return ClubSizeTrack.none();
    }
}

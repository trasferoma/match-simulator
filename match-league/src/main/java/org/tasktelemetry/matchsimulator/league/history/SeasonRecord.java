package org.tasktelemetry.matchsimulator.league.history;

import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;

public record SeasonRecord(int seasonNumber, RatingLedger ratings, Optional<UserSeasonOutcome> userOutcome) {

    private static final int FIRST_SEASON_NUMBER = 1;

    public SeasonRecord {
        Objects.requireNonNull(ratings, "record ratings must not be null");
        Objects.requireNonNull(userOutcome, "record user outcome must not be null");
        requireSeasonNumberFromOne(seasonNumber);
    }

    private static void requireSeasonNumberFromOne(int seasonNumber) {
        if (seasonNumber < FIRST_SEASON_NUMBER) {
            throw new IllegalArgumentException("record season number starts from " + FIRST_SEASON_NUMBER
                    + ", was " + seasonNumber);
        }
    }
}

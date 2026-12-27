package org.tasktelemetry.matchsimulator.league.history;

import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;

public record SeasonRecord(int seasonNumber, RatingLedger ratings, Optional<UserSeasonOutcome> userOutcome,
        SeasonPodiums podiums, SeasonHonours honours) {

    private static final int FIRST_SEASON_NUMBER = 1;
    private static final SeasonPodiums NO_PODIUMS = SeasonPodiums.none();
    private static final SeasonHonours NO_HONOURS = SeasonHonours.none();

    public SeasonRecord {
        Objects.requireNonNull(ratings, "record ratings must not be null");
        Objects.requireNonNull(userOutcome, "record user outcome must not be null");
        Objects.requireNonNull(podiums, "record podiums must not be null");
        Objects.requireNonNull(honours, "record honours must not be null");
        requireSeasonNumberFromOne(seasonNumber);
    }

    public SeasonRecord(int seasonNumber, RatingLedger ratings, Optional<UserSeasonOutcome> userOutcome,
            SeasonPodiums podiums) {
        this(seasonNumber, ratings, userOutcome, podiums, NO_HONOURS);
    }

    public SeasonRecord(int seasonNumber, RatingLedger ratings, Optional<UserSeasonOutcome> userOutcome) {
        this(seasonNumber, ratings, userOutcome, NO_PODIUMS);
    }

    private static void requireSeasonNumberFromOne(int seasonNumber) {
        if (seasonNumber < FIRST_SEASON_NUMBER) {
            throw new IllegalArgumentException("record season number starts from " + FIRST_SEASON_NUMBER
                    + ", was " + seasonNumber);
        }
    }
}

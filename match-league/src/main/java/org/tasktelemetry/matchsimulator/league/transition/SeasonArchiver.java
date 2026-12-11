package org.tasktelemetry.matchsimulator.league.transition;

import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.history.SeasonRecord;
import org.tasktelemetry.matchsimulator.league.history.UserSeasonOutcome;
import org.tasktelemetry.matchsimulator.league.leaders.PodiumSelector;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.tally.TallyLedger;

public final class SeasonArchiver {

    private final SeasonReviewer seasonReviewer;
    private final PodiumSelector podiumSelector;

    public SeasonArchiver(SeasonReviewer seasonReviewer) {
        this.seasonReviewer = Objects.requireNonNull(seasonReviewer, "season reviewer must not be null");
        PodiumSelector standardSelector = PodiumSelector.standard();
        this.podiumSelector = standardSelector;
    }

    public SeasonArchiver(SeasonReviewer seasonReviewer, PodiumSelector podiumSelector) {
        this.seasonReviewer = Objects.requireNonNull(seasonReviewer, "season reviewer must not be null");
        this.podiumSelector = Objects.requireNonNull(podiumSelector, "podium selector must not be null");
    }

    public static SeasonArchiver standard() {
        SeasonReviewer seasonReviewer = SeasonReviewer.standard();
        return new SeasonArchiver(seasonReviewer);
    }

    public SeasonRecord archive(Season finished) {
        Objects.requireNonNull(finished, "finished season must not be null");
        requireOver(finished);
        int seasonNumber = finished.seasonNumber();
        RatingLedger ratings = finished.ratings();
        Optional<UserSeasonOutcome> userOutcome = outcomeOfTheUserTeam(finished);
        SeasonPodiums podiums = selectPodiums(finished);
        return new SeasonRecord(seasonNumber, ratings, userOutcome, podiums);
    }

    private SeasonPodiums selectPodiums(Season finished) {
        TallyLedger tallies = finished.tallies();
        int closedRounds = finished.closedRoundCount();
        return podiumSelector.select(finished.league(), tallies, closedRounds);
    }

    private void requireOver(Season season) {
        if (!season.isOver()) {
            throw new IllegalArgumentException("only a finished season can be archived: season "
                    + season.seasonNumber() + " has only " + season.closedRoundCount() + " closed rounds");
        }
    }

    private Optional<UserSeasonOutcome> outcomeOfTheUserTeam(Season finished) {
        if (finished.league().userTeam().isEmpty()) {
            return Optional.empty();
        }
        SeasonReview review = seasonReviewer.review(finished);
        UserSeasonOutcome outcome = new UserSeasonOutcome(review.division(), review.finalPosition(), review.cup());
        return Optional.of(outcome);
    }
}

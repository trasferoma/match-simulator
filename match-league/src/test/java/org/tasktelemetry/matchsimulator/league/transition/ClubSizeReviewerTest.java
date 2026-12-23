package org.tasktelemetry.matchsimulator.league.transition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.ClubSize;
import org.tasktelemetry.matchsimulator.league.economy.ClubSizeTrack;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeChangeReason;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeProfile;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeReview;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeRule;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeStepThresholds;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeVerdict;
import org.tasktelemetry.matchsimulator.league.management.ExpectedPositions;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;

class ClubSizeReviewerTest {

    private static final ClubSizeStepThresholds LOW_STEP = new ClubSizeStepThresholds(3, 3);
    private static final ClubSizeProfile LOW_THRESHOLDS = new ClubSizeProfile(2, LOW_STEP, LOW_STEP, 1, 1);
    private static final String USER_TEAM = "a4";
    private static final Set<String> LARGE_TEAMS = Set.of("a3", "b4");
    private static final Map<String, Integer> FINAL_POSITIONS = Map.of("a1", 1, "a2", 2, "a3", 3, "a4", 4,
            "b1", 1, "b2", 2, "b3", 3, "b4", 4);

    private final ClubSizeReviewer reviewer = ClubSizeReviewer.of(ClubSizeRule.of(LOW_THRESHOLDS),
            MovementProfile.defaults(), new StandingsCalculator());
    private final MovementPlanner movementPlanner = new MovementPlanner();

    @Test
    void everyTeamIsJudgedOnItsExpectedPositionItsFinalPositionAndItsMovement() {
        Season finished = finishedSeasonWithSizesAndExpectations(Map.of("a4", 1, "b1", 4, "b2", 3));
        SeasonMovements movements = movementPlanner.plan(finished);

        ClubSizeReview review = reviewer.review(finished, finished.economy(), movements);

        assertThat(review.verdictByTeam().keySet())
                .containsExactly("a1", "a2", "a3", "a4", "b1", "b2", "b3", "b4");
        assertThat(reasonsOfTheChanges(review)).containsExactly(
                entry("a4", ClubSizeChangeReason.FAR_BELOW_EXPECTATIONS),
                entry("b1", ClubSizeChangeReason.UNEXPECTED_PROMOTION),
                entry("b4", ClubSizeChangeReason.LONG_STAY_IN_LOWEST_SERIES));
    }

    @Test
    void aPromotionIsUnexpectedOnlyBeyondTheMarginMeasuredFromThePromotionPlacesOfTheSeries() {
        Season finished = finishedSeasonWithSizesAndExpectations(Map.of("b1", 4, "b2", 3));
        SeasonMovements movements = movementPlanner.plan(finished);

        ClubSizeReview review = reviewer.review(finished, finished.economy(), movements);

        assertThat(review.changeOf("b1")).isPresent();
        assertThat(review.changeOf("b2")).isEmpty();
    }

    @Test
    void withoutExpectedPositionsNoTeamIsJudgedOnWhatItWasExpectedToDo() {
        Season finished = finishedSeasonWithSizes();
        SeasonMovements movements = movementPlanner.plan(finished);

        ClubSizeReview review = reviewer.review(finished, finished.economy(), movements);

        assertThat(reasonsOfTheChanges(review))
                .containsExactly(entry("b4", ClubSizeChangeReason.LONG_STAY_IN_LOWEST_SERIES));
    }

    @Test
    void aClosedEconomyHasNoReviewAndStaysTheSame() {
        Season finished = finishedSeasonWithSizesAndExpectations(Map.of("a4", 1));
        SeasonMovements movements = movementPlanner.plan(finished);
        LeagueEconomy closed = LeagueEconomy.none();

        ClubSizeReview review = reviewer.review(finished, closed, movements);
        LeagueEconomy resized = reviewer.resized(closed, review);

        assertThat(review).isEqualTo(ClubSizeReview.none());
        assertThat(resized).isEqualTo(closed);
    }

    @Test
    void resizingChangesOnlyTheSizeAndTheTrackOfTheAccountsOfTheChangedTeams() {
        Season finished = finishedSeasonWithSizesAndExpectations(Map.of("a4", 1, "b1", 4));
        SeasonMovements movements = movementPlanner.plan(finished);
        LeagueEconomy economy = finished.economy();
        ClubSizeReview review = reviewer.review(finished, economy, movements);

        LeagueEconomy resized = reviewer.resized(economy, review);

        assertThat(resized.contracts()).isEqualTo(economy.contracts());
        for (String teamName : economy.accounts().keySet()) {
            ClubAccount expected = expectedAccountAfterTheReview(economy.account(teamName), review, teamName);
            assertThat(resized.account(teamName)).isEqualTo(expected);
        }
    }

    @Test
    void aSeasonNotYetFinishedCannotBeReviewed() {
        League league = FinishedSeasons.twoSeriesLeague(USER_TEAM);
        Season started = Season.started(league);
        SeasonMovements noMovements = new SeasonMovements(List.of());

        assertThatThrownBy(() -> reviewer.review(started, LeagueEconomy.none(), noMovements))
                .isInstanceOf(IllegalStateException.class);
    }

    private ClubAccount expectedAccountAfterTheReview(ClubAccount account, ClubSizeReview review, String teamName) {
        ClubSizeVerdict change = review.changeOf(teamName).orElse(null);
        if (change == null) {
            return account;
        }
        return account.withSize(change.size(), change.track());
    }

    private Map<String, ClubSizeChangeReason> reasonsOfTheChanges(ClubSizeReview review) {
        Map<String, ClubSizeChangeReason> reasons = new LinkedHashMap<>();
        for (Map.Entry<String, ClubSizeVerdict> change : review.changes().entrySet()) {
            reasons.put(change.getKey(), change.getValue().reason());
        }
        return reasons;
    }

    private Season finishedSeasonWithSizesAndExpectations(Map<String, Integer> expectedOverrides) {
        Season finished = finishedSeasonWithSizes();
        Map<String, Integer> expected = new LinkedHashMap<>();
        for (String teamName : finished.economy().accounts().keySet()) {
            expected.put(teamName, expectedOverrides.getOrDefault(teamName, FINAL_POSITIONS.get(teamName)));
        }
        ExpectedPositions expectedPositions = new ExpectedPositions(expected);
        finished.recordExpectedPositions(expectedPositions);
        return finished;
    }

    private Season finishedSeasonWithSizes() {
        League league = FinishedSeasons.twoSeriesLeague(USER_TEAM);
        Season finished = FinishedSeasons.withoutCup(league);
        Season opened = FirstSeasonStarter.standardWithoutMarket().start(league);
        LeagueEconomy economy = opened.economy();
        for (String teamName : FINAL_POSITIONS.keySet()) {
            ClubSize size = LARGE_TEAMS.contains(teamName) ? ClubSize.LARGE : ClubSize.MEDIUM;
            economy = withSize(economy, teamName, size);
        }
        finished.recordEconomy(economy);
        return finished;
    }

    private LeagueEconomy withSize(LeagueEconomy economy, String teamName, ClubSize size) {
        ClubAccount account = economy.account(teamName);
        ClubAccount resized = account.withSize(size, ClubSizeTrack.none());
        return economy.withAccount(teamName, resized);
    }
}

package org.tasktelemetry.matchsimulator.league.transition;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;

import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSeasonOutcome;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeReview;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeRule;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeVerdict;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.standings.Standings;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.standings.StandingsRow;

public final class ClubSizeReviewer {

    private static final int NO_PROMOTION_PLACES = 0;

    private final ClubSizeRule rule;
    private final MovementProfile movementProfile;
    private final StandingsCalculator standingsCalculator;

    private ClubSizeReviewer(ClubSizeRule rule, MovementProfile movementProfile,
            StandingsCalculator standingsCalculator) {
        this.rule = rule;
        this.movementProfile = movementProfile;
        this.standingsCalculator = standingsCalculator;
    }

    public static ClubSizeReviewer standard() {
        ClubSizeRule standardRule = ClubSizeRule.standard();
        MovementProfile defaultProfile = MovementProfile.defaults();
        StandingsCalculator calculator = new StandingsCalculator();
        return of(standardRule, defaultProfile, calculator);
    }

    public static ClubSizeReviewer of(ClubSizeRule rule, MovementProfile movementProfile,
            StandingsCalculator standingsCalculator) {
        Objects.requireNonNull(rule, "club size rule must not be null");
        Objects.requireNonNull(movementProfile, "movement profile must not be null");
        Objects.requireNonNull(standingsCalculator, "standings calculator must not be null");
        return new ClubSizeReviewer(rule, movementProfile, standingsCalculator);
    }

    public ClubSizeReview review(Season finished, LeagueEconomy economy, SeasonMovements movements) {
        Objects.requireNonNull(finished, "finished season must not be null");
        Objects.requireNonNull(economy, "economy must not be null");
        Objects.requireNonNull(movements, "season movements must not be null");
        requireFinished(finished);
        if (!economy.isOpen()) {
            return ClubSizeReview.none();
        }
        Map<String, ClubSizeVerdict> verdictByTeam = new LinkedHashMap<>();
        for (LeagueGroup group : finished.league().groups()) {
            Map<String, ClubSizeVerdict> verdictsOfGroup = verdictsOfGroup(finished, group, economy, movements);
            verdictByTeam.putAll(verdictsOfGroup);
        }
        return new ClubSizeReview(verdictByTeam);
    }

    public LeagueEconomy resized(LeagueEconomy economy, ClubSizeReview review) {
        Objects.requireNonNull(economy, "economy must not be null");
        Objects.requireNonNull(review, "club size review must not be null");
        LeagueEconomy resized = economy;
        for (Map.Entry<String, ClubSizeVerdict> entry : review.verdictByTeam().entrySet()) {
            String teamName = entry.getKey();
            ClubSizeVerdict verdict = entry.getValue();
            ClubAccount account = resized.account(teamName);
            ClubAccount resizedAccount = account.withSize(verdict.size(), verdict.track());
            resized = resized.withAccount(teamName, resizedAccount);
        }
        return resized;
    }

    private Map<String, ClubSizeVerdict> verdictsOfGroup(Season finished, LeagueGroup group,
            LeagueEconomy economy, SeasonMovements movements) {
        Map<String, Integer> finalPositionByTeam = finalPositionsOf(finished, group);
        SeriesFacts series = seriesFactsOf(finished, group);
        Map<String, ClubSizeVerdict> verdictByTeam = new LinkedHashMap<>();
        for (LeagueTeam team : group.teams()) {
            String teamName = team.name();
            int finalPosition = finalPositionByTeam.get(teamName);
            ClubSeasonOutcome outcome = outcomeOf(finished, teamName, finalPosition, series, movements);
            ClubAccount account = economy.account(teamName);
            ClubSizeVerdict verdict = rule.verdictOf(account.size(), account.sizeTrack(), outcome);
            verdictByTeam.put(teamName, verdict);
        }
        return verdictByTeam;
    }

    private Map<String, Integer> finalPositionsOf(Season finished, LeagueGroup group) {
        Standings standings = standingsCalculator.calculate(finished, group);
        Map<String, Integer> finalPositionByTeam = new LinkedHashMap<>();
        for (StandingsRow row : standings.rows()) {
            finalPositionByTeam.put(row.teamName(), row.position());
        }
        return finalPositionByTeam;
    }

    private SeriesFacts seriesFactsOf(Season finished, LeagueGroup group) {
        List<LeagueGroup> groups = finished.league().groups();
        String highestDivision = groups.getFirst().division();
        String lowestDivision = groups.getLast().division();
        String division = group.division();
        boolean highest = division.equals(highestDivision);
        boolean lowest = division.equals(lowestDivision);
        int promotionPlaces = highest ? NO_PROMOTION_PLACES : movementProfile.promotedPerBoundary();
        return new SeriesFacts(promotionPlaces, lowest);
    }

    private ClubSeasonOutcome outcomeOf(Season finished, String teamName, int finalPosition, SeriesFacts series,
            SeasonMovements movements) {
        boolean promoted = isPromoted(movements, teamName);
        boolean stayedInLowestSeries = series.lowest() && !promoted;
        OptionalInt expectedPosition = finished.expectedPositions().positionOf(teamName);
        if (expectedPosition.isEmpty()) {
            return ClubSeasonOutcome.withoutExpectation(finalPosition, series.promotionPlaces(), promoted,
                    stayedInLowestSeries);
        }
        return new ClubSeasonOutcome(expectedPosition.getAsInt(), finalPosition, series.promotionPlaces(), promoted,
                stayedInLowestSeries);
    }

    private boolean isPromoted(SeasonMovements movements, String teamName) {
        return movements.movementOf(teamName)
                .filter(movement -> movement.kind() == MovementKind.PROMOTED)
                .isPresent();
    }

    private void requireFinished(Season season) {
        if (!season.isOver()) {
            throw new IllegalStateException("club size review needs a finished season, but only "
                    + season.closedRoundCount() + " rounds are closed");
        }
    }

    private record SeriesFacts(int promotionPlaces, boolean lowest) {
    }
}

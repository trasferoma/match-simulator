package org.tasktelemetry.matchsimulator.summary.report;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.dugout.RoleWording;
import org.tasktelemetry.matchsimulator.message.UserMessages;
import org.tasktelemetry.matchsimulator.summary.MatchRatings;
import org.tasktelemetry.matchsimulator.summary.PlayerRating;

public final class MatchRatingsPresenter {

    private static final int TENTHS_PER_POINT = 10;

    private final UserMessages messages;
    private final RoleWording roleWording;

    public MatchRatingsPresenter(UserMessages messages) {
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.roleWording = new RoleWording(messages);
    }

    public static MatchRatingsPresenter italian() {
        UserMessages italian = UserMessages.italian();
        return new MatchRatingsPresenter(italian);
    }

    public MatchRatingsView ratingsOf(MatchRatings ratings, String homeName, String awayName) {
        Objects.requireNonNull(ratings, "ratings must not be null");
        Objects.requireNonNull(homeName, "home name must not be null");
        Objects.requireNonNull(awayName, "away name must not be null");
        List<PlayerRating> bestPlayers = ratings.bestPlayer().stream()
                .toList();
        MatchRatingsView.Team home = describeTeam(homeName, ratings.home(), bestPlayers);
        MatchRatingsView.Team away = describeTeam(awayName, ratings.away(), bestPlayers);
        String emptyText = messages.text(ReportText.NO_RATINGS);
        return new MatchRatingsView(home, away, emptyText);
    }

    private MatchRatingsView.Team describeTeam(String teamName, List<PlayerRating> teamRatings,
            List<PlayerRating> bestPlayers) {
        PlayerRating teamBest = bestOfTheTeam(teamRatings, bestPlayers);
        List<MatchRatingsView.Line> lines = teamRatings.stream()
                .map(rating -> describeLine(rating, bestPlayers, rating.equals(teamBest)))
                .toList();
        return new MatchRatingsView.Team(teamName, lines);
    }

    private PlayerRating bestOfTheTeam(List<PlayerRating> teamRatings, List<PlayerRating> bestPlayers) {
        Optional<PlayerRating> matchBestInTheTeam = teamRatings.stream()
                .filter(bestPlayers::contains)
                .findFirst();
        return matchBestInTheTeam.orElseGet(() -> teamRatings.stream()
                .max(Comparator.comparingInt(PlayerRating::ratingTenths))
                .orElse(null));
    }

    private MatchRatingsView.Line describeLine(PlayerRating rating, List<PlayerRating> bestPlayers,
            boolean bestOfTeam) {
        String roleText = describeRole(rating);
        String minutesText = describeMinutes(rating);
        String ratingText = describeRatingValue(rating.ratingTenths());
        boolean best = bestPlayers.contains(rating);
        return new MatchRatingsView.Line(rating.playerName(), roleText, minutesText, ratingText, best, bestOfTeam);
    }

    private String describeRole(PlayerRating rating) {
        return roleWording.describe(rating.role());
    }

    private String describeMinutes(PlayerRating rating) {
        return messages.text(ReportText.MINUTES_PLAYED, rating.minutes());
    }

    private String describeRatingValue(int ratingTenths) {
        int wholePoints = ratingTenths / TENTHS_PER_POINT;
        int tenths = ratingTenths % TENTHS_PER_POINT;
        return messages.text(ReportText.RATING_VALUE, wholePoints, tenths);
    }
}

package org.tasktelemetry.matchsimulator.summary;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

public record MatchRatings(List<PlayerRating> home, List<PlayerRating> away) {

    private static final Comparator<PlayerRating> BY_RATING_THEN_MINUTES = Comparator
            .comparingInt(PlayerRating::ratingTenths)
            .thenComparingInt(PlayerRating::minutes);

    public MatchRatings {
        Objects.requireNonNull(home, "home ratings must not be null");
        Objects.requireNonNull(away, "away ratings must not be null");
        home = List.copyOf(home);
        away = List.copyOf(away);
    }

    public Optional<PlayerRating> bestPlayer() {
        Stream<PlayerRating> homeRatings = home.stream();
        Stream<PlayerRating> awayRatings = away.stream();
        Stream<PlayerRating> bothSides = Stream.concat(homeRatings, awayRatings);
        return bothSides.max(BY_RATING_THEN_MINUTES);
    }
}

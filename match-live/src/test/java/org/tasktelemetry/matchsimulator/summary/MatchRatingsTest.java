package org.tasktelemetry.matchsimulator.summary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class MatchRatingsTest {

    private static PlayerRating rating(String team, String player, int minutes, int tenths) {
        return new PlayerRating(team, player, Role.MIDFIELDER, minutes, tenths);
    }

    @Test
    void theRatingsOfBothSidesAreKeptInOrder() {
        PlayerRating first = rating("Reds", "Rossi", 90, 63);
        PlayerRating second = rating("Reds", "Bianchi", 70, 58);
        PlayerRating third = rating("Blues", "Verdi", 90, 71);

        MatchRatings ratings = new MatchRatings(List.of(first, second), List.of(third));

        assertThat(ratings.home()).containsExactly(first, second);
        assertThat(ratings.away()).containsExactly(third);
    }

    @Test
    void theListsAreCopiedAndNotModifiable() {
        List<PlayerRating> home = new ArrayList<>(List.of(rating("Reds", "Rossi", 90, 63)));
        MatchRatings ratings = new MatchRatings(home, List.of());

        home.add(rating("Reds", "Bianchi", 90, 60));

        assertThat(ratings.home()).hasSize(1);
        assertThatThrownBy(() -> ratings.home().add(rating("Reds", "Neri", 90, 60)))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> ratings.away().add(rating("Blues", "Neri", 90, 60)))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void missingListsOrNullElementsAreRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> new MatchRatings(null, List.of()))
                .withMessage("home ratings must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new MatchRatings(List.of(), null))
                .withMessage("away ratings must not be null");
        List<PlayerRating> withNull = new ArrayList<>();
        withNull.add(null);
        assertThatNullPointerException().isThrownBy(() -> new MatchRatings(withNull, List.of()));
    }

    @Test
    void withoutRatingsThereIsNoBestPlayer() {
        MatchRatings ratings = new MatchRatings(List.of(), List.of());

        assertThat(ratings.bestPlayer()).isEmpty();
    }

    @Test
    void theBestPlayerHasTheHighestRatingOnEitherSide() {
        PlayerRating best = rating("Blues", "Verdi", 60, 82);
        MatchRatings ratings = new MatchRatings(
                List.of(rating("Reds", "Rossi", 90, 80), rating("Reds", "Bianchi", 90, 61)),
                List.of(rating("Blues", "Neri", 90, 70), best));

        Optional<PlayerRating> bestPlayer = ratings.bestPlayer();

        assertThat(bestPlayer).contains(best);
    }

    @Test
    void onTheSameRatingTheMostMinutesWins() {
        PlayerRating moreMinutes = rating("Reds", "Bianchi", 90, 75);
        MatchRatings ratings = new MatchRatings(
                List.of(rating("Reds", "Rossi", 45, 75), moreMinutes),
                List.of(rating("Blues", "Verdi", 60, 75)));

        Optional<PlayerRating> bestPlayer = ratings.bestPlayer();

        assertThat(bestPlayer).contains(moreMinutes);
    }

    @Test
    void onTheSameRatingAndMinutesTheFirstInOrderWins() {
        PlayerRating firstOfHome = rating("Reds", "Rossi", 90, 75);
        MatchRatings ratings = new MatchRatings(
                List.of(firstOfHome, rating("Reds", "Bianchi", 90, 75)),
                List.of(rating("Blues", "Verdi", 90, 75)));

        Optional<PlayerRating> bestPlayer = ratings.bestPlayer();

        assertThat(bestPlayer).contains(firstOfHome);
    }
}

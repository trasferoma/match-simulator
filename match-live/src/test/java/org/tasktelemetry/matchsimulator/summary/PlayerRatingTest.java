package org.tasktelemetry.matchsimulator.summary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class PlayerRatingTest {

    @Test
    void aRatingKeepsItsValues() {
        PlayerRating rating = new PlayerRating("Reds", "Rossi", Role.DEFENDER, 90, 63);

        assertThat(rating.teamName()).isEqualTo("Reds");
        assertThat(rating.playerName()).isEqualTo("Rossi");
        assertThat(rating.role()).isEqualTo(Role.DEFENDER);
        assertThat(rating.minutes()).isEqualTo(90);
        assertThat(rating.ratingTenths()).isEqualTo(63);
    }

    @Test
    void theLimitsOfTheScaleAreAccepted() {
        PlayerRating lowest = new PlayerRating("Reds", "Rossi", Role.FORWARD, 20, 30);
        PlayerRating highest = new PlayerRating("Reds", "Rossi", Role.FORWARD, 20, 100);

        assertThat(lowest.ratingTenths()).isEqualTo(30);
        assertThat(highest.ratingTenths()).isEqualTo(100);
    }

    @Test
    void aRatingBelowOrAboveTheScaleIsRejected() {
        assertThatThrownBy(() -> new PlayerRating("Reds", "Rossi", Role.FORWARD, 90, 29))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("rating must be between 30 and 100 tenths, was 29");
        assertThatThrownBy(() -> new PlayerRating("Reds", "Rossi", Role.FORWARD, 90, 101))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("rating must be between 30 and 100 tenths, was 101");
    }

    @Test
    void zeroOrNegativeMinutesAreRejected() {
        assertThatThrownBy(() -> new PlayerRating("Reds", "Rossi", Role.FORWARD, 0, 60))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("rating minutes must be positive, was 0");
        assertThatThrownBy(() -> new PlayerRating("Reds", "Rossi", Role.FORWARD, -5, 60))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("rating minutes must be positive, was -5");
    }

    @Test
    void aBlankTeamOrPlayerNameIsRejected() {
        assertThatThrownBy(() -> new PlayerRating(" ", "Rossi", Role.FORWARD, 90, 60))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("rating team name must not be blank");
        assertThatThrownBy(() -> new PlayerRating("Reds", "", Role.FORWARD, 90, 60))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("rating player name must not be blank");
    }

    @Test
    void aMissingNameOrRoleIsRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> new PlayerRating(null, "Rossi", Role.FORWARD, 90, 60))
                .withMessage("rating team name must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new PlayerRating("Reds", null, Role.FORWARD, 90, 60))
                .withMessage("rating player name must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new PlayerRating("Reds", "Rossi", null, 90, 60))
                .withMessage("rating role must not be null");
    }
}

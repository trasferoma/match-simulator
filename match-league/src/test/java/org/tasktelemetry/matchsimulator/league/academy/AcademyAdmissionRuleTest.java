package org.tasktelemetry.matchsimulator.league.academy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.generation.PlayerStrengthMeter;

class AcademyAdmissionRuleTest {

    private static final double SERIES_LEVEL = 60.0;
    private static final int PLACES_PLENTY = 7;

    private final AcademyAdmissionRule rule =
            new AcademyAdmissionRule(AcademyProfile.defaults(), PlayerStrengthMeter.standard());

    @ParameterizedTest
    @MethodSource("strengthsAndTheirAdmission")
    void aCandidateEntersFromTheSeriesLevelMinusTheToleranceUpwardsWithoutCeiling(int strength, boolean admitted) {
        Player candidate = candidate("Only", strength);

        List<Player> entered = rule.admit(List.of(candidate), SERIES_LEVEL, PLACES_PLENTY);

        assertThat(entered).isEqualTo(admitted ? List.of(candidate) : List.of());
    }

    @Test
    void whenMoreThanTwoQualifyTheBestTwoEnterAndTiesKeepTheOrderOfGeneration() {
        List<Player> candidates = List.of(candidate("First", 58), candidate("Second", 70), candidate("Third", 62),
                candidate("Fourth", 70), candidate("Fifth", 75), candidate("Sixth", 40));

        List<Player> entered = rule.admit(candidates, SERIES_LEVEL, PLACES_PLENTY);

        assertThat(entered).extracting(Player::name).containsExactly("Fifth", "Second");
    }

    @ParameterizedTest
    @MethodSource("placesAndTheirEntrants")
    void theEntrantsAreLimitedByThePlacesLeftInTheRoster(int placesLeft, List<String> expectedNames) {
        List<Player> candidates = List.of(candidate("Best", 70), candidate("Middle", 65), candidate("Last", 62));

        List<Player> entered = rule.admit(candidates, SERIES_LEVEL, placesLeft);

        assertThat(entered).extracting(Player::name).containsExactlyElementsOf(expectedNames);
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, -5})
    void negativePlacesAreRejected(int placesLeft) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> rule.admit(List.of(), SERIES_LEVEL, placesLeft))
                .withMessageContaining(String.valueOf(placesLeft));
    }

    private static Stream<Arguments> strengthsAndTheirAdmission() {
        return Stream.of(
                Arguments.of(55, true),
                Arguments.of(54, false),
                Arguments.of(60, true),
                Arguments.of(80, true));
    }

    private static Stream<Arguments> placesAndTheirEntrants() {
        return Stream.of(
                Arguments.of(0, List.of()),
                Arguments.of(1, List.of("Best")),
                Arguments.of(2, List.of("Best", "Middle")),
                Arguments.of(3, List.of("Best", "Middle")));
    }

    private static Player candidate(String name, int strength) {
        return AcademyLeagues.playerOfStrength(name, Role.MIDFIELDER, strength);
    }
}

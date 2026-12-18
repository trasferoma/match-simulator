package org.tasktelemetry.matchsimulator.league.academy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;

class AcademyProfileTest {

    private static AcademyProfile profile(int candidateCount, int maximumAdmitted, int minimumAge, int maximumAge,
            int contractYears, int levelGap, int levelSpread, int tolerance, int talentPercent, int talentBonus) {
        return new AcademyProfile(candidateCount, maximumAdmitted, minimumAge, maximumAge, contractYears, levelGap,
                levelSpread, tolerance, talentPercent, talentBonus);
    }

    private static Arguments invalid(String rule, Supplier<AcademyProfile> profile) {
        return Arguments.of(rule, profile);
    }

    static Stream<Arguments> invalidProfiles() {
        return Stream.of(
                invalid("candidate count", () -> profile(0, 1, 16, 17, 2, 14, 6, 5, 1, 22)),
                invalid("maximum admitted", () -> profile(5, 0, 16, 17, 2, 14, 6, 5, 1, 22)),
                invalid("maximum admitted", () -> profile(5, 6, 16, 17, 2, 14, 6, 5, 1, 22)),
                invalid("minimum age", () -> profile(5, 2, Player.MIN_AGE - 1, 17, 2, 14, 6, 5, 1, 22)),
                invalid("maximum age", () -> profile(5, 2, 16, Player.MAX_AGE + 1, 2, 14, 6, 5, 1, 22)),
                invalid("minimum age", () -> profile(5, 2, 18, 17, 2, 14, 6, 5, 1, 22)),
                invalid("contract years", () -> profile(5, 2, 16, 17, PlayerContract.MIN_YEARS - 1, 14, 6, 5, 1, 22)),
                invalid("contract years", () -> profile(5, 2, 16, 17, PlayerContract.MAX_YEARS + 1, 14, 6, 5, 1, 22)),
                invalid("level gap", () -> profile(5, 2, 16, 17, 2, -1, 6, 5, 1, 22)),
                invalid("level spread", () -> profile(5, 2, 16, 17, 2, 14, -1, 5, 1, 22)),
                invalid("tolerance", () -> profile(5, 2, 16, 17, 2, 14, 6, -1, 1, 22)),
                invalid("talent percent", () -> profile(5, 2, 16, 17, 2, 14, 6, 5, -1, 22)),
                invalid("talent percent", () -> profile(5, 2, 16, 17, 2, 14, 6, 5, 101, 22)),
                invalid("talent bonus", () -> profile(5, 2, 16, 17, 2, 14, 6, 5, 1, -1)));
    }

    @Test
    void theDefaultsAreAValidProfile() {
        AcademyProfile defaults = AcademyProfile.defaults();

        assertThat(defaults).isEqualTo(profile(5, 2, 16, 17, 2, 14, 6, 5, 1, 22));
    }

    @Test
    void theBoundsOfEveryRangeAreAccepted() {
        AcademyProfile lowest = profile(1, 1, Player.MIN_AGE, Player.MIN_AGE, PlayerContract.MIN_YEARS, 0, 0, 0, 0, 0);
        AcademyProfile highest = profile(5, 5, Player.MAX_AGE, Player.MAX_AGE, PlayerContract.MAX_YEARS, 0, 0, 0, 100, 0);

        assertThat(lowest.candidateCount()).isEqualTo(1);
        assertThat(highest.talentPercent()).isEqualTo(100);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidProfiles")
    void aProfileBreakingARuleIsRejectedNamingTheParameter(String parameter, Supplier<AcademyProfile> profile) {
        assertThatThrownBy(profile::get)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(parameter);
    }
}

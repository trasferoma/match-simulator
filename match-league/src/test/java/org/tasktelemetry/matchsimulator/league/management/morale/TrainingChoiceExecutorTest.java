package org.tasktelemetry.matchsimulator.league.management.morale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;

class TrainingChoiceExecutorTest {

    private static final String USER = "a1";
    private static final String OTHER = "b1";

    private final TrainingProfile profile = TrainingProfile.defaults();
    private final TrainingChoiceExecutor executor = TrainingChoiceExecutor.standard();

    static Stream<Arguments> choicesWithStartAndExpectedMorale() {
        return Stream.of(
                Arguments.of(TrainingChoice.REST, 500, 520),
                Arguments.of(TrainingChoice.REST, 990, 1000),
                Arguments.of(TrainingChoice.REST, 10, 30),
                Arguments.of(TrainingChoice.EXTRA_TRAINING, 500, 470),
                Arguments.of(TrainingChoice.EXTRA_TRAINING, 990, 960),
                Arguments.of(TrainingChoice.EXTRA_TRAINING, 10, 0));
    }

    @ParameterizedTest
    @MethodSource("choicesWithStartAndExpectedMorale")
    void aChoiceShiftsOnlyTheUserMoraleWithinTheScaleAndStartsThePause(TrainingChoice choice, int startTenths,
            int expectedTenths) {
        Season season = seasonWithUserMorale(startTenths);
        TeamMorale otherBefore = season.morale().moraleOf(OTHER);
        ManagementApproval approvalBefore = season.managementApproval();

        executor.choose(season, choice);

        TeamMorale user = season.morale().moraleOf(USER);
        assertThat(user.valueTenths()).isEqualTo(expectedTenths);
        assertThat(user.winningStreak()).isEqualTo(2);
        assertThat(season.morale().moraleOf(OTHER)).isEqualTo(otherBefore);
        assertThat(season.managementApproval()).isEqualTo(approvalBefore);
        assertThat(season.training()).isEqualTo(TrainingStatus.free().choosing(choice, profile));
    }

    @ParameterizedTest
    @MethodSource("seasonsWithoutAvailableChoice")
    void aChoiceIsRejectedWhenNotAvailableAndNothingChanges(Season season) {
        LeagueMorale moraleBefore = season.morale();
        TrainingStatus trainingBefore = season.training();

        assertThatThrownBy(() -> executor.choose(season, TrainingChoice.REST))
                .isInstanceOf(IllegalStateException.class);

        assertThat(season.morale()).isEqualTo(moraleBefore);
        assertThat(season.training()).isEqualTo(trainingBefore);
    }

    static Stream<Arguments> seasonsWithoutAvailableChoice() {
        TrainingProfile profile = TrainingProfile.defaults();
        TrainingStatus chosen = TrainingStatus.free().choosing(TrainingChoice.REST, profile);
        Season choosing = seasonWithUserMorale(500);
        choosing.recordTraining(chosen);
        Season pausing = seasonWithUserMorale(500);
        pausing.recordTraining(chosen.afterUserMatch());
        return Stream.of(
                Arguments.of(choosing),
                Arguments.of(pausing),
                Arguments.of(finishedSeason()),
                Arguments.of(new Season(league())));
    }

    private static Season seasonWithUserMorale(int valueTenths) {
        Season season = new Season(league().withUserTeam(USER));
        TeamMorale userMorale = new TeamMorale(valueTenths, 2, 0);
        season.recordMorale(season.morale().with(USER, userMorale));
        return season;
    }

    private static Season finishedSeason() {
        League league = league().withUserTeam(USER);
        Season season = new Season(league);
        int roundCount = league.groups().get(0).calendar().roundCount();
        for (int round = 1; round <= roundCount; round++) {
            season.closeRound(resultsOfRound(league, round));
        }
        return season;
    }

    private static League league() {
        LeagueGroup first = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        LeagueGroup second = TestSquads.groupOfFour("B", 1, "b1", "b2", "b3", "b4");
        return new League(7L, List.of(first, second), null);
    }

    private static List<MatchResult> resultsOfRound(League league, int round) {
        return league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .map(fixture -> resultOf(round, fixture))
                .toList();
    }

    private static MatchResult resultOf(int round, Fixture fixture) {
        return new MatchResult(round, fixture.home(), fixture.away(), 1, 0);
    }
}

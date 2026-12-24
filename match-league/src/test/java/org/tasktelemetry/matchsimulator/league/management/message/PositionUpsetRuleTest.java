package org.tasktelemetry.matchsimulator.league.management.message;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.league.management.ApprovalBand;
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile;
import org.tasktelemetry.matchsimulator.league.management.ManagementSeasons;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;

class PositionUpsetRuleTest {

    private static final int MEDIUM_APPROVAL_TENTHS = 500;
    private static final int GAP_BETWEEN_FIRST_AND_LAST = 3;
    private static final int ROUNDS_BEFORE_THE_ROUND_OF_THE_GAP = 2;
    private static final int ROUND_OF_THE_GAP = ROUNDS_BEFORE_THE_ROUND_OF_THE_GAP + 1;

    @ParameterizedTest
    @CsvSource({
        "Delta, 1, 1, 3, 2, UNBEATEN_BY_HIGHER_AT_MEDIUM_APPROVAL",
        "Delta, 1, 0, 3, 2, UNBEATEN_BY_HIGHER_AT_MEDIUM_APPROVAL",
        "Delta, 5, 0, 3, 2, UNBEATEN_BY_HIGHER_AT_MEDIUM_APPROVAL",
        "Alpha, 0, 5, 3, 2, LOST_TO_LOWER_AT_MEDIUM_APPROVAL",
        "Delta, 0, 1, 3, 2,",
        "Delta, 1, 1, 4, 2,",
        "Delta, 1, 1, 3, 3,",
        "Alpha, 0, 1, 3, 2, LOST_TO_LOWER_AT_MEDIUM_APPROVAL",
        "Alpha, 0, 1, 4, 2,",
        "Alpha, 0, 1, 3, 3,",
        "Alpha, 1, 1, 3, 2,",
        "Alpha, 1, 0, 3, 2,"
    })
    void theMessageComesFromTheResultAndTheDistanceInTheTableBeforeTheMatch(String userTeam, int userGoals,
            int opponentGoals, int minGap, int minRounds, ManagementMessageReason expected) {
        PositionUpsetRule rule = ruleOf(minGap, minRounds);
        Season season = roundOf(userTeam, userGoals, opponentGoals, MEDIUM_APPROVAL_TENTHS);

        Optional<ManagementMessage> message = rule.ofLastClosedRound(season, userTeam);

        Optional<ManagementMessageReason> reason = message.map(ManagementMessage::reason);
        Optional<ManagementMessageReason> expectedReason = Optional.ofNullable(expected);
        assertThat(reason).isEqualTo(expectedReason);
    }

    @ParameterizedTest
    @CsvSource({
        "Delta, 1, 1, 300, UNBEATEN_BY_HIGHER_AT_LOW_APPROVAL",
        "Delta, 1, 1, 500, UNBEATEN_BY_HIGHER_AT_MEDIUM_APPROVAL",
        "Delta, 1, 1, 700, UNBEATEN_BY_HIGHER_AT_HIGH_APPROVAL",
        "Alpha, 0, 1, 300, LOST_TO_LOWER_AT_LOW_APPROVAL",
        "Alpha, 0, 1, 500, LOST_TO_LOWER_AT_MEDIUM_APPROVAL",
        "Alpha, 0, 1, 700, LOST_TO_LOWER_AT_HIGH_APPROVAL"
    })
    void theReasonOfTheFamilyFollowsTheLevelOfTheApprovalBeforeTheClosing(String userTeam, int userGoals,
            int opponentGoals, int approvalBeforeTenths, ManagementMessageReason expected) {
        PositionUpsetRule rule = ruleOf(GAP_BETWEEN_FIRST_AND_LAST, ROUNDS_BEFORE_THE_ROUND_OF_THE_GAP);
        Season season = roundOf(userTeam, userGoals, opponentGoals, approvalBeforeTenths);

        Optional<ManagementMessage> message = rule.ofLastClosedRound(season, userTeam);

        assertThat(message).map(ManagementMessage::reason).contains(expected);
    }

    @ParameterizedTest
    @CsvSource({
        "Delta, 2, 0, Alpha",
        "Delta, 1, 1, Alpha",
        "Alpha, 0, 2, Delta"
    })
    void theArgumentsAreTheOpponentAndTheScoreFromTheUserPointOfView(String userTeam, int userGoals,
            int opponentGoals, String opponent) {
        PositionUpsetRule rule = ruleOf(GAP_BETWEEN_FIRST_AND_LAST, ROUNDS_BEFORE_THE_ROUND_OF_THE_GAP);
        Season season = roundOf(userTeam, userGoals, opponentGoals, MEDIUM_APPROVAL_TENTHS);

        Optional<ManagementMessage> message = rule.ofLastClosedRound(season, userTeam);

        String userGoalsText = String.valueOf(userGoals);
        String opponentGoalsText = String.valueOf(opponentGoals);
        List<String> expected = List.of(opponent, userGoalsText, opponentGoalsText);
        assertThat(message).map(ManagementMessage::arguments).contains(expected);
    }

    @ParameterizedTest
    @CsvSource({
        "0, 1, 2, true",
        "0, 1, 3, false",
        "1, 1, 2, false"
    })
    void onlyADefeatWithEnoughRoundsCountsAsLostToAFarHigherTeam(int userGoals, int opponentGoals, int minRounds,
            boolean expected) {
        PositionUpsetRule rule = ruleOf(GAP_BETWEEN_FIRST_AND_LAST, minRounds);
        Season season = roundOf("Delta", userGoals, opponentGoals, MEDIUM_APPROVAL_TENTHS);

        boolean lostToFarHigher = rule.lostLastRoundToFarHigher(season, "Delta");

        assertThat(lostToFarHigher).isEqualTo(expected);
    }

    private static PositionUpsetRule ruleOf(int minGap, int minRounds) {
        ManagementProfile profile = ManagementProfile.defaults();
        ClosingSwingProfile closingSwing = new ClosingSwingProfile(50, ApprovalBand.LUKEWARM,
                ApprovalBand.SATISFIED);
        PositionUpsetProfile positionUpset = new PositionUpsetProfile(minGap, minRounds);
        ManagementMessageProfile messageProfile = new ManagementMessageProfile(0.5, 1.0, 2.0, 3, 2, closingSwing,
                positionUpset);
        ApprovalLevelClassifier classifier = new ApprovalLevelClassifier(profile, closingSwing);
        StandingsCalculator standingsCalculator = new StandingsCalculator();
        return new PositionUpsetRule(standingsCalculator, classifier, messageProfile);
    }

    private static Season roundOf(String userTeam, int userGoals, int opponentGoals, int approvalBeforeTenths) {
        League league = ManagementSeasons.singleSeriesLeague(userTeam);
        Season season = ManagementMessageSeasons.afterRoundOfUserResult(league, ROUND_OF_THE_GAP, userGoals,
                opponentGoals);
        return ManagementMessageSeasons.withApprovalBeforeTheClosing(season, approvalBeforeTenths, List.of());
    }
}

package org.tasktelemetry.matchsimulator.league.management.message;

import static org.assertj.core.api.Assertions.assertThat;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.ALPHA;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.BRAVO;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.CHARLIE;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.DELTA;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.tasktelemetry.matchsimulator.league.management.ApprovalBand;
import org.tasktelemetry.matchsimulator.league.management.ApprovalChange;
import org.tasktelemetry.matchsimulator.league.management.ApprovalReason;
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile;
import org.tasktelemetry.matchsimulator.league.management.ManagementSeasons;
import org.tasktelemetry.matchsimulator.league.model.CupDecision;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;

class ApprovalSwingRuleTest {

    private static final int MIN_TENTHS = 50;
    private static final int MEDIUM_APPROVAL_TENTHS = 500;
    private static final int ROUNDS_OF_THE_FIRST_CUP_TURN = 2;
    private static final int CLOSED_ROUNDS = 3;
    private static final String USER_AT_HOME_ROW = ALPHA + ", 3, 1, " + DELTA;
    private static final String USER_AWAY_ROW = DELTA + ", 0, 2, " + ALPHA;

    private static final Set<ApprovalReason> REASONS_OF_THE_RESULT = EnumSet.of(ApprovalReason.MATCH_WON,
            ApprovalReason.MATCH_DRAWN, ApprovalReason.MATCH_LOST, ApprovalReason.CUP_TIE_WON,
            ApprovalReason.CUP_TIE_LOST, ApprovalReason.WIDE_WIN, ApprovalReason.HEAVY_LOSS,
            ApprovalReason.WIN_AGAINST_HIGHER_RANKED_OPPONENT, ApprovalReason.LOSS_AGAINST_LOWER_RANKED_OPPONENT,
            ApprovalReason.WIN_STREAK, ApprovalReason.LOSS_STREAK, ApprovalReason.STANDINGS_BELOW_TARGET,
            ApprovalReason.STANDINGS_ON_TARGET);

    private final ClosingSwingProfile closingSwing = new ClosingSwingProfile(MIN_TENTHS, ApprovalBand.LUKEWARM,
            ApprovalBand.SATISFIED);
    private final ApprovalSwingRule rule = ruleOf(closingSwing);

    @ParameterizedTest
    @CsvSource({
        "-51, DROP_AT_MEDIUM_APPROVAL",
        "-50, DROP_AT_MEDIUM_APPROVAL",
        "-49,",
        "49,",
        "50, RISE_AT_MEDIUM_APPROVAL",
        "51, RISE_AT_MEDIUM_APPROVAL"
    })
    void aRoundTotalGivesAMessageFromTheThresholdIncluded(int totalTenths, ManagementMessageReason expected) {
        ApprovalChange change = changeOfTheResult(totalTenths);
        Season season = roundOf(ALPHA, 1, 0, MEDIUM_APPROVAL_TENTHS, List.of(change));

        Optional<ManagementMessage> message = rule.ofLastClosedRound(season, ALPHA);

        Optional<ManagementMessageReason> expectedReason = Optional.ofNullable(expected);
        assertThat(reasonOf(message)).isEqualTo(expectedReason);
    }

    @ParameterizedTest
    @CsvSource({
        "-51, DROP_AT_MEDIUM_APPROVAL",
        "-50, DROP_AT_MEDIUM_APPROVAL",
        "-49,",
        "49,",
        "50, RISE_AT_MEDIUM_APPROVAL",
        "51, RISE_AT_MEDIUM_APPROVAL"
    })
    void aCupTurnTotalGivesAMessageFromTheThresholdIncluded(int totalTenths, ManagementMessageReason expected) {
        ApprovalChange change = changeOfTheResult(totalTenths);
        CupTurnResult semifinals = ManagementSeasons.semifinals(ALPHA, BRAVO);
        Season season = cupTurnOf(ALPHA, semifinals, MEDIUM_APPROVAL_TENTHS, List.of(change));

        Optional<ManagementMessage> message = rule.ofLastClosedCupTurn(season, ALPHA);

        Optional<ManagementMessageReason> expectedReason = Optional.ofNullable(expected);
        assertThat(reasonOf(message)).isEqualTo(expectedReason);
    }

    @ParameterizedTest
    @EnumSource(ApprovalReason.class)
    void onlyTheConsequencesOfTheResultCountInTheTotal(ApprovalReason reason) {
        ApprovalChange change = new ApprovalChange(reason, 100, List.of());
        Season season = roundOf(ALPHA, 1, 0, MEDIUM_APPROVAL_TENTHS, List.of(change));

        Optional<ManagementMessage> message = rule.ofLastClosedRound(season, ALPHA);

        boolean countsInTheTotal = REASONS_OF_THE_RESULT.contains(reason);
        assertThat(message.isPresent()).isEqualTo(countsInTheTotal);
    }

    @Test
    void oppositeChangesOfTheResultCompensateEachOther() {
        ApprovalChange won = new ApprovalChange(ApprovalReason.MATCH_WON, 52, List.of());
        ApprovalChange heavyLoss = new ApprovalChange(ApprovalReason.HEAVY_LOSS, -20, List.of());
        Season season = roundOf(ALPHA, 1, 0, MEDIUM_APPROVAL_TENTHS, List.of(won, heavyLoss));

        Optional<ManagementMessage> message = rule.ofLastClosedRound(season, ALPHA);

        assertThat(message).isEmpty();
    }

    @Test
    void changesOutsideTheResultDoNotMoveTheTotalEvenWhenTheyChangeTheApproval() {
        ApprovalChange won = new ApprovalChange(ApprovalReason.MATCH_WON, 52, List.of());
        ApprovalChange negativeFinances = new ApprovalChange(ApprovalReason.FINANCES_NEGATIVE, -80, List.of());
        Season season = roundOf(ALPHA, 1, 0, MEDIUM_APPROVAL_TENTHS, List.of(won, negativeFinances));

        Optional<ManagementMessage> message = rule.ofLastClosedRound(season, ALPHA);

        assertThat(reasonOf(message)).contains(ManagementMessageReason.RISE_AT_MEDIUM_APPROVAL);
    }

    @ParameterizedTest
    @CsvSource({
        "300, 60, RISE_AT_LOW_APPROVAL",
        "500, 60, RISE_AT_MEDIUM_APPROVAL",
        "700, 60, RISE_AT_HIGH_APPROVAL",
        "300, -60, DROP_AT_LOW_APPROVAL",
        "500, -60, DROP_AT_MEDIUM_APPROVAL",
        "700, -60, DROP_AT_HIGH_APPROVAL"
    })
    void theReasonFollowsTheSignOfTheTotalAndTheLevelOfTheApprovalBeforeTheClosing(int approvalBeforeTenths,
            int totalTenths, ManagementMessageReason expected) {
        ApprovalChange change = changeOfTheResult(totalTenths);
        Season season = roundOf(ALPHA, 1, 0, approvalBeforeTenths, List.of(change));

        Optional<ManagementMessage> message = rule.ofLastClosedRound(season, ALPHA);

        assertThat(reasonOf(message)).contains(expected);
    }

    @ParameterizedTest
    @CsvSource({USER_AT_HOME_ROW, USER_AWAY_ROW})
    void theArgumentsOfARoundAreTheOpponentAndTheScoreFromTheUserPointOfView(String userTeam, int userGoals,
            int opponentGoals, String opponent) {
        ApprovalChange change = changeOfTheResult(60);
        Season season = roundOf(userTeam, userGoals, opponentGoals, MEDIUM_APPROVAL_TENTHS, List.of(change));

        Optional<ManagementMessage> message = rule.ofLastClosedRound(season, userTeam);

        String userGoalsText = String.valueOf(userGoals);
        String opponentGoalsText = String.valueOf(opponentGoals);
        List<String> expected = List.of(opponent, userGoalsText, opponentGoalsText);
        assertThat(message).map(ManagementMessage::arguments).contains(expected);
    }

    @ParameterizedTest
    @MethodSource("cupTiesOfTheUser")
    void theArgumentsOfACupTurnAreTheOpponentAndTheScoreOfTheTimePlayedWithoutTheShootout(String userTeam,
            CupTie tieOfTheUser, List<String> expectedArguments) {
        ApprovalChange change = changeOfTheResult(60);
        CupTurnResult semifinals = semifinalsWith(tieOfTheUser);
        Season season = cupTurnOf(userTeam, semifinals, MEDIUM_APPROVAL_TENTHS, List.of(change));

        Optional<ManagementMessage> message = rule.ofLastClosedCupTurn(season, userTeam);

        assertThat(message).map(ManagementMessage::arguments).contains(expectedArguments);
    }

    @Test
    void withoutAClosedRoundOrCupTurnOrWithoutTheUserInTheLastCupTurnThereIsNoMessage() {
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        Season notStarted = new Season(league);
        CupTurnResult turnOfOthers = ManagementSeasons.semifinalsWithByes(BRAVO, List.of(ALPHA, DELTA));
        ApprovalChange staleChange = changeOfTheResult(100);
        Season withoutTheUser = cupTurnOf(ALPHA, turnOfOthers, MEDIUM_APPROVAL_TENTHS, List.of(staleChange));

        Optional<ManagementMessage> round = rule.ofLastClosedRound(notStarted, ALPHA);
        Optional<ManagementMessage> cupTurn = rule.ofLastClosedCupTurn(notStarted, ALPHA);
        Optional<ManagementMessage> cupTurnOfOthers = rule.ofLastClosedCupTurn(withoutTheUser, ALPHA);

        assertThat(round).isEmpty();
        assertThat(cupTurn).isEmpty();
        assertThat(cupTurnOfOthers).isEmpty();
    }

    private static Stream<Arguments> cupTiesOfTheUser() {
        CupTie decidedByPenalties = new CupTie(ALPHA, DELTA, 1, 1, 4, 3, ALPHA, CupDecision.PENALTIES);
        CupTie wonAwayByTheOpponent = new CupTie(ALPHA, DELTA, 2, 0, 0, 0, ALPHA, CupDecision.FULL_TIME);
        return Stream.of(
                Arguments.of(ALPHA, decidedByPenalties, List.of(DELTA, "1", "1")),
                Arguments.of(DELTA, wonAwayByTheOpponent, List.of(ALPHA, "0", "2")));
    }

    private static ApprovalSwingRule ruleOf(ClosingSwingProfile closingSwing) {
        ManagementProfile profile = ManagementProfile.defaults();
        PositionUpsetProfile positionUpset = PositionUpsetProfile.defaults();
        ManagementMessageProfile messageProfile = new ManagementMessageProfile(0.5, 1.0, 2.0, 3, 2, closingSwing,
                positionUpset);
        ApprovalLevelClassifier classifier = new ApprovalLevelClassifier(profile, closingSwing);
        return new ApprovalSwingRule(classifier, messageProfile);
    }

    private static ApprovalChange changeOfTheResult(int totalTenths) {
        ApprovalReason reason = totalTenths > 0 ? ApprovalReason.MATCH_WON : ApprovalReason.MATCH_LOST;
        return new ApprovalChange(reason, totalTenths, List.of());
    }

    private static Optional<ManagementMessageReason> reasonOf(Optional<ManagementMessage> message) {
        return message.map(ManagementMessage::reason);
    }

    private static Season roundOf(String userTeam, int userGoals, int opponentGoals, int approvalBeforeTenths,
            List<ApprovalChange> changes) {
        League league = ManagementSeasons.singleSeriesLeague(userTeam);
        Season season = ManagementMessageSeasons.afterRoundOfUserResult(league, CLOSED_ROUNDS, userGoals,
                opponentGoals);
        return ManagementMessageSeasons.withApprovalBeforeTheClosing(season, approvalBeforeTenths, changes);
    }

    private static Season cupTurnOf(String userTeam, CupTurnResult turn, int approvalBeforeTenths,
            List<ApprovalChange> changes) {
        League league = ManagementSeasons.singleSeriesLeague(userTeam);
        Season season = ManagementMessageSeasons.afterCupTurnsWithClosingChanges(league,
                ROUNDS_OF_THE_FIRST_CUP_TURN, List.of(turn), changes);
        return ManagementMessageSeasons.withApprovalBeforeTheClosing(season, approvalBeforeTenths, changes);
    }

    private static CupTurnResult semifinalsWith(CupTie alphaDelta) {
        CupTie bravoCharlie = new CupTie(BRAVO, CHARLIE, 1, 0, 0, 0, BRAVO, CupDecision.FULL_TIME);
        return new CupTurnResult(1, List.of(alphaDelta, bravoCharlie), List.of());
    }
}

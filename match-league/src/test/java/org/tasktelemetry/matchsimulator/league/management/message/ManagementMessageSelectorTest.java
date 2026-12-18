package org.tasktelemetry.matchsimulator.league.management.message;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.ALPHA;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.BRAVO;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.DELTA;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.ROUNDS_OF_THE_SEASON;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.tasktelemetry.matchsimulator.league.management.ApprovalChange;
import org.tasktelemetry.matchsimulator.league.management.ApprovalReason;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile;
import org.tasktelemetry.matchsimulator.league.management.ManagementSeasons;
import org.tasktelemetry.matchsimulator.league.management.MilestoneProfile;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;

class ManagementMessageSelectorTest {

    private static final double SURPRISE = 0.5;
    private static final double LEAGUE_FACTOR = 1.0;
    private static final double CUP_FACTOR = 2.0;
    private static final int LEADER_MIN_GAP = 3;
    private static final int LEADER_MIN_ROUNDS = 2;

    private static final ManagementProfile PROFILE = ManagementProfile.defaults();
    private static final MilestoneProfile MILESTONES = PROFILE.milestones();
    private static final int LEAGUE_WEIGHT = PROFILE.matchImpact().leagueWeightTenths();
    private static final int CUP_WEIGHT = PROFILE.matchImpact().cupWeightTenths();
    private static final int LEAGUE_SURPRISE_THRESHOLD = (int) (LEAGUE_WEIGHT * SURPRISE);
    private static final int CUP_SURPRISE_THRESHOLD = (int) (CUP_WEIGHT * SURPRISE);

    private static final List<String> LEAGUE_MATCH_ARGUMENTS = List.of(BRAVO, "2", "0");
    private static final List<String> CUP_TIE_ARGUMENTS = List.of(DELTA);
    private static final List<String> SERIES_ARGUMENTS = List.of("B");
    private static final int ROUNDS_OF_THE_FIRST_CUP_TURN = 2;
    private static final int ROUNDS_BEFORE_THE_LEADER_MATCH = 5;

    private final ManagementMessageSelector selector = selectorOf(PROFILE);

    @ParameterizedTest
    @CsvSource({
        "MATCH_WON, 1, LEAGUE_UPSET_WIN",
        "MATCH_LOST, -1, LEAGUE_UPSET_LOSS"
    })
    void aLeagueMatchPeakGivesAMessageFromTheSurpriseThresholdIncluded(ApprovalReason peak, int sign,
            ManagementMessageReason expectedReason) {
        ApprovalChange belowPeak = leagueMatchPeak(peak, sign * (LEAGUE_SURPRISE_THRESHOLD - 1));
        ApprovalChange atThresholdPeak = leagueMatchPeak(peak, sign * LEAGUE_SURPRISE_THRESHOLD);
        ApprovalChange abovePeak = leagueMatchPeak(peak, sign * (LEAGUE_SURPRISE_THRESHOLD + 1));

        Optional<ManagementMessage> below = afterLeagueRound(belowPeak);
        Optional<ManagementMessage> atThreshold = afterLeagueRound(atThresholdPeak);
        Optional<ManagementMessage> above = afterLeagueRound(abovePeak);

        ManagementMessage expected = new ManagementMessage(expectedReason, LEAGUE_MATCH_ARGUMENTS);
        assertThat(below).isEmpty();
        assertThat(atThreshold).contains(expected);
        assertThat(above).contains(expected);
    }

    @ParameterizedTest
    @CsvSource({
        "CUP_TIE_WON, 1, CUP_UPSET_WIN",
        "CUP_TIE_LOST, -1, CUP_UPSET_LOSS"
    })
    void aCupTiePeakGivesAMessageFromTheSurpriseThresholdIncluded(ApprovalReason peak, int sign,
            ManagementMessageReason expectedReason) {
        ApprovalChange belowPeak = cupTiePeak(peak, sign * (CUP_SURPRISE_THRESHOLD - 1));
        ApprovalChange atThresholdPeak = cupTiePeak(peak, sign * CUP_SURPRISE_THRESHOLD);
        ApprovalChange abovePeak = cupTiePeak(peak, sign * (CUP_SURPRISE_THRESHOLD + 1));

        Optional<ManagementMessage> below = afterSemifinals(belowPeak);
        Optional<ManagementMessage> atThreshold = afterSemifinals(atThresholdPeak);
        Optional<ManagementMessage> above = afterSemifinals(abovePeak);

        ManagementMessage expected = new ManagementMessage(expectedReason, CUP_TIE_ARGUMENTS);
        assertThat(below).isEmpty();
        assertThat(atThreshold).contains(expected);
        assertThat(above).contains(expected);
    }

    @ParameterizedTest
    @MethodSource("leagueMilestones")
    void aLeagueMilestonePeakGivesAMessageFromTheLeagueFactorIncluded(ApprovalReason peak, int baseTenths,
            ManagementMessageReason expectedReason) {
        int atFactor = (int) (baseTenths * LEAGUE_FACTOR);
        int belowFactor = atFactor - Integer.signum(atFactor);

        ApprovalChange belowPeak = milestonePeak(peak, belowFactor);
        ApprovalChange atFactorPeak = milestonePeak(peak, atFactor);

        Optional<ManagementMessage> below = afterLeagueRound(belowPeak);
        Optional<ManagementMessage> atFactorMessage = afterLeagueRound(atFactorPeak);

        ManagementMessage expected = new ManagementMessage(expectedReason, SERIES_ARGUMENTS);
        assertThat(below).isEmpty();
        assertThat(atFactorMessage).contains(expected);
    }

    @ParameterizedTest
    @MethodSource("cupMilestones")
    void aCupMilestonePeakGivesAMessageFromTheCupFactorIncluded(ApprovalReason peak, int baseTenths,
            ManagementMessageReason expectedReason) {
        int atFactor = (int) (baseTenths * CUP_FACTOR);

        Optional<ManagementMessage> below = afterCupMilestone(peak, atFactor - 1);
        Optional<ManagementMessage> atFactorMessage = afterCupMilestone(peak, atFactor);

        ManagementMessage expected = new ManagementMessage(expectedReason, List.of());
        assertThat(below).isEmpty();
        assertThat(atFactorMessage).contains(expected);
    }

    @Test
    void aFactorBetweenTheLeagueAndTheCupThresholdGivesAMessageForTheLeagueOnly() {
        int promotionBetween = MILESTONES.promotionTenths() * 3 / 2;
        int cupWonBetween = MILESTONES.cupWonTenths() * 3 / 2;

        ApprovalChange promotionPeak = milestonePeak(ApprovalReason.PROMOTION, promotionBetween);

        Optional<ManagementMessage> league = afterLeagueRound(promotionPeak);
        Optional<ManagementMessage> cup = afterCupMilestone(ApprovalReason.CUP_WON, cupWonBetween);

        assertThat(league).map(ManagementMessage::reason).contains(ManagementMessageReason.PROMOTION);
        assertThat(cup).isEmpty();
    }

    @Test
    void aMilestoneWithABaseOfZeroNeverGivesAMessage() {
        MilestoneProfile withoutCupBonuses = new MilestoneProfile(0, 0, MILESTONES.promotionTenths(),
                MILESTONES.relegationTenths(), MILESTONES.cupTargetAboveTenths(), MILESTONES.cupTargetOnTenths(),
                MILESTONES.cupTargetBelowTenths(), MILESTONES.cupTargetMinReachProbability(),
                MILESTONES.surprise());
        ManagementMessageSelector selectorWithoutBonuses = selectorOf(profileWith(withoutCupBonuses));
        ApprovalChange cupWonPeak = milestonePeak(ApprovalReason.CUP_WON, CUP_WEIGHT);
        ApprovalChange finalReachedPeak = milestonePeak(ApprovalReason.CUP_FINAL_REACHED, CUP_WEIGHT);
        Season finalWon = cupFinalWon(List.of(cupWonPeak));
        Season finalReached = cupSemifinalsWon(List.of(finalReachedPeak));

        Optional<ManagementMessage> afterTheFinal = selectorWithoutBonuses.afterCupTurn(finalWon);
        Optional<ManagementMessage> afterTheSemifinals = selectorWithoutBonuses.afterCupTurn(finalReached);

        assertThat(afterTheFinal).isEmpty();
        assertThat(afterTheSemifinals).isEmpty();
    }

    @ParameterizedTest
    @MethodSource("leagueMilestonesAgainstAnUpset")
    void aLeagueMilestoneComesBeforeAnUpsetOfTheSameClosingAndTheMoodFollowsTheReason(ApprovalReason milestone,
            int milestoneTenths, ApprovalReason upset, int upsetTenths, ManagementMessageReason expectedReason,
            ManagementMessageMood expectedMood) {
        ApprovalChange milestonePeak = milestonePeak(milestone, milestoneTenths);
        ApprovalChange upsetPeak = leagueMatchPeak(upset, upsetTenths);

        Optional<ManagementMessage> message = afterLeagueRound(upsetPeak, milestonePeak);

        assertThat(message).map(ManagementMessage::reason).contains(expectedReason);
        assertThat(message).map(ManagementMessage::mood).contains(expectedMood);
    }

    @Test
    void theLeaderBeatenComesBeforeAnUpsetWinOfTheSameClosing() {
        League league = ManagementSeasons.singleSeriesLeague(DELTA);
        Season leaderBeaten = ManagementMessageSeasons.afterRoundOfUserResult(league,
                ROUNDS_BEFORE_THE_LEADER_MATCH + 1, 1, 0);
        ApprovalChange upsetWin = leagueMatchPeak(ApprovalReason.MATCH_WON, LEAGUE_WEIGHT);
        Season season = ManagementMessageSeasons.withClosingChanges(leaderBeaten, List.of(upsetWin));

        Optional<ManagementMessage> message = selector.afterRound(season);

        ManagementMessage expected = new ManagementMessage(ManagementMessageReason.LEADER_BEATEN,
                List.of(ALPHA, "1", "0"));
        assertThat(message).contains(expected);
    }

    @ParameterizedTest
    @MethodSource("cupMilestones")
    void aCupMilestoneComesBeforeACupUpsetOfTheSameClosing(ApprovalReason milestone, int baseTenths,
            ManagementMessageReason expectedReason) {
        ApprovalChange upsetWin = cupTiePeak(ApprovalReason.CUP_TIE_WON, CUP_WEIGHT);
        ApprovalChange milestonePeak = milestonePeak(milestone, baseTenths * 3);
        Season season = cupSeasonOf(milestone, List.of(upsetWin, milestonePeak));

        Optional<ManagementMessage> message = selector.afterCupTurn(season);

        assertThat(message).map(ManagementMessage::reason).contains(expectedReason);
    }

    @Test
    void withoutAClosedRoundOrCupTurnThereIsNoMessage() {
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        Season notStarted = new Season(league);

        Optional<ManagementMessage> afterRound = selector.afterRound(notStarted);
        Optional<ManagementMessage> afterCupTurn = selector.afterCupTurn(notStarted);

        assertThat(afterRound).isEmpty();
        assertThat(afterCupTurn).isEmpty();
    }

    @Test
    void aCupTurnWithoutTheUserGivesNoMessageEvenIfTheLastClosingHadPeaks() {
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        CupTurnResult turnOfOthers = ManagementSeasons.semifinalsWithByes(BRAVO, List.of(ALPHA, DELTA));
        ApprovalChange stalePeak = cupTiePeak(ApprovalReason.CUP_TIE_WON, CUP_WEIGHT);
        Season season = ManagementMessageSeasons.afterCupTurnsWithClosingChanges(league,
                ROUNDS_OF_THE_FIRST_CUP_TURN, List.of(turnOfOthers), List.of(stalePeak));

        Optional<ManagementMessage> message = selector.afterCupTurn(season);

        assertThat(message).isEmpty();
    }

    @Test
    void aLostCupFinalGivesNoMessage() {
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        CupTurnResult semifinals = ManagementSeasons.semifinals(ALPHA, BRAVO);
        CupTurnResult lostFinal = ManagementSeasons.cupFinal(ALPHA, BRAVO, BRAVO);
        ApprovalChange belowTarget = new ApprovalChange(ApprovalReason.CUP_TARGET_BELOW, -30, List.of());
        Season season = ManagementMessageSeasons.afterCupTurnsWithClosingChanges(league, ROUNDS_OF_THE_SEASON,
                List.of(semifinals, lostFinal), List.of(belowTarget));

        Optional<ManagementMessage> message = selector.afterCupTurn(season);

        assertThat(message).isEmpty();
    }

    @Test
    void drawsAndPeaksOfOtherReasonsGiveNoMessage() {
        List<ApprovalChange> otherPeaks = List.of(
                new ApprovalChange(ApprovalReason.MATCH_DRAWN, 10, LEAGUE_MATCH_ARGUMENTS),
                new ApprovalChange(ApprovalReason.WIN_STREAK, 90, List.of("4")),
                new ApprovalChange(ApprovalReason.STANDINGS_ON_TARGET, 90, List.of("1", "2")),
                new ApprovalChange(ApprovalReason.SCORERS_WINNER, 90, List.of()),
                new ApprovalChange(ApprovalReason.CUP_TARGET_ABOVE, 90, List.of()));
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        Season round = ManagementMessageSeasons.afterRoundWithClosingChanges(league, 3, otherPeaks);
        CupTurnResult semifinals = ManagementSeasons.semifinals(ALPHA, BRAVO);
        Season cupTurn = ManagementMessageSeasons.afterCupTurnsWithClosingChanges(league,
                ROUNDS_OF_THE_FIRST_CUP_TURN, List.of(semifinals), otherPeaks);

        Optional<ManagementMessage> afterRound = selector.afterRound(round);
        Optional<ManagementMessage> afterCupTurn = selector.afterCupTurn(cupTurn);

        assertThat(afterRound).isEmpty();
        assertThat(afterCupTurn).isEmpty();
    }

    @Test
    void aLeagueWithoutAUserTeamIsRejectedAndANullSeasonToo() {
        League league = ManagementSeasons.singleSeriesLeagueWithoutUser();
        Season withoutUser = ManagementSeasons.afterRounds(league, 1, ManagementMessageSeasons.TABLE_ALPHA_FIRST);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> selector.afterRound(withoutUser))
                .withMessageContaining("user team");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> selector.afterCupTurn(withoutUser))
                .withMessageContaining("user team");
        assertThatNullPointerException().isThrownBy(() -> selector.afterRound(null));
        assertThatNullPointerException().isThrownBy(() -> selector.afterCupTurn(null));
    }

    @Test
    void choosingTheMessageLeavesTheSeasonAndTheApprovalAsTheyWere() {
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        ApprovalChange upset = leagueMatchPeak(ApprovalReason.MATCH_WON, LEAGUE_WEIGHT);
        Season round = ManagementMessageSeasons.afterRoundWithClosingChanges(league, 3, List.of(upset));
        ApprovalChange cupUpset = cupTiePeak(ApprovalReason.CUP_TIE_WON, CUP_WEIGHT);
        CupTurnResult semifinals = ManagementSeasons.semifinals(ALPHA, BRAVO);
        Season cupTurn = ManagementMessageSeasons.afterCupTurnsWithClosingChanges(league,
                ROUNDS_OF_THE_FIRST_CUP_TURN, List.of(semifinals), List.of(cupUpset));
        ManagementApproval roundApprovalBefore = round.managementApproval();
        ManagementApproval cupApprovalBefore = cupTurn.managementApproval();

        selector.afterRound(round);
        selector.afterCupTurn(cupTurn);

        assertThat(round.managementApproval()).isEqualTo(roundApprovalBefore);
        assertThat(cupTurn.managementApproval()).isEqualTo(cupApprovalBefore);
        assertThat(round.closedRoundCount()).isEqualTo(3);
        assertThat(cupTurn.cup().closedTurns()).containsExactly(semifinals);
    }

    private static Stream<Arguments> leagueMilestones() {
        return Stream.of(
                Arguments.of(ApprovalReason.PROMOTION, MILESTONES.promotionTenths(),
                        ManagementMessageReason.PROMOTION),
                Arguments.of(ApprovalReason.RELEGATION, MILESTONES.relegationTenths(),
                        ManagementMessageReason.RELEGATION));
    }

    private static Stream<Arguments> cupMilestones() {
        return Stream.of(
                Arguments.of(ApprovalReason.CUP_WON, MILESTONES.cupWonTenths(), ManagementMessageReason.CUP_WON),
                Arguments.of(ApprovalReason.CUP_FINAL_REACHED, MILESTONES.cupFinalReachedTenths(),
                        ManagementMessageReason.CUP_FINAL_REACHED));
    }

    private static Stream<Arguments> leagueMilestonesAgainstAnUpset() {
        return Stream.of(
                Arguments.of(ApprovalReason.PROMOTION, MILESTONES.promotionTenths(), ApprovalReason.MATCH_WON,
                        LEAGUE_WEIGHT, ManagementMessageReason.PROMOTION, ManagementMessageMood.JOY),
                Arguments.of(ApprovalReason.RELEGATION, MILESTONES.relegationTenths(), ApprovalReason.MATCH_LOST,
                        -LEAGUE_WEIGHT, ManagementMessageReason.RELEGATION, ManagementMessageMood.DISAPPOINTMENT));
    }

    private static ManagementMessageSelector selectorOf(ManagementProfile profile) {
        ManagementMessageProfile messageProfile = new ManagementMessageProfile(SURPRISE, LEAGUE_FACTOR, CUP_FACTOR,
                LEADER_MIN_GAP, LEADER_MIN_ROUNDS);
        StandingsCalculator standingsCalculator = new StandingsCalculator();
        LeaderBeatenRule leaderRule = new LeaderBeatenRule(standingsCalculator, messageProfile);
        return new ManagementMessageSelector(profile, messageProfile, leaderRule);
    }

    private static ManagementProfile profileWith(MilestoneProfile milestones) {
        return new ManagementProfile(PROFILE.scale(), PROFILE.matchImpact(), PROFILE.standingsImpact(),
                PROFILE.streak(), milestones, PROFILE.leadersImpact(), PROFILE.financesImpact());
    }

    private static ApprovalChange leagueMatchPeak(ApprovalReason reason, int deltaTenths) {
        return new ApprovalChange(reason, deltaTenths, LEAGUE_MATCH_ARGUMENTS);
    }

    private static ApprovalChange cupTiePeak(ApprovalReason reason, int deltaTenths) {
        return new ApprovalChange(reason, deltaTenths, CUP_TIE_ARGUMENTS);
    }

    private static ApprovalChange milestonePeak(ApprovalReason reason, int deltaTenths) {
        boolean carriesTheSeries = reason == ApprovalReason.PROMOTION || reason == ApprovalReason.RELEGATION;
        List<String> arguments = carriesTheSeries ? SERIES_ARGUMENTS : List.of();
        return new ApprovalChange(reason, deltaTenths, arguments);
    }

    private Optional<ManagementMessage> afterLeagueRound(ApprovalChange... peaks) {
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        Season season = ManagementMessageSeasons.afterRoundWithClosingChanges(league, 3, List.of(peaks));
        return selector.afterRound(season);
    }

    private Optional<ManagementMessage> afterSemifinals(ApprovalChange... peaks) {
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        Season season = cupSemifinalsWon(league, List.of(peaks));
        return selector.afterCupTurn(season);
    }

    private Optional<ManagementMessage> afterCupMilestone(ApprovalReason milestone, int deltaTenths) {
        ApprovalChange peak = milestonePeak(milestone, deltaTenths);
        Season season = cupSeasonOf(milestone, List.of(peak));
        return selector.afterCupTurn(season);
    }

    private Season cupSeasonOf(ApprovalReason milestone, List<ApprovalChange> peaks) {
        return milestone == ApprovalReason.CUP_WON ? cupFinalWon(peaks) : cupSemifinalsWon(peaks);
    }

    private Season cupSemifinalsWon(List<ApprovalChange> peaks) {
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        return cupSemifinalsWon(league, peaks);
    }

    private Season cupSemifinalsWon(League league, List<ApprovalChange> peaks) {
        CupTurnResult semifinals = ManagementSeasons.semifinals(ALPHA, BRAVO);
        return ManagementMessageSeasons.afterCupTurnsWithClosingChanges(league, ROUNDS_OF_THE_FIRST_CUP_TURN,
                List.of(semifinals), peaks);
    }

    private Season cupFinalWon(List<ApprovalChange> peaks) {
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        CupTurnResult semifinals = ManagementSeasons.semifinals(ALPHA, BRAVO);
        CupTurnResult wonFinal = ManagementSeasons.cupFinal(ALPHA, BRAVO, ALPHA);
        return ManagementMessageSeasons.afterCupTurnsWithClosingChanges(league, ROUNDS_OF_THE_SEASON,
                List.of(semifinals, wonFinal), peaks);
    }
}

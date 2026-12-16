package org.tasktelemetry.matchsimulator.league.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.CupDecision;
import org.tasktelemetry.matchsimulator.league.model.CupSchedule;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.transition.MovementKind;
import org.tasktelemetry.matchsimulator.league.transition.MovementProfile;
import org.tasktelemetry.matchsimulator.league.transition.SeasonMovements;
import org.tasktelemetry.matchsimulator.league.transition.TeamMovement;

class MilestoneApprovalRuleTest {

    private static final SurpriseProfile SURPRISE = ManagementProfile.defaultSurprise();

    private static final String USER = "Alpha";
    private static final String OTHER = "Bravo";

    private final MilestoneProfile defaultMilestones = ManagementProfile.defaults().milestones();
    private final MilestoneApprovalRule rule = new MilestoneApprovalRule(defaultMilestones,
            CupObjectiveRule.standard(), calculatorOf(defaultMilestones));
    private final Cup threeTurnCup = Cup.scheduled(CupSchedule.spreadOver(8, 6));
    private final Cup twoTurnCup = Cup.scheduled(CupSchedule.spreadOver(4, 6));
    private final League league = ManagementSeasons.singleSeriesLeague(USER);
    private final League cupLeague = ManagementSeasons.oneSeriesOfTwoGroupsLeague(USER);

    @Test
    void winningTheSemifinalReachesTheFinal() {
        CupTurnResult semifinal = turnWon(2, USER);

        Optional<ApprovalChange> change = rule.ofCupTurn(cupLeague, threeTurnCup, semifinal, USER);

        assertThat(change).map(ApprovalChange::reason).contains(ApprovalReason.CUP_FINAL_REACHED);
        assertThat(deltaOf(change)).isBetween(25, 100);
    }

    @Test
    void winningTheFinalWinsTheCup() {
        CupTurnResult cupFinal = turnWon(3, USER);

        Optional<ApprovalChange> change = rule.ofCupTurn(cupLeague, threeTurnCup, cupFinal, USER);

        assertThat(change).map(ApprovalChange::reason).contains(ApprovalReason.CUP_WON);
        assertThat(deltaOf(change)).isBetween(40, 160);
    }

    @Test
    void losingTheFinalGivesNothing() {
        CupTurnResult cupFinal = turnWon(3, OTHER);

        Optional<ApprovalChange> change = rule.ofCupTurn(cupLeague, threeTurnCup, cupFinal, USER);

        assertThat(change).isEmpty();
    }

    @Test
    void losingTheSemifinalGivesNothing() {
        CupTurnResult semifinal = turnWon(2, OTHER);

        Optional<ApprovalChange> change = rule.ofCupTurn(cupLeague, threeTurnCup, semifinal, USER);

        assertThat(change).isEmpty();
    }

    @Test
    void winningAnEarlierTurnGivesNothing() {
        CupTurnResult firstTurn = turnWon(1, USER);

        Optional<ApprovalChange> change = rule.ofCupTurn(cupLeague, threeTurnCup, firstTurn, USER);

        assertThat(change).isEmpty();
    }

    @Test
    void inACupOfTwoTeamsTheFinalIsTurnOneAndWinningItWinsTheCup() {
        Cup twoTeamCup = Cup.scheduled(CupSchedule.spreadOver(2, 3));
        CupTurnResult cupFinal = turnWon(1, USER);

        Optional<ApprovalChange> change = rule.ofCupTurn(cupLeague, twoTeamCup, cupFinal, USER);

        assertThat(change).map(ApprovalChange::reason).contains(ApprovalReason.CUP_WON);
        assertThat(deltaOf(change)).isBetween(40, 160);
    }

    @Test
    void aTeamThatPassesTheTurnWithoutPlayingGetsNothing() {
        CupTie tie = new CupTie(OTHER, "Charlie", 1, 0, 0, 0, OTHER, CupDecision.FULL_TIME);
        CupTurnResult semifinalWithABye = new CupTurnResult(2, List.of(tie), List.of(USER));

        Optional<ApprovalChange> change = rule.ofCupTurn(cupLeague, threeTurnCup, semifinalWithABye, USER);

        assertThat(change).isEmpty();
    }

    @Test
    void aMilestoneWorthZeroInTheProfileIsNotRecorded() {
        MilestoneProfile noCupBonus = new MilestoneProfile(0, 0, 120, -150, 30, 2, -30, 0.5, SURPRISE);
        MilestoneApprovalRule noBonusRule = new MilestoneApprovalRule(noCupBonus, CupObjectiveRule.standard(),
                calculatorOf(noCupBonus));
        CupTurnResult semifinal = turnWon(2, USER);
        CupTurnResult cupFinal = turnWon(3, USER);

        assertThat(noBonusRule.ofCupTurn(cupLeague, threeTurnCup, semifinal, USER)).isEmpty();
        assertThat(noBonusRule.ofCupTurn(cupLeague, threeTurnCup, cupFinal, USER)).isEmpty();
    }

    @Test
    void aPromotedTeamGetsThePromotionBonusWithTheArrivalSeries() {
        SeasonMovements movements = movementsOf(movement(USER, "Serie B", "Serie A", MovementKind.PROMOTED));

        Optional<ApprovalChange> change = rule.ofSeasonEnd(league, movements, USER);

        assertThat(change).contains(new ApprovalChange(ApprovalReason.PROMOTION, 60, List.of("Serie A")));
    }

    @Test
    void aRelegatedTeamGetsTheRelegationPenaltyWithTheArrivalSeries() {
        SeasonMovements movements = movementsOf(movement(USER, "Serie A", "Serie B", MovementKind.RELEGATED));

        Optional<ApprovalChange> change = rule.ofSeasonEnd(league, movements, USER);

        assertThat(change).contains(new ApprovalChange(ApprovalReason.RELEGATION, -300, List.of("Serie B")));
    }

    @Test
    void anUnexpectedPromotionIsWorthMoreThanAnExpectedOne() {
        SeasonMovements movements = movementsOf(movement("Delta", "Serie B", "Serie A", MovementKind.PROMOTED));

        Optional<ApprovalChange> change = rule.ofSeasonEnd(league, movements, "Delta");

        assertThat(change).contains(new ApprovalChange(ApprovalReason.PROMOTION, 240, List.of("Serie A")));
    }

    @Test
    void anUnexpectedRelegationCostsMoreThanAnExpectedOne() {
        SeasonMovements movements = movementsOf(movement("Delta", "Serie A", "Serie B", MovementKind.RELEGATED));

        Optional<ApprovalChange> change = rule.ofSeasonEnd(league, movements, "Delta");

        assertThat(change).contains(new ApprovalChange(ApprovalReason.RELEGATION, -75, List.of("Serie B")));
    }

    @Test
    void reachingTheFinalOfTheCupIsWorthMoreForAnUnlikelyTeamThanForAFavorite() {
        CupTurnResult favoriteSemifinal = turnWon(2, USER);
        CupTurnResult underdogSemifinal = turnWonBy(2, "Hotel");

        int favoriteTenths = deltaOf(rule.ofCupTurn(cupLeague, threeTurnCup, favoriteSemifinal, USER));
        int underdogTenths = deltaOf(rule.ofCupTurn(cupLeague, threeTurnCup, underdogSemifinal, "Hotel"));

        assertThat(underdogTenths).isGreaterThan(favoriteTenths);
    }

    @Test
    void winningTheCupIsWorthMoreForAnUnlikelyTeamThanForAFavorite() {
        CupTurnResult favoriteFinal = turnWon(3, USER);
        CupTurnResult underdogFinal = turnWonBy(3, "Hotel");

        int favoriteTenths = deltaOf(rule.ofCupTurn(cupLeague, threeTurnCup, favoriteFinal, USER));
        int underdogTenths = deltaOf(rule.ofCupTurn(cupLeague, threeTurnCup, underdogFinal, "Hotel"));

        assertThat(underdogTenths).isGreaterThan(favoriteTenths);
    }

    @Test
    void aTeamThatStaysGetsNothing() {
        SeasonMovements movements = movementsOf(movement(USER, "Serie A", "Serie A", MovementKind.STAYED));

        Optional<ApprovalChange> change = rule.ofSeasonEnd(league, movements, USER);

        assertThat(change).isEmpty();
    }

    @Test
    void theMovementOfAnotherTeamDoesNotCount() {
        SeasonMovements movements = movementsOf(movement(OTHER, "Serie B", "Serie A", MovementKind.PROMOTED));

        Optional<ApprovalChange> change = rule.ofSeasonEnd(league, movements, USER);

        assertThat(change).isEmpty();
    }

    @Test
    void losingBeforeTheTargetOfWinningTheCupIsBelowTheExpectations() {
        CupTurnResult firstTurn = turnWon(1, OTHER);

        Optional<ApprovalChange> change = rule.ofCupObjective(league, twoTurnCup, firstTurn, userTieOf(firstTurn), USER);

        assertThat(change).contains(new ApprovalChange(ApprovalReason.CUP_TARGET_BELOW, -30, List.of("4", "1")));
    }

    @Test
    void losingTheFinalWhenTheTargetIsWinningTheCupIsBelowTheExpectations() {
        CupTurnResult cupFinal = turnWon(2, OTHER);

        Optional<ApprovalChange> change = rule.ofCupObjective(league, twoTurnCup, cupFinal, userTieOf(cupFinal), USER);

        assertThat(change).contains(new ApprovalChange(ApprovalReason.CUP_TARGET_BELOW, -30, List.of("2", "1")));
    }

    @Test
    void winningTheFinalWhenTheTargetIsWinningTheCupIsInLineWithTheExpectations() {
        CupTurnResult cupFinal = turnWon(2, USER);

        Optional<ApprovalChange> change = rule.ofCupObjective(league, twoTurnCup, cupFinal, userTieOf(cupFinal), USER);

        assertThat(change).contains(new ApprovalChange(ApprovalReason.CUP_TARGET_ON, 2, List.of("1", "1")));
    }

    @Test
    void losingTheFinalWhenTheTargetIsTheFinalIsInLineWithTheExpectations() {
        MilestoneApprovalRule finalAsTarget = ruleWithMinReachProbability(0.6);
        CupTurnResult cupFinal = turnWon(2, OTHER);

        Optional<ApprovalChange> change = finalAsTarget.ofCupObjective(league, twoTurnCup, cupFinal, userTieOf(cupFinal), USER);

        assertThat(change).contains(new ApprovalChange(ApprovalReason.CUP_TARGET_ON, 2, List.of("2", "2")));
    }

    @Test
    void winningTheFinalWhenTheTargetIsTheFinalIsAboveTheExpectations() {
        MilestoneApprovalRule finalAsTarget = ruleWithMinReachProbability(0.6);
        CupTurnResult cupFinal = turnWon(2, USER);

        Optional<ApprovalChange> change = finalAsTarget.ofCupObjective(league, twoTurnCup, cupFinal, userTieOf(cupFinal), USER);

        assertThat(change).contains(new ApprovalChange(ApprovalReason.CUP_TARGET_ABOVE, 30, List.of("1", "2")));
    }

    @Test
    void withoutACupObjectiveBecauseTheTargetWouldBeJustTakingPartNothingIsRecorded() {
        MilestoneApprovalRule firstTurnAsTarget = ruleWithMinReachProbability(0.9);
        CupTurnResult firstTurn = turnWon(1, OTHER);

        Optional<ApprovalChange> change = firstTurnAsTarget.ofCupObjective(league, twoTurnCup, firstTurn, userTieOf(firstTurn), USER);

        assertThat(change).isEmpty();
    }

    @Test
    void winningATurnThatIsNotTheFinalGivesNoCupObjectiveChange() {
        CupTurnResult firstTurn = turnWon(1, USER);

        Optional<ApprovalChange> change = rule.ofCupObjective(league, twoTurnCup, firstTurn, userTieOf(firstTurn), USER);

        assertThat(change).isEmpty();
    }

    @Test
    void withoutACupThereIsNoCupObjectiveChange() {
        CupTurnResult firstTurn = turnWon(1, OTHER);

        Optional<ApprovalChange> change = rule.ofCupObjective(league, Cup.none(), firstTurn, userTieOf(firstTurn), USER);

        assertThat(change).isEmpty();
    }

    @Test
    void aCupObjectiveValueOfZeroInTheProfileIsNotRecorded() {
        MilestoneProfile noInLineBonus = new MilestoneProfile(50, 80, 120, -150, 30, 0, -30, 0.5, SURPRISE);
        CupObjectiveRule cupObjectiveRule = ruleOf(noInLineBonus);
        MilestoneApprovalRule noInLineRule = new MilestoneApprovalRule(noInLineBonus, cupObjectiveRule,
                calculatorOf(noInLineBonus));
        CupTurnResult cupFinal = turnWon(2, USER);

        Optional<ApprovalChange> change = noInLineRule.ofCupObjective(league, twoTurnCup, cupFinal, userTieOf(cupFinal), USER);

        assertThat(change).isEmpty();
    }

    @Test
    void theCupObjectiveRequiresItsArguments() {
        CupTurnResult firstTurn = turnWon(1, OTHER);
        CupTie tieOfFirstTurn = userTieOf(firstTurn);

        assertThatNullPointerException()
                .isThrownBy(() -> rule.ofCupObjective(null, twoTurnCup, firstTurn, tieOfFirstTurn, USER));
        assertThatNullPointerException()
                .isThrownBy(() -> rule.ofCupObjective(league, null, firstTurn, tieOfFirstTurn, USER));
        assertThatNullPointerException()
                .isThrownBy(() -> rule.ofCupObjective(league, twoTurnCup, null, tieOfFirstTurn, USER));
        assertThatNullPointerException()
                .isThrownBy(() -> rule.ofCupObjective(league, twoTurnCup, firstTurn, tieOfFirstTurn, null));
        assertThatNullPointerException()
                .isThrownBy(() -> rule.ofCupObjective(league, twoTurnCup, firstTurn, null, USER));
    }

    @Test
    void theRuleRequiresItsCupObjectiveRule() {
        assertThatNullPointerException()
                .isThrownBy(() -> new MilestoneApprovalRule(defaultMilestones, null, calculatorOf(defaultMilestones)));
    }

    private MilestoneSurpriseCalculator calculatorOf(MilestoneProfile milestones) {
        return new MilestoneSurpriseCalculator(ExpectedPositionRanker.standard(), MovementProfile.defaults(),
                milestones.surprise());
    }

    private int deltaOf(Optional<ApprovalChange> change) {
        return change.orElseThrow().deltaTenths();
    }

    private MilestoneApprovalRule ruleWithMinReachProbability(double minReachProbability) {
        MilestoneProfile withProbability = new MilestoneProfile(defaultMilestones.cupFinalReachedTenths(),
                defaultMilestones.cupWonTenths(), defaultMilestones.promotionTenths(),
                defaultMilestones.relegationTenths(), defaultMilestones.cupTargetAboveTenths(),
                defaultMilestones.cupTargetOnTenths(), defaultMilestones.cupTargetBelowTenths(),
                minReachProbability, defaultMilestones.surprise());
        CupObjectiveRule cupObjectiveRule = ruleOf(withProbability);
        return new MilestoneApprovalRule(withProbability, cupObjectiveRule, calculatorOf(withProbability));
    }

    private CupObjectiveRule ruleOf(MilestoneProfile milestones) {
        SquadStrengthMeter strengthMeter = new SquadStrengthMeter();
        ExpectedResultModel expectedResultModel = ExpectedResultModel.standard();
        return new CupObjectiveRule(strengthMeter, expectedResultModel, milestones);
    }

    private CupTurnResult turnWon(int turn, String winner) {
        CupTie tie = new CupTie(USER, OTHER, goalsOf(winner, USER), goalsOf(winner, OTHER), 0, 0, winner,
                CupDecision.FULL_TIME);
        return new CupTurnResult(turn, List.of(tie), List.of());
    }

    private CupTurnResult turnWonBy(int turn, String winner) {
        CupTie tie = new CupTie(winner, OTHER, 1, 0, 0, 0, winner, CupDecision.FULL_TIME);
        return new CupTurnResult(turn, List.of(tie), List.of());
    }

    private CupTie userTieOf(CupTurnResult turn) {
        return turn.ties().getFirst();
    }

    private int goalsOf(String winner, String team) {
        return winner.equals(team) ? 1 : 0;
    }

    private TeamMovement movement(String team, String from, String to, MovementKind kind) {
        return new TeamMovement(team, from, to, 1, kind);
    }

    private SeasonMovements movementsOf(TeamMovement movement) {
        return new SeasonMovements(List.of(movement));
    }
}

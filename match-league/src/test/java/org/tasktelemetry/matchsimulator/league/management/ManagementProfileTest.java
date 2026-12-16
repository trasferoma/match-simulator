package org.tasktelemetry.matchsimulator.league.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;

class ManagementProfileTest {

    private static final SurpriseProfile SURPRISE = ManagementProfile.defaultSurprise();

    private static final List<Integer> BOUNDS = List.of(200, 400, 600, 800);

    private final ManagementProfile defaults = ManagementProfile.defaults();

    @Test
    void theDefaultScaleIsTheOneOfTheSpecification() {
        ApprovalScaleProfile scale = defaults.scale();

        assertThat(scale.openingTenths()).isEqualTo(500);
        assertThat(scale.minimumTenths()).isZero();
        assertThat(scale.maximumTenths()).isEqualTo(1000);
        assertThat(scale.maxDropPerClosingTenths()).isEqualTo(100);
        assertThat(scale.bandLowerBoundsTenths()).containsExactly(200, 400, 600, 800);
        assertThat(scale.recentChangesKept()).isEqualTo(6);
        assertThat(scale.confirmationFloorTenths()).isEqualTo(350);
    }

    @Test
    void theDefaultMatchImpactIsTheOneOfTheSpecification() {
        MatchImpactProfile matchImpact = defaults.matchImpact();

        assertThat(matchImpact.leagueWeightTenths()).isEqualTo(80);
        assertThat(matchImpact.cupWeightTenths()).isEqualTo(100);
        assertThat(matchImpact.strengthExponent()).isEqualTo(4.0);
    }

    @Test
    void theDefaultHomeFactorIsItsOwnValueAndNotTheOneOfTheEngine() {
        double engineHomeAdvantage = EngineConfig.defaults().homeAdvantage();

        assertThat(defaults.matchImpact().homeFactor()).isEqualTo(1.3);
        assertThat(defaults.matchImpact().homeFactor()).isNotEqualTo(engineHomeAdvantage);
    }

    @Test
    void theDefaultStandingsImpactIsTheOneOfTheSpecification() {
        StandingsImpactProfile standings = defaults.standingsImpact();

        assertThat(standings.roundsBeforeJudging()).isEqualTo(5);
        assertThat(standings.roundsToFullInfluence()).isEqualTo(5);
        assertThat(standings.targetMarginPositions()).isEqualTo(2);
        assertThat(standings.missedPaceTenths()).isEqualTo(-10);
        assertThat(standings.reachedPaceTenths()).isEqualTo(3);
    }

    @Test
    void theDefaultStreakAndMilestonesAreTheOnesOfTheSpecification() {
        StreakProfile streak = defaults.streak();
        MilestoneProfile milestones = defaults.milestones();

        assertThat(streak.length()).isEqualTo(4);
        assertThat(streak.winBonusTenths()).isEqualTo(30);
        assertThat(streak.lossPenaltyTenths()).isEqualTo(-30);
        assertThat(milestones.cupFinalReachedTenths()).isEqualTo(50);
        assertThat(milestones.cupWonTenths()).isEqualTo(80);
        assertThat(milestones.promotionTenths()).isEqualTo(120);
        assertThat(milestones.relegationTenths()).isEqualTo(-150);
        assertThat(milestones.surprise()).isEqualTo(new SurpriseProfile(0.5, 2.0));
    }

    @Test
    void surpriseFactorsThatAreNotFinitePositiveOrDoNotEncloseTheNeutralFactorAreRejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> new SurpriseProfile(0.0, 2.0))
                .withMessageContaining("surprise minimum factor must be finite and positive");
        assertThatIllegalArgumentException().isThrownBy(() -> new SurpriseProfile(0.5, Double.NaN))
                .withMessageContaining("surprise maximum factor must be finite and positive");
        assertThatIllegalArgumentException().isThrownBy(() -> new SurpriseProfile(1.1, 2.0))
                .withMessageContaining("must enclose the neutral factor 1");
        assertThatIllegalArgumentException().isThrownBy(() -> new SurpriseProfile(0.5, 0.9))
                .withMessageContaining("must enclose the neutral factor 1");
        assertThat(new SurpriseProfile(1.0, 1.0).minFactor()).isEqualTo(1.0);
    }

    @Test
    void theDefaultCupObjectiveIsTheOneOfTheSpecification() {
        MilestoneProfile milestones = defaults.milestones();

        assertThat(milestones.cupTargetAboveTenths()).isEqualTo(30);
        assertThat(milestones.cupTargetOnTenths()).isEqualTo(2);
        assertThat(milestones.cupTargetBelowTenths()).isEqualTo(-30);
        assertThat(milestones.cupTargetMinReachProbability()).isEqualTo(0.5);
    }

    @Test
    void theBandOfAValueChangesAtEachLowerBound() {
        assertThat(defaults.bandOf(0)).isEqualTo(ApprovalBand.HOSTILE);
        assertThat(defaults.bandOf(199)).isEqualTo(ApprovalBand.HOSTILE);
        assertThat(defaults.bandOf(200)).isEqualTo(ApprovalBand.DISCONTENTED);
        assertThat(defaults.bandOf(399)).isEqualTo(ApprovalBand.DISCONTENTED);
        assertThat(defaults.bandOf(400)).isEqualTo(ApprovalBand.LUKEWARM);
        assertThat(defaults.bandOf(599)).isEqualTo(ApprovalBand.LUKEWARM);
        assertThat(defaults.bandOf(600)).isEqualTo(ApprovalBand.SATISFIED);
        assertThat(defaults.bandOf(799)).isEqualTo(ApprovalBand.SATISFIED);
        assertThat(defaults.bandOf(800)).isEqualTo(ApprovalBand.ENTHUSIASTIC);
        assertThat(defaults.bandOf(1000)).isEqualTo(ApprovalBand.ENTHUSIASTIC);
    }

    @Test
    void theDefaultLeadersImpactIsTwentyTenAndFiveTenthsForBothRankings() {
        LeadersImpactProfile leadersImpact = defaults.leadersImpact();

        assertThat(leadersImpact.scorerBonusTenths()).containsExactly(20, 10, 5);
        assertThat(leadersImpact.goalkeeperBonusTenths()).containsExactly(20, 10, 5);
    }

    @Test
    void theFormWithoutTheLeadersImpactUsesTheDefaultOne() {
        ManagementProfile withoutLeaders = new ManagementProfile(defaults.scale(), defaults.matchImpact(),
                defaults.standingsImpact(), defaults.streak(), defaults.milestones());

        assertThat(withoutLeaders).isEqualTo(defaults);
    }

    @Test
    void theDefaultFinancesImpactIsTheOneOfTheSpecification() {
        FinancesImpactProfile financesImpact = defaults.financesImpact();

        assertThat(financesImpact.everyRounds()).isEqualTo(5);
        assertThat(financesImpact.lowThresholdPercentOfPayroll()).isEqualTo(10);
        assertThat(financesImpact.lowTenths()).isEqualTo(-30);
        assertThat(financesImpact.negativeTenths()).isEqualTo(-80);
    }

    @Test
    void theFormWithoutTheFinancesImpactUsesTheDefaultOne() {
        ManagementProfile withoutFinances = new ManagementProfile(defaults.scale(), defaults.matchImpact(),
                defaults.standingsImpact(), defaults.streak(), defaults.milestones(), defaults.leadersImpact());

        assertThat(withoutFinances).isEqualTo(defaults);
    }

    @Test
    void aNullFinancesImpactIsRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> new ManagementProfile(defaults.scale(), defaults.matchImpact(),
                        defaults.standingsImpact(), defaults.streak(), defaults.milestones(),
                        defaults.leadersImpact(), null))
                .withMessageContaining("finances impact");
    }

    @Test
    void aNullLeadersImpactIsRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> new ManagementProfile(defaults.scale(), defaults.matchImpact(),
                        defaults.standingsImpact(), defaults.streak(), defaults.milestones(), null))
                .withMessageContaining("leaders impact");
    }

    @Test
    void aNullGroupIsRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> new ManagementProfile(null, defaults.matchImpact(), defaults.standingsImpact(),
                        defaults.streak(), defaults.milestones()))
                .withMessageContaining("scale");
        assertThatNullPointerException()
                .isThrownBy(() -> new ManagementProfile(defaults.scale(), null, defaults.standingsImpact(),
                        defaults.streak(), defaults.milestones()))
                .withMessageContaining("match impact");
        assertThatNullPointerException()
                .isThrownBy(() -> new ManagementProfile(defaults.scale(), defaults.matchImpact(), null,
                        defaults.streak(), defaults.milestones()))
                .withMessageContaining("standings impact");
        assertThatNullPointerException()
                .isThrownBy(() -> new ManagementProfile(defaults.scale(), defaults.matchImpact(),
                        defaults.standingsImpact(), null, defaults.milestones()))
                .withMessageContaining("streak");
        assertThatNullPointerException()
                .isThrownBy(() -> new ManagementProfile(defaults.scale(), defaults.matchImpact(),
                        defaults.standingsImpact(), defaults.streak(), null))
                .withMessageContaining("milestones");
    }

    @Test
    void aNegativeMinimumIsRejected() {
        assertScaleRejected(500, -10, 1000, 100, BOUNDS, 6, "minimum approval must not be negative");
    }

    @Test
    void aNumberOfBoundsDifferentFromTheBandsMinusOneIsRejected() {
        assertScaleRejected(500, 0, 1000, 100, List.of(200, 400, 600), 6, "one fewer than the bands");
    }

    @Test
    void boundsThatDoNotAscendAreRejected() {
        assertScaleRejected(500, 0, 1000, 100, List.of(200, 200, 600, 800), 6, "strictly ascending");
    }

    @Test
    void aBoundOnTheMinimumIsRejected() {
        assertScaleRejected(500, 0, 1000, 100, List.of(0, 400, 600, 800), 6, "above the minimum");
    }

    @Test
    void aBoundAboveTheMaximumIsRejected() {
        assertScaleRejected(500, 0, 1000, 100, List.of(200, 400, 600, 1001), 6, "within the maximum");
    }

    @Test
    void aBoundOnTheMaximumIsAccepted() {
        ApprovalScaleProfile scale = new ApprovalScaleProfile(500, 0, 1000, 100, List.of(200, 400, 600, 1000), 6, 350);

        assertThat(scale.bandLowerBoundsTenths()).endsWith(1000);
    }

    @Test
    void anOpeningOutsideTheScaleIsRejected() {
        assertScaleRejected(1001, 0, 1000, 100, BOUNDS, 6, "opening approval must be within the scale");
        assertScaleRejected(-1, 0, 1000, 100, BOUNDS, 6, "opening approval must be within the scale");
    }

    @Test
    void aMaxDropThatIsNotPositiveIsRejected() {
        assertScaleRejected(500, 0, 1000, 0, BOUNDS, 6, "max drop per closing must be positive");
    }

    @Test
    void lessThanOneRecentChangeKeptIsRejected() {
        assertScaleRejected(500, 0, 1000, 100, BOUNDS, 0, "recent changes kept must be at least 1");
    }

    @Test
    void aConfirmationFloorOutsideTheScaleIsRejected() {
        assertFloorRejected(-1);
        assertFloorRejected(1001);
    }

    @Test
    void aConfirmationFloorOnTheEdgesOfTheScaleIsAccepted() {
        ApprovalScaleProfile onTheMinimum = scaleWithFloor(0);
        ApprovalScaleProfile onTheMaximum = scaleWithFloor(1000);

        assertThat(onTheMinimum.confirmationFloorTenths()).isZero();
        assertThat(onTheMaximum.confirmationFloorTenths()).isEqualTo(1000);
    }

    @Test
    void theBoundsAreCopied() {
        ArrayList<Integer> bounds = new ArrayList<>(BOUNDS);
        ApprovalScaleProfile scale = new ApprovalScaleProfile(500, 0, 1000, 100, bounds, 6, 350);

        bounds.set(0, 999);

        assertThat(scale.bandLowerBoundsTenths()).containsExactlyElementsOf(BOUNDS);
    }

    @Test
    void weightsThatAreNotPositiveAreRejected() {
        assertMatchImpactRejected(0, 100, 4.0, 1.3, "league weight must be positive");
        assertMatchImpactRejected(80, -1, 4.0, 1.3, "cup weight must be positive");
    }

    @Test
    void anExponentThatIsNotFiniteAndPositiveIsRejected() {
        assertMatchImpactRejected(80, 100, 0.0, 1.3, "strength exponent must be finite and positive");
        assertMatchImpactRejected(80, 100, Double.NaN, 1.3, "strength exponent must be finite and positive");
        assertMatchImpactRejected(80, 100, Double.POSITIVE_INFINITY, 1.3, "strength exponent must be finite");
    }

    @Test
    void aHomeFactorThatIsNotFiniteAndPositiveIsRejected() {
        assertMatchImpactRejected(80, 100, 4.0, -1.3, "home factor must be finite and positive");
        assertMatchImpactRejected(80, 100, 4.0, Double.NaN, "home factor must be finite and positive");
        assertMatchImpactRejected(80, 100, 4.0, Double.POSITIVE_INFINITY, "home factor must be finite");
    }

    @Test
    void negativeRoundsOrPositionsInTheStandingsImpactAreRejected() {
        assertStandingsRejected(-1, 5, 2, -10, 3, "rounds before judging must not be negative");
        assertStandingsRejected(5, 0, 2, -10, 3, "rounds to full influence must be at least 1");
        assertStandingsRejected(5, 5, -1, -10, 3, "target margin positions must not be negative");
    }

    @Test
    void paceWithTheWrongSignIsRejected() {
        assertStandingsRejected(5, 5, 2, 0, 3, "missed pace must be negative");
        assertStandingsRejected(5, 5, 2, -10, -1, "reached pace must not be negative");
    }

    @Test
    void aMarginOfZeroAndAReachedPaceOfZeroAreAccepted() {
        StandingsImpactProfile standings = new StandingsImpactProfile(5, 5, 0, -10, 0);

        assertThat(standings.targetMarginPositions()).isZero();
        assertThat(standings.reachedPaceTenths()).isZero();
    }

    @Test
    void aStreakShorterThanTwoIsRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new StreakProfile(1, 30, -30))
                .withMessageContaining("streak length must be at least 2");
    }

    @Test
    void streakBonusAndPenaltyWithTheWrongSignAreRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new StreakProfile(4, 0, -30))
                .withMessageContaining("streak win bonus must be positive");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new StreakProfile(4, 30, 0))
                .withMessageContaining("streak loss penalty must be negative");
    }

    @Test
    void cupMilestonesBelowZeroAreRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new MilestoneProfile(-1, 80, 120, -150, 30, 2, -30, 0.5, SURPRISE))
                .withMessageContaining("cup final reached bonus must not be negative");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new MilestoneProfile(50, -1, 120, -150, 30, 2, -30, 0.5, SURPRISE))
                .withMessageContaining("cup won bonus must not be negative");
    }

    @Test
    void promotionAndRelegationWithTheWrongSignAreRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new MilestoneProfile(50, 80, 0, -150, 30, 2, -30, 0.5, SURPRISE))
                .withMessageContaining("promotion bonus must be positive");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new MilestoneProfile(50, 80, 120, 0, 30, 2, -30, 0.5, SURPRISE))
                .withMessageContaining("relegation penalty must be negative");
    }

    @Test
    void cupObjectiveValuesWithTheWrongSignAreRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new MilestoneProfile(50, 80, 120, -150, 0, 2, -30, 0.5, SURPRISE))
                .withMessageContaining("cup target above bonus must be positive");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new MilestoneProfile(50, 80, 120, -150, 30, -1, -30, 0.5, SURPRISE))
                .withMessageContaining("cup target on bonus must not be negative");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new MilestoneProfile(50, 80, 120, -150, 30, 2, 0, 0.5, SURPRISE))
                .withMessageContaining("cup target below penalty must be negative");
    }

    @Test
    void anInLineCupObjectiveWorthZeroIsAccepted() {
        MilestoneProfile milestones = new MilestoneProfile(50, 80, 120, -150, 30, 0, -30, 0.5, SURPRISE);

        assertThat(milestones.cupTargetOnTenths()).isZero();
    }

    @Test
    void aMinimumReachProbabilityNotFiniteOrOutsideZeroAndOneExcludedIsRejected() {
        assertMinimumReachProbabilityRejected(0.0);
        assertMinimumReachProbabilityRejected(1.0);
        assertMinimumReachProbabilityRejected(-0.1);
        assertMinimumReachProbabilityRejected(1.5);
        assertMinimumReachProbabilityRejected(Double.NaN);
        assertMinimumReachProbabilityRejected(Double.POSITIVE_INFINITY);
    }

    private static void assertMinimumReachProbabilityRejected(double probability) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new MilestoneProfile(50, 80, 120, -150, 30, 2, -30, probability, SURPRISE))
                .withMessageContaining("cup target minimum reach probability");
    }

    private static ApprovalScaleProfile scaleWithFloor(int floorTenths) {
        return new ApprovalScaleProfile(500, 0, 1000, 100, BOUNDS, 6, floorTenths);
    }

    private static void assertFloorRejected(int floorTenths) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> scaleWithFloor(floorTenths))
                .withMessageContaining("confirmation floor must be within the scale");
    }

    private static void assertScaleRejected(int opening, int minimum, int maximum, int maxDrop, List<Integer> bounds,
            int kept, String message) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ApprovalScaleProfile(opening, minimum, maximum, maxDrop, bounds, kept, 350))
                .withMessageContaining(message);
    }

    private static void assertMatchImpactRejected(int leagueWeight, int cupWeight, double exponent, double homeFactor,
            String message) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new MatchImpactProfile(leagueWeight, cupWeight, exponent, homeFactor))
                .withMessageContaining(message);
    }

    private static void assertStandingsRejected(int roundsBefore, int roundsToFull, int margin, int missed,
            int reached, String message) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new StandingsImpactProfile(roundsBefore, roundsToFull, margin, missed, reached))
                .withMessageContaining(message);
    }
}

package org.tasktelemetry.matchsimulator.league.management;

import java.util.List;
import java.util.Objects;

public record ManagementProfile(
        ApprovalScaleProfile scale,
        MatchImpactProfile matchImpact,
        StandingsImpactProfile standingsImpact,
        StreakProfile streak,
        MilestoneProfile milestones,
        LeadersImpactProfile leadersImpact,
        FinancesImpactProfile financesImpact) {

    static final int GOAL_MARGIN_THRESHOLD = 3;
    static final int GOAL_MARGIN_IMPACT_TENTHS = 20;
    static final int STANDINGS_SURPRISE_MIN_ROUNDS = 5;
    static final int STANDINGS_SURPRISE_MIN_POSITIONS = 5;
    static final int STANDINGS_SURPRISE_IMPACT_TENTHS = 20;
    static final int LEAGUE_OBJECTIVE_FLOOR_TENTHS = 250;
    static final int ALL_OBJECTIVES_FLOOR_TENTHS = 450;
    static final double SURPRISE_MIN_FACTOR = 0.5;
    static final double SURPRISE_MAX_FACTOR = 2.0;

    private static final FinancesImpactProfile DEFAULT_FINANCES_IMPACT = defaultFinancesImpact();

    public ManagementProfile {
        Objects.requireNonNull(scale, "approval scale must not be null");
        Objects.requireNonNull(matchImpact, "match impact must not be null");
        Objects.requireNonNull(standingsImpact, "standings impact must not be null");
        Objects.requireNonNull(streak, "streak must not be null");
        Objects.requireNonNull(milestones, "milestones must not be null");
        Objects.requireNonNull(leadersImpact, "leaders impact must not be null");
        Objects.requireNonNull(financesImpact, "finances impact must not be null");
    }

    public ManagementProfile(ApprovalScaleProfile scale, MatchImpactProfile matchImpact,
            StandingsImpactProfile standingsImpact, StreakProfile streak, MilestoneProfile milestones) {
        this(scale, matchImpact, standingsImpact, streak, milestones, defaultLeadersImpact());
    }

    public ManagementProfile(ApprovalScaleProfile scale, MatchImpactProfile matchImpact,
            StandingsImpactProfile standingsImpact, StreakProfile streak, MilestoneProfile milestones,
            LeadersImpactProfile leadersImpact) {
        this(scale, matchImpact, standingsImpact, streak, milestones, leadersImpact, DEFAULT_FINANCES_IMPACT);
    }

    public static ManagementProfile defaults() {
        ApprovalScaleProfile scale = defaultScale();
        MatchImpactProfile matchImpact = defaultMatchImpact();
        StandingsImpactProfile standingsImpact = defaultStandingsImpact();
        StreakProfile streak = defaultStreak();
        MilestoneProfile milestones = defaultMilestones();
        LeadersImpactProfile leadersImpact = defaultLeadersImpact();
        return new ManagementProfile(scale, matchImpact, standingsImpact, streak, milestones, leadersImpact,
                DEFAULT_FINANCES_IMPACT);
    }

    public ApprovalBand bandOf(int valueTenths) {
        List<Integer> lowerBounds = scale.bandLowerBoundsTenths();
        long boundsReached = lowerBounds.stream()
                .filter(lowerBound -> valueTenths >= lowerBound)
                .count();
        ApprovalBand[] bands = ApprovalBand.values();
        return bands[(int) boundsReached];
    }

    private static ApprovalScaleProfile defaultScale() {
        int openingTenths = 500;
        int minimumTenths = 0;
        int maximumTenths = 1000;
        int maxDropPerClosingTenths = 100;
        List<Integer> bandLowerBoundsTenths = List.of(200, 400, 600, 800);
        int recentChangesKept = 6;
        int confirmationFloorTenths = 350;
        return new ApprovalScaleProfile(openingTenths, minimumTenths, maximumTenths, maxDropPerClosingTenths,
                bandLowerBoundsTenths, recentChangesKept, confirmationFloorTenths);
    }

    private static MatchImpactProfile defaultMatchImpact() {
        int leagueWeightTenths = 80;
        int cupWeightTenths = 100;
        double strengthExponent = 4.0;
        double homeFactor = 1.3;
        return new MatchImpactProfile(leagueWeightTenths, cupWeightTenths, strengthExponent, homeFactor);
    }

    private static StandingsImpactProfile defaultStandingsImpact() {
        int roundsBeforeJudging = 5;
        int roundsToFullInfluence = 5;
        int targetMarginPositions = 2;
        int missedPaceTenths = -10;
        int reachedPaceTenths = 3;
        return new StandingsImpactProfile(roundsBeforeJudging, roundsToFullInfluence, targetMarginPositions,
                missedPaceTenths, reachedPaceTenths);
    }

    private static StreakProfile defaultStreak() {
        int length = 4;
        int winBonusTenths = 30;
        int lossPenaltyTenths = -30;
        return new StreakProfile(length, winBonusTenths, lossPenaltyTenths);
    }

    private static MilestoneProfile defaultMilestones() {
        int cupFinalReachedTenths = 50;
        int cupWonTenths = 80;
        int promotionTenths = 120;
        int relegationTenths = -150;
        int cupTargetAboveTenths = 30;
        int cupTargetOnTenths = 2;
        int cupTargetBelowTenths = -30;
        double cupTargetMinReachProbability = 0.5;
        SurpriseProfile surprise = defaultSurprise();
        return new MilestoneProfile(cupFinalReachedTenths, cupWonTenths, promotionTenths, relegationTenths,
                cupTargetAboveTenths, cupTargetOnTenths, cupTargetBelowTenths, cupTargetMinReachProbability,
                surprise);
    }

    static SurpriseProfile defaultSurprise() {
        return new SurpriseProfile(SURPRISE_MIN_FACTOR, SURPRISE_MAX_FACTOR);
    }

    private static LeadersImpactProfile defaultLeadersImpact() {
        List<Integer> scorerBonusTenths = List.of(20, 10, 5);
        List<Integer> goalkeeperBonusTenths = List.of(20, 10, 5);
        return new LeadersImpactProfile(scorerBonusTenths, goalkeeperBonusTenths);
    }

    private static FinancesImpactProfile defaultFinancesImpact() {
        int everyRounds = 5;
        int lowThresholdPercentOfPayroll = 10;
        int lowTenths = -30;
        int negativeTenths = -80;
        return new FinancesImpactProfile(everyRounds, lowThresholdPercentOfPayroll, lowTenths, negativeTenths);
    }
}

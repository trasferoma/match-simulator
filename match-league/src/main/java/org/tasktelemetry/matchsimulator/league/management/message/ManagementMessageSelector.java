package org.tasktelemetry.matchsimulator.league.management.message;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.league.management.ApprovalChange;
import org.tasktelemetry.matchsimulator.league.management.ApprovalReason;
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile;
import org.tasktelemetry.matchsimulator.league.management.MilestoneProfile;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;

public final class ManagementMessageSelector {

    private final ManagementProfile profile;
    private final ManagementMessageProfile messageProfile;
    private final LeaderBeatenRule leaderRule;

    public ManagementMessageSelector(ManagementProfile profile, ManagementMessageProfile messageProfile,
            LeaderBeatenRule leaderRule) {
        this.profile = Objects.requireNonNull(profile, "management profile must not be null");
        this.messageProfile = Objects.requireNonNull(messageProfile, "management message profile must not be null");
        this.leaderRule = Objects.requireNonNull(leaderRule, "leader beaten rule must not be null");
    }

    public static ManagementMessageSelector standard() {
        ManagementProfile profile = ManagementProfile.defaults();
        ManagementMessageProfile messageProfile = ManagementMessageProfile.defaults();
        StandingsCalculator standingsCalculator = new StandingsCalculator();
        LeaderBeatenRule leaderRule = new LeaderBeatenRule(standingsCalculator, messageProfile);
        return new ManagementMessageSelector(profile, messageProfile, leaderRule);
    }

    public Optional<ManagementMessage> afterRound(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        String userTeam = userTeamOf(season);
        if (season.closedRoundCount() == 0) {
            return Optional.empty();
        }
        List<ApprovalChange> peaks = lastClosingPeaksOf(season);
        Optional<ManagementMessage> promotion = promotionMessageOf(peaks);
        Optional<ManagementMessage> relegation = relegationMessageOf(peaks);
        Optional<ManagementMessage> leaderBeaten = leaderBeatenMessageOf(season, userTeam);
        Optional<ManagementMessage> leagueUpsetWin = leagueUpsetWinMessageOf(peaks);
        Optional<ManagementMessage> leagueUpsetLoss = leagueUpsetLossMessageOf(peaks);
        Stream<Optional<ManagementMessage>> candidates = Stream.of(promotion, relegation, leaderBeaten,
                leagueUpsetWin, leagueUpsetLoss);
        return highestPriorityOf(candidates);
    }

    public Optional<ManagementMessage> afterCupTurn(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        String userTeam = userTeamOf(season);
        if (!userPlaysTheLastClosedCupTurn(season, userTeam)) {
            return Optional.empty();
        }
        List<ApprovalChange> peaks = lastClosingPeaksOf(season);
        Optional<ManagementMessage> cupWon = cupWonMessageOf(peaks);
        Optional<ManagementMessage> cupFinalReached = cupFinalReachedMessageOf(peaks);
        Optional<ManagementMessage> cupUpsetWin = cupUpsetWinMessageOf(peaks);
        Optional<ManagementMessage> cupUpsetLoss = cupUpsetLossMessageOf(peaks);
        Stream<Optional<ManagementMessage>> candidates = Stream.of(cupWon, cupFinalReached, cupUpsetWin,
                cupUpsetLoss);
        return highestPriorityOf(candidates);
    }

    private Optional<ManagementMessage> leaderBeatenMessageOf(Season season, String userTeam) {
        return leaderRule.ofLastClosedRound(season, userTeam);
    }

    private Optional<ManagementMessage> promotionMessageOf(List<ApprovalChange> peaks) {
        MilestoneProfile milestones = profile.milestones();
        int baseTenths = milestones.promotionTenths();
        double minFactor = messageProfile.leagueMilestoneMinFactor();
        return milestoneMessageOf(peaks, ApprovalReason.PROMOTION, ManagementMessageReason.PROMOTION,
                baseTenths, minFactor);
    }

    private Optional<ManagementMessage> relegationMessageOf(List<ApprovalChange> peaks) {
        MilestoneProfile milestones = profile.milestones();
        int baseTenths = milestones.relegationTenths();
        double minFactor = messageProfile.leagueMilestoneMinFactor();
        return milestoneMessageOf(peaks, ApprovalReason.RELEGATION, ManagementMessageReason.RELEGATION,
                baseTenths, minFactor);
    }

    private Optional<ManagementMessage> cupWonMessageOf(List<ApprovalChange> peaks) {
        MilestoneProfile milestones = profile.milestones();
        int baseTenths = milestones.cupWonTenths();
        double minFactor = messageProfile.cupMilestoneMinFactor();
        return milestoneMessageOf(peaks, ApprovalReason.CUP_WON, ManagementMessageReason.CUP_WON,
                baseTenths, minFactor);
    }

    private Optional<ManagementMessage> cupFinalReachedMessageOf(List<ApprovalChange> peaks) {
        MilestoneProfile milestones = profile.milestones();
        int baseTenths = milestones.cupFinalReachedTenths();
        double minFactor = messageProfile.cupMilestoneMinFactor();
        return milestoneMessageOf(peaks, ApprovalReason.CUP_FINAL_REACHED, ManagementMessageReason.CUP_FINAL_REACHED,
                baseTenths, minFactor);
    }

    private Optional<ManagementMessage> leagueUpsetWinMessageOf(List<ApprovalChange> peaks) {
        int weightTenths = profile.matchImpact().leagueWeightTenths();
        return upsetMessageOf(peaks, ApprovalReason.MATCH_WON, ManagementMessageReason.LEAGUE_UPSET_WIN,
                weightTenths);
    }

    private Optional<ManagementMessage> leagueUpsetLossMessageOf(List<ApprovalChange> peaks) {
        int weightTenths = profile.matchImpact().leagueWeightTenths();
        return upsetMessageOf(peaks, ApprovalReason.MATCH_LOST, ManagementMessageReason.LEAGUE_UPSET_LOSS,
                weightTenths);
    }

    private Optional<ManagementMessage> cupUpsetWinMessageOf(List<ApprovalChange> peaks) {
        int weightTenths = profile.matchImpact().cupWeightTenths();
        return upsetMessageOf(peaks, ApprovalReason.CUP_TIE_WON, ManagementMessageReason.CUP_UPSET_WIN,
                weightTenths);
    }

    private Optional<ManagementMessage> cupUpsetLossMessageOf(List<ApprovalChange> peaks) {
        int weightTenths = profile.matchImpact().cupWeightTenths();
        return upsetMessageOf(peaks, ApprovalReason.CUP_TIE_LOST, ManagementMessageReason.CUP_UPSET_LOSS,
                weightTenths);
    }

    private Optional<ManagementMessage> milestoneMessageOf(List<ApprovalChange> peaks, ApprovalReason peakReason,
            ManagementMessageReason messageReason, int baseTenths, double minFactor) {
        if (baseTenths == 0) {
            return Optional.empty();
        }
        int scaleTenths = Math.abs(baseTenths);
        return messageOfPeakReaching(peaks, peakReason, messageReason, scaleTenths, minFactor);
    }

    private Optional<ManagementMessage> upsetMessageOf(List<ApprovalChange> peaks, ApprovalReason peakReason,
            ManagementMessageReason messageReason, int weightTenths) {
        double minSurprise = messageProfile.matchMinSurprise();
        return messageOfPeakReaching(peaks, peakReason, messageReason, weightTenths, minSurprise);
    }

    private Optional<ManagementMessage> messageOfPeakReaching(List<ApprovalChange> peaks,
            ApprovalReason peakReason, ManagementMessageReason messageReason, int scaleTenths, double minRatio) {
        return peaks.stream()
                .filter(peak -> peak.reason() == peakReason)
                .findFirst()
                .filter(peak -> ratioOf(peak, scaleTenths) >= minRatio)
                .map(peak -> messageOf(messageReason, peak));
    }

    private double ratioOf(ApprovalChange peak, int scaleTenths) {
        int deltaTenths = peak.deltaTenths();
        int magnitudeTenths = Math.abs(deltaTenths);
        return (double) magnitudeTenths / scaleTenths;
    }

    private ManagementMessage messageOf(ManagementMessageReason reason, ApprovalChange peak) {
        List<String> peakArguments = peak.arguments();
        int argumentCount = reason.argumentCount();
        List<String> arguments = peakArguments.subList(0, argumentCount);
        return new ManagementMessage(reason, arguments);
    }

    private Optional<ManagementMessage> highestPriorityOf(Stream<Optional<ManagementMessage>> candidates) {
        Comparator<ManagementMessage> byPriority = Comparator.comparing(ManagementMessage::reason);
        return candidates
                .flatMap(Optional::stream)
                .min(byPriority);
    }

    private List<ApprovalChange> lastClosingPeaksOf(Season season) {
        return season.managementApproval().lastClosingChanges();
    }

    private boolean userPlaysTheLastClosedCupTurn(Season season, String userTeam) {
        List<CupTurnResult> closedTurns = season.cup().closedTurns();
        if (closedTurns.isEmpty()) {
            return false;
        }
        CupTurnResult lastTurn = closedTurns.getLast();
        return lastTurn.ties().stream()
                .anyMatch(tie -> isPlayedBy(tie, userTeam));
    }

    private boolean isPlayedBy(CupTie tie, String team) {
        return tie.home().equals(team) || tie.away().equals(team);
    }

    private String userTeamOf(Season season) {
        return season.league().userTeam()
                .orElseThrow(() -> new IllegalArgumentException(
                        "the management message is chosen for the user team, but the season league has none"));
    }
}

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
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;

public final class ManagementMessageSelector {

    private final ManagementProfile profile;
    private final ManagementMessageProfile messageProfile;
    private final LeagueTitleRule titleRule;
    private final LeaderBeatenRule leaderRule;
    private final PositionUpsetRule positionRule;
    private final ApprovalSwingRule swingRule;

    public ManagementMessageSelector(ManagementProfile profile, ManagementMessageProfile messageProfile,
            LeagueTitleRule titleRule, LeaderBeatenRule leaderRule, PositionUpsetRule positionRule,
            ApprovalSwingRule swingRule) {
        this.profile = Objects.requireNonNull(profile, "management profile must not be null");
        this.messageProfile = Objects.requireNonNull(messageProfile, "management message profile must not be null");
        this.titleRule = Objects.requireNonNull(titleRule, "league title rule must not be null");
        this.leaderRule = Objects.requireNonNull(leaderRule, "leader beaten rule must not be null");
        this.positionRule = Objects.requireNonNull(positionRule, "position upset rule must not be null");
        this.swingRule = Objects.requireNonNull(swingRule, "approval swing rule must not be null");
    }

    public static ManagementMessageSelector standard() {
        ManagementProfile profile = ManagementProfile.defaults();
        ManagementMessageProfile messageProfile = ManagementMessageProfile.defaults();
        StandingsCalculator standingsCalculator = new StandingsCalculator();
        ClosingSwingProfile swing = messageProfile.swing();
        ApprovalLevelClassifier classifier = new ApprovalLevelClassifier(profile, swing);
        LeagueTitleRule titleRule = new LeagueTitleRule(standingsCalculator);
        LeaderBeatenRule leaderRule = new LeaderBeatenRule(standingsCalculator, messageProfile);
        PositionUpsetRule positionRule = new PositionUpsetRule(standingsCalculator, classifier, messageProfile);
        ApprovalSwingRule swingRule = new ApprovalSwingRule(classifier, messageProfile);
        return new ManagementMessageSelector(profile, messageProfile, titleRule, leaderRule, positionRule,
                swingRule);
    }

    public Optional<ManagementMessage> afterRound(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        String userTeam = userTeamOf(season);
        if (season.closedRoundCount() == 0) {
            return Optional.empty();
        }
        List<ApprovalChange> peaks = lastClosingPeaksOf(season);
        Optional<ManagementMessage> leagueTitle = leagueTitleMessageOf(season, userTeam);
        Optional<ManagementMessage> promotion = promotionMessageOf(peaks);
        Optional<ManagementMessage> relegation = relegationMessageOf(peaks);
        Optional<ManagementMessage> leaderBeaten = leaderBeatenMessageOf(season, userTeam);
        Optional<ManagementMessage> positionUpset = positionUpsetMessageOf(season, userTeam);
        Optional<ManagementMessage> roundSwing = roundSwingMessageOf(season, userTeam);
        Stream<Optional<ManagementMessage>> candidates = Stream.of(leagueTitle, promotion, relegation, leaderBeaten,
                positionUpset, roundSwing);
        return highestPriorityOf(candidates);
    }

    public Optional<ManagementMessage> afterCupTurn(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        String userTeam = userTeamOf(season);
        if (!userPlaysTheLastClosedCupTurn(season, userTeam)) {
            return Optional.empty();
        }
        List<ApprovalChange> peaks = lastClosingPeaksOf(season);
        Optional<ManagementMessage> cupWon = cupWonMessageOf(season.cup(), userTeam);
        Optional<ManagementMessage> cupFinalReached = cupFinalReachedMessageOf(peaks);
        Optional<ManagementMessage> cupUpsetWin = cupUpsetWinMessageOf(peaks);
        Optional<ManagementMessage> cupUpsetLoss = cupUpsetLossMessageOf(peaks);
        Optional<ManagementMessage> cupTurnSwing = cupTurnSwingMessageOf(season, userTeam);
        Stream<Optional<ManagementMessage>> candidates = Stream.of(cupWon, cupFinalReached, cupUpsetWin,
                cupUpsetLoss, cupTurnSwing);
        return highestPriorityOf(candidates);
    }

    private Optional<ManagementMessage> leagueTitleMessageOf(Season season, String userTeam) {
        return titleRule.ofFinishedSeason(season, userTeam);
    }

    private Optional<ManagementMessage> leaderBeatenMessageOf(Season season, String userTeam) {
        return leaderRule.ofLastClosedRound(season, userTeam);
    }

    private Optional<ManagementMessage> positionUpsetMessageOf(Season season, String userTeam) {
        return positionRule.ofLastClosedRound(season, userTeam);
    }

    private Optional<ManagementMessage> roundSwingMessageOf(Season season, String userTeam) {
        if (positionRule.lostLastRoundToFarHigher(season, userTeam)) {
            return Optional.empty();
        }
        return swingRule.ofLastClosedRound(season, userTeam);
    }

    private Optional<ManagementMessage> cupTurnSwingMessageOf(Season season, String userTeam) {
        if (userLostTheCupFinal(season, userTeam)) {
            return Optional.empty();
        }
        return swingRule.ofLastClosedCupTurn(season, userTeam);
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

    private Optional<ManagementMessage> cupWonMessageOf(Cup cup, String userTeam) {
        return cup.winner()
                .filter(userTeam::equals)
                .map(winner -> new ManagementMessage(ManagementMessageReason.CUP_WON, List.of()));
    }

    private Optional<ManagementMessage> cupFinalReachedMessageOf(List<ApprovalChange> peaks) {
        MilestoneProfile milestones = profile.milestones();
        int baseTenths = milestones.cupFinalReachedTenths();
        double minFactor = messageProfile.cupMilestoneMinFactor();
        return milestoneMessageOf(peaks, ApprovalReason.CUP_FINAL_REACHED, ManagementMessageReason.CUP_FINAL_REACHED,
                baseTenths, minFactor);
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
        double minSurprise = messageProfile.cupTieMinSurprise();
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

    private boolean userLostTheCupFinal(Season season, String userTeam) {
        Cup cup = season.cup();
        CupTurnResult lastTurn = cup.closedTurns().getLast();
        boolean isFinal = lastTurn.turn() == cup.turnCount();
        boolean userLostATie = lastTurn.ties().stream()
                .anyMatch(tie -> tie.loser().equals(userTeam));
        return isFinal && userLostATie;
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

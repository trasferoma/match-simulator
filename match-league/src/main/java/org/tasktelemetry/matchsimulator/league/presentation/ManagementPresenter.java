package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

import org.tasktelemetry.matchsimulator.league.management.ApprovalBand;
import org.tasktelemetry.matchsimulator.league.management.ApprovalChange;
import org.tasktelemetry.matchsimulator.league.management.ApprovalReason;
import org.tasktelemetry.matchsimulator.league.management.CupObjective;
import org.tasktelemetry.matchsimulator.league.management.CupObjectiveRule;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile;
import org.tasktelemetry.matchsimulator.league.management.ObjectiveVerdict;
import org.tasktelemetry.matchsimulator.league.management.SeasonObjective;
import org.tasktelemetry.matchsimulator.league.management.SeasonObjectiveRule;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.standings.Standings;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.standings.StandingsRow;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class ManagementPresenter {

    private static final int TENTHS_PER_POINT = 10;
    private static final int HALF_POINT_TENTHS = 5;
    private static final int SURVIVORS_OF_THE_WINNER = 1;
    private static final int CONCEDED_PER_90_ARGUMENT = 2;
    private static final String NO_TEXT = "";
    private static final Set<ApprovalReason> CUP_TARGET_REASONS = EnumSet.of(ApprovalReason.CUP_TARGET_ABOVE,
            ApprovalReason.CUP_TARGET_ON, ApprovalReason.CUP_TARGET_BELOW);
    private static final Set<ApprovalReason> GOALKEEPER_REASONS = EnumSet.of(ApprovalReason.GOALKEEPERS_WINNER,
            ApprovalReason.GOALKEEPERS_PODIUM);

    private final HundredthsFormatter hundredthsFormatter = new HundredthsFormatter();
    private final UserMessages messages;
    private final ManagementProfile profile;
    private final SeasonObjectiveRule seasonObjectiveRule;
    private final CupObjectiveRule cupObjectiveRule;
    private final StandingsCalculator standingsCalculator;

    public ManagementPresenter(
            UserMessages leagueMessages,
            ManagementProfile profile,
            SeasonObjectiveRule seasonObjectiveRule,
            CupObjectiveRule cupObjectiveRule,
            StandingsCalculator standingsCalculator) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.profile = Objects.requireNonNull(profile, "management profile must not be null");
        this.seasonObjectiveRule = Objects.requireNonNull(seasonObjectiveRule,
                "season objective rule must not be null");
        this.cupObjectiveRule = Objects.requireNonNull(cupObjectiveRule, "cup objective rule must not be null");
        this.standingsCalculator = Objects.requireNonNull(standingsCalculator,
                "standings calculator must not be null");
    }

    public static ManagementPresenter standard(UserMessages leagueMessages) {
        ManagementProfile profile = ManagementProfile.defaults();
        SeasonObjectiveRule seasonObjectiveRule = SeasonObjectiveRule.standard();
        CupObjectiveRule cupObjectiveRule = CupObjectiveRule.standard();
        StandingsCalculator standingsCalculator = new StandingsCalculator();
        return new ManagementPresenter(leagueMessages, profile, seasonObjectiveRule, cupObjectiveRule,
                standingsCalculator);
    }

    public ManagementView viewOf(Season season) {
        String userTeamName = userTeamNameOf(season);
        ManagementApproval approval = season.managementApproval();
        int valuePoints = roundedPointsOf(approval.valueTenths());
        int maxPoints = maxPoints();
        String title = describeTitle();
        String valueLine = describeValueLine(valuePoints, maxPoints);
        String bandLine = describeBand(approval);
        SeasonObjective seasonObjective = seasonObjectiveOf(season, userTeamName);
        Optional<CupObjective> cupObjective = cupObjectiveOf(season, userTeamName);
        String objectiveLine = describeObjective(seasonObjective);
        String objectiveStatusLine = describeObjectiveStatus(season, userTeamName, seasonObjective);
        String cupObjectiveLine = cupObjective
                .map(this::describeCupObjective)
                .orElse(NO_TEXT);
        String cupStatusLine = cupObjective
                .map(objective -> describeCupStatus(season, userTeamName, objective))
                .orElse(NO_TEXT);
        String lastClosingTitle = describeLastClosingTitle(approval);
        List<String> lastClosingLines = describeChanges(approval.lastClosingChanges());
        String recentTitle = describeRecentTitle();
        List<String> recentLines = describeRecentChanges(approval);
        return new ManagementView(title, valueLine, valuePoints, maxPoints, bandLine, objectiveLine,
                objectiveStatusLine, cupObjectiveLine, cupStatusLine, lastClosingTitle, lastClosingLines,
                recentTitle, recentLines);
    }

    public String objectiveLineOf(Season season) {
        String userTeamName = userTeamNameOf(season);
        SeasonObjective seasonObjective = seasonObjectiveOf(season, userTeamName);
        Optional<CupObjective> cupObjective = cupObjectiveOf(season, userTeamName);
        return cupObjective
                .map(objective -> describeHomeObjectiveWithCup(seasonObjective, objective))
                .orElseGet(() -> describeHomeObjective(seasonObjective));
    }

    private String userTeamNameOf(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        return season.league().userTeam()
                .orElseThrow(() -> new IllegalArgumentException("the season league has no user team"));
    }

    private SeasonObjective seasonObjectiveOf(Season season, String userTeamName) {
        return seasonObjectiveRule.objectiveOf(season.league(), userTeamName);
    }

    private Optional<CupObjective> cupObjectiveOf(Season season, String userTeamName) {
        return cupObjectiveRule.objectiveOf(season.league(), season.cup(), userTeamName);
    }

    private int roundedPointsOf(int tenths) {
        return (tenths + HALF_POINT_TENTHS) / TENTHS_PER_POINT;
    }

    private int maxPoints() {
        int maximumTenths = profile.scale().maximumTenths();
        return maximumTenths / TENTHS_PER_POINT;
    }

    private String describeTitle() {
        return messages.text(LeagueText.MANAGEMENT_TITLE);
    }

    private String describeValueLine(int valuePoints, int maxPoints) {
        return messages.text(LeagueText.MANAGEMENT_VALUE_LINE, valuePoints, maxPoints);
    }

    private String describeBand(ManagementApproval approval) {
        ApprovalBand band = profile.bandOf(approval.valueTenths());
        return messages.text(band);
    }

    private String describeObjective(SeasonObjective objective) {
        int targetPosition = objective.targetPosition();
        return messages.text(LeagueText.MANAGEMENT_OBJECTIVE_LINE, targetPosition);
    }

    private String describeObjectiveStatus(Season season, String userTeamName, SeasonObjective objective) {
        int roundsBeforeJudging = profile.standingsImpact().roundsBeforeJudging();
        boolean notJudgedYet = season.closedRoundCount() <= roundsBeforeJudging;
        if (notJudgedYet) {
            int firstJudgedRound = roundsBeforeJudging + 1;
            return messages.text(LeagueText.MANAGEMENT_OBJECTIVE_PENDING, firstJudgedRound);
        }
        int currentPosition = currentPositionOf(season, userTeamName);
        boolean targetReached = objective.isReachedBy(currentPosition);
        LeagueText statusText = objectiveStatusTextOf(season.isOver(), targetReached);
        return messages.text(statusText, currentPosition);
    }

    private LeagueText objectiveStatusTextOf(boolean seasonOver, boolean targetReached) {
        if (seasonOver) {
            return targetReached
                    ? LeagueText.MANAGEMENT_OBJECTIVE_REACHED_FINAL
                    : LeagueText.MANAGEMENT_OBJECTIVE_MISSED_FINAL;
        }
        return targetReached
                ? LeagueText.MANAGEMENT_OBJECTIVE_REACHED_NOW
                : LeagueText.MANAGEMENT_OBJECTIVE_MISSED_NOW;
    }

    private String describeCupObjective(CupObjective objective) {
        String targetName = describeCupTarget(objective);
        return messages.text(LeagueText.MANAGEMENT_CUP_OBJECTIVE_LINE, targetName);
    }

    private String describeCupStatus(Season season, String userTeamName, CupObjective objective) {
        OptionalInt reachedTurn = cupObjectiveRule.reachedTurnOf(season.cup(), userTeamName);
        if (reachedTurn.isEmpty()) {
            return messages.text(LeagueText.MANAGEMENT_CUP_RUNNING);
        }
        return describeEndedCup(objective, reachedTurn.getAsInt());
    }

    private String describeEndedCup(CupObjective objective, int reachedTurn) {
        int survivors = objective.survivorsAtStartOf(reachedTurn);
        String reachedName = describeSurvivors(survivors);
        ObjectiveVerdict verdict = objective.verdictOf(reachedTurn);
        String verdictText = messages.text(verdict);
        return messages.text(LeagueText.MANAGEMENT_CUP_ENDED, reachedName, verdictText);
    }

    private String describeHomeObjective(SeasonObjective objective) {
        int targetPosition = objective.targetPosition();
        return messages.text(LeagueText.HOME_OBJECTIVE_LINE, targetPosition);
    }

    private String describeHomeObjectiveWithCup(SeasonObjective seasonObjective, CupObjective cupObjective) {
        int targetPosition = seasonObjective.targetPosition();
        String cupTargetName = describeCupTarget(cupObjective);
        return messages.text(LeagueText.HOME_OBJECTIVE_WITH_CUP_LINE, targetPosition, cupTargetName);
    }

    private String describeCupTarget(CupObjective objective) {
        int targetTurn = objective.targetTurn();
        int survivors = objective.survivorsAtStartOf(targetTurn);
        return describeSurvivors(survivors);
    }

    private String describeSurvivors(int survivors) {
        if (survivors == SURVIVORS_OF_THE_WINNER) {
            return messages.text(LeagueText.MANAGEMENT_CUP_TARGET_WIN);
        }
        CupRoundName roundName = CupRoundName.forSurvivors(survivors);
        return messages.text(roundName, survivors);
    }

    private int currentPositionOf(Season season, String userTeamName) {
        League league = season.league();
        LeagueGroup group = groupOfTeam(league, userTeamName);
        Standings standings = standingsCalculator.calculate(season, group);
        StandingsRow userRow = rowOfTeam(standings, userTeamName);
        return userRow.position();
    }

    private LeagueGroup groupOfTeam(League league, String teamName) {
        return league.groups().stream()
                .filter(group -> group.teamNames().contains(teamName))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("no group of the league has the team " + teamName));
    }

    private StandingsRow rowOfTeam(Standings standings, String teamName) {
        return standings.rows().stream()
                .filter(row -> row.teamName().equals(teamName))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("the standings have no row for " + teamName));
    }

    private String describeLastClosingTitle(ManagementApproval approval) {
        if (!approval.lastClosingChanges().isEmpty()) {
            String total = describeSignedTenths(approval.lastClosingAppliedTenths());
            return messages.text(LeagueText.MANAGEMENT_LAST_CLOSING_TITLE, total);
        }
        if (!approval.recentChanges().isEmpty()) {
            return messages.text(LeagueText.MANAGEMENT_NO_CHANGE_IN_LAST_CLOSING);
        }
        return messages.text(LeagueText.MANAGEMENT_NO_REASON_YET);
    }

    private String describeRecentTitle() {
        return messages.text(LeagueText.MANAGEMENT_RECENT_TITLE);
    }

    private List<String> describeRecentChanges(ManagementApproval approval) {
        List<ApprovalChange> mostRecentFirst = new ArrayList<>(approval.recentChanges());
        Collections.reverse(mostRecentFirst);
        int kept = profile.scale().recentChangesKept();
        List<ApprovalChange> shown = mostRecentFirst.stream()
                .limit(kept)
                .toList();
        return describeChanges(shown);
    }

    private List<String> describeChanges(List<ApprovalChange> changes) {
        return changes.stream()
                .map(this::describeChange)
                .toList();
    }

    private String describeChange(ApprovalChange change) {
        Object[] reasonArguments = reasonArgumentsOf(change);
        String reasonText = messages.text(change.reason(), reasonArguments);
        String deltaText = describeSignedTenths(change.deltaTenths());
        return messages.text(LeagueText.MANAGEMENT_CHANGE_LINE, reasonText, deltaText);
    }

    private Object[] reasonArgumentsOf(ApprovalChange change) {
        if (CUP_TARGET_REASONS.contains(change.reason())) {
            return change.arguments().stream()
                    .map(this::describeSurvivorsArgument)
                    .toArray();
        }
        if (GOALKEEPER_REASONS.contains(change.reason())) {
            return withConcededPer90Written(change.arguments());
        }
        return change.arguments().toArray();
    }

    private Object[] withConcededPer90Written(List<String> arguments) {
        String hundredthsText = arguments.get(CONCEDED_PER_90_ARGUMENT);
        int hundredths = Integer.parseInt(hundredthsText);
        String concededPer90 = hundredthsFormatter.format(hundredths);
        List<String> written = new ArrayList<>(arguments);
        written.set(CONCEDED_PER_90_ARGUMENT, concededPer90);
        return written.toArray();
    }

    private String describeSurvivorsArgument(String survivorsText) {
        int survivors = Integer.parseInt(survivorsText);
        return describeSurvivors(survivors);
    }

    private String describeSignedTenths(int tenths) {
        int magnitude = Math.abs(tenths);
        int wholePoints = magnitude / TENTHS_PER_POINT;
        int decimalTenths = magnitude % TENTHS_PER_POINT;
        LeagueText sign = tenths < 0 ? LeagueText.MANAGEMENT_DROP_TENTHS : LeagueText.MANAGEMENT_RISE_TENTHS;
        return messages.text(sign, wholePoints, decimalTenths);
    }
}

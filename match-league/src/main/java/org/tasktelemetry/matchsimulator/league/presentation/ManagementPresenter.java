package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.management.ApprovalBand;
import org.tasktelemetry.matchsimulator.league.management.ApprovalChange;
import org.tasktelemetry.matchsimulator.league.management.ExpectedPositionRanker;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile;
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

    private final UserMessages messages;
    private final ManagementProfile profile;
    private final ExpectedPositionRanker positionRanker;
    private final StandingsCalculator standingsCalculator;

    public ManagementPresenter(
            UserMessages leagueMessages,
            ManagementProfile profile,
            ExpectedPositionRanker positionRanker,
            StandingsCalculator standingsCalculator) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.profile = Objects.requireNonNull(profile, "management profile must not be null");
        this.positionRanker = Objects.requireNonNull(positionRanker, "expected position ranker must not be null");
        this.standingsCalculator = Objects.requireNonNull(standingsCalculator,
                "standings calculator must not be null");
    }

    public static ManagementPresenter standard(UserMessages leagueMessages) {
        ManagementProfile profile = ManagementProfile.defaults();
        ExpectedPositionRanker positionRanker = ExpectedPositionRanker.standard();
        StandingsCalculator standingsCalculator = new StandingsCalculator();
        return new ManagementPresenter(leagueMessages, profile, positionRanker, standingsCalculator);
    }

    public ManagementView viewOf(Season season) {
        String userTeamName = userTeamNameOf(season);
        ManagementApproval approval = season.managementApproval();
        int valuePoints = roundedPointsOf(approval.valueTenths());
        int maxPoints = maxPoints();
        String title = describeTitle();
        String valueLine = describeValueLine(valuePoints, maxPoints);
        String bandLine = describeBand(approval);
        String expectationLine = describeExpectation(season, userTeamName);
        String lastClosingTitle = describeLastClosingTitle(approval);
        List<String> lastClosingLines = describeChanges(approval.lastClosingChanges());
        String recentTitle = describeRecentTitle();
        List<String> recentLines = describeRecentChanges(approval);
        return new ManagementView(title, valueLine, valuePoints, maxPoints, bandLine, expectationLine,
                lastClosingTitle, lastClosingLines, recentTitle, recentLines);
    }

    private String userTeamNameOf(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        return season.league().userTeam()
                .orElseThrow(() -> new IllegalArgumentException("the season league has no user team"));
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

    private String describeExpectation(Season season, String userTeamName) {
        int roundsBeforeJudging = profile.standingsImpact().roundsBeforeJudging();
        boolean notJudgedYet = season.closedRoundCount() <= roundsBeforeJudging;
        if (notJudgedYet) {
            return messages.text(LeagueText.MANAGEMENT_EXPECTATION_PENDING);
        }
        int expectedPosition = positionRanker.expectedPositionOf(season.league(), userTeamName);
        int currentPosition = currentPositionOf(season, userTeamName);
        return messages.text(LeagueText.MANAGEMENT_EXPECTATION_LINE, expectedPosition, currentPosition);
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
        Object[] reasonArguments = change.arguments().toArray();
        String reasonText = messages.text(change.reason(), reasonArguments);
        String deltaText = describeSignedTenths(change.deltaTenths());
        return messages.text(LeagueText.MANAGEMENT_CHANGE_LINE, reasonText, deltaText);
    }

    private String describeSignedTenths(int tenths) {
        int magnitude = Math.abs(tenths);
        int wholePoints = magnitude / TENTHS_PER_POINT;
        int decimalTenths = magnitude % TENTHS_PER_POINT;
        LeagueText sign = tenths < 0 ? LeagueText.MANAGEMENT_DROP_TENTHS : LeagueText.MANAGEMENT_RISE_TENTHS;
        return messages.text(sign, wholePoints, decimalTenths);
    }
}

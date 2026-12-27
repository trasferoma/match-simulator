package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.league.history.GroupTable;
import org.tasktelemetry.matchsimulator.league.history.SeasonHistory;
import org.tasktelemetry.matchsimulator.league.history.SeasonHonours;
import org.tasktelemetry.matchsimulator.league.history.SeasonRecord;
import org.tasktelemetry.matchsimulator.league.history.UserSeasonOutcome;
import org.tasktelemetry.matchsimulator.league.leaders.GoalkeeperRow;
import org.tasktelemetry.matchsimulator.league.leaders.GroupPodium;
import org.tasktelemetry.matchsimulator.league.leaders.ScorerRow;
import org.tasktelemetry.matchsimulator.league.transition.CupSummary;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class SeasonHistoryPresenter {

    private static final String NO_TEXT = "";
    private static final int FIRST_POSITION = 1;

    private final HundredthsFormatter hundredthsFormatter = new HundredthsFormatter();
    private final UserMessages messages;
    private final SeasonProgressPresenter seasonProgress;

    public SeasonHistoryPresenter(UserMessages leagueMessages, SeasonProgressPresenter progress) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.seasonProgress = Objects.requireNonNull(progress, "season progress presenter must not be null");
    }

    public SeasonHistoryView viewOf(SeasonHistory history, String userTeamName) {
        String title = messages.text(LeagueText.HISTORY_TITLE);
        String emptyText = messages.text(LeagueText.HISTORY_EMPTY);
        List<SeasonRecord> mostRecentFirst = history.records().reversed();
        List<SeasonHistoryLineView> lines = mostRecentFirst.stream()
                .flatMap(record -> describeSeasonOfTheUser(record, userTeamName))
                .toList();
        return new SeasonHistoryView(title, emptyText, lines);
    }

    public List<String> placementLinesOf(SeasonHistory history, String teamName) {
        List<SeasonRecord> mostRecentFirst = history.records().reversed();
        return mostRecentFirst.stream()
                .flatMap(record -> describePlacement(record, teamName))
                .toList();
    }

    private Stream<SeasonHistoryLineView> describeSeasonOfTheUser(SeasonRecord record, String userTeamName) {
        Optional<SeasonHistoryLineView> line = record.userOutcome()
                .map(outcome -> describeRecord(record, outcome))
                .or(() -> describeSeasonBeforeTheTakeover(record, userTeamName));
        return line.stream();
    }

    private Optional<SeasonHistoryLineView> describeSeasonBeforeTheTakeover(SeasonRecord record, String teamName) {
        return tableOf(record, teamName)
                .map(table -> describeTeamSeason(record, table, teamName));
    }

    private SeasonHistoryLineView describeTeamSeason(SeasonRecord record, GroupTable table, String teamName) {
        String division = describeDivision(table.division());
        int position = positionOf(table, teamName);
        String seasonLine = describeSeasonLine(record.seasonNumber(), division, position);
        String cupLine = describeArchivedCupLine(record.honours(), teamName);
        return new SeasonHistoryLineView(seasonLine, cupLine);
    }

    private Stream<String> describePlacement(SeasonRecord record, String teamName) {
        Optional<String> line = tableOf(record, teamName)
                .map(table -> describePlacementWithCup(record, table, teamName));
        return line.stream();
    }

    private String describePlacementWithCup(SeasonRecord record, GroupTable table, String teamName) {
        SeasonHonours honours = record.honours();
        String title = titleOf(table, honours);
        int position = positionOf(table, teamName);
        String placement = describeSeasonLine(record.seasonNumber(), title, position);
        String cupLine = describeArchivedCupLine(honours, teamName);
        if (cupLine.isEmpty()) {
            return placement;
        }
        return messages.text(LeagueText.PLACEMENT_WITH_CUP_LINE, placement, cupLine);
    }

    private Optional<GroupTable> tableOf(SeasonRecord record, String teamName) {
        SeasonHonours honours = record.honours();
        return honours.tables().stream()
                .filter(table -> table.teamsInFinishingOrder().contains(teamName))
                .findFirst();
    }

    private int positionOf(GroupTable table, String teamName) {
        return table.teamsInFinishingOrder().indexOf(teamName) + FIRST_POSITION;
    }

    private String describeArchivedCupLine(SeasonHonours honours, String teamName) {
        Optional<CupSummary> cup = honours.cupResultOf(teamName);
        return cup.map(seasonProgress::cupResultLineOf)
                .orElse(NO_TEXT);
    }

    private String titleOf(GroupTable table, SeasonHonours honours) {
        String division = table.division();
        long groupsInDivision = honours.tables().stream()
                .filter(other -> other.division().equals(division))
                .count();
        boolean divisionHasOneGroup = groupsInDivision == 1;
        if (divisionHasOneGroup) {
            return describeDivision(division);
        }
        return messages.text(LeagueText.GROUP_TITLE, division, table.groupIndex());
    }

    private String describeDivision(String division) {
        return messages.text(LeagueText.DIVISION_TITLE, division);
    }

    private SeasonHistoryLineView describeRecord(SeasonRecord record, UserSeasonOutcome outcome) {
        String division = describeDivision(outcome.division());
        String seasonLine = describeSeasonLine(record.seasonNumber(), division, outcome.finalPosition());
        String cupLine = describeCupLine(outcome);
        Optional<GroupPodium> podium = podiumOfTheUserSeries(record, outcome);
        String scorersLine = podium.map(this::describeScorersLine).orElse(NO_TEXT);
        String goalkeepersLine = podium.map(this::describeGoalkeepersLine).orElse(NO_TEXT);
        return new SeasonHistoryLineView(seasonLine, cupLine, scorersLine, goalkeepersLine);
    }

    private Optional<GroupPodium> podiumOfTheUserSeries(SeasonRecord record, UserSeasonOutcome outcome) {
        String division = outcome.division();
        return record.podiums().groups().stream()
                .filter(group -> group.division().equals(division))
                .findFirst();
    }

    private String describeScorersLine(GroupPodium podium) {
        List<ScorerRow> scorers = podium.scorers();
        if (scorers.isEmpty()) {
            return NO_TEXT;
        }
        ScorerRow leader = scorers.getFirst();
        String player = leader.player().playerName();
        String team = leader.player().teamName();
        return messages.text(LeagueText.HISTORY_SCORERS_LINE, player, team, leader.goals());
    }

    private String describeGoalkeepersLine(GroupPodium podium) {
        List<GoalkeeperRow> goalkeepers = podium.goalkeepers();
        if (goalkeepers.isEmpty()) {
            return NO_TEXT;
        }
        GoalkeeperRow best = goalkeepers.getFirst();
        String player = best.player().playerName();
        String team = best.player().teamName();
        String concededPer90 = hundredthsFormatter.format(best.concededPer90Hundredths());
        return messages.text(LeagueText.HISTORY_GOALKEEPERS_LINE, player, team, concededPer90);
    }

    private String describeSeasonLine(int seasonNumber, String divisionTitle, int position) {
        return messages.text(LeagueText.HISTORY_SEASON_LINE, seasonNumber, divisionTitle, position);
    }

    private String describeCupLine(UserSeasonOutcome outcome) {
        CupSummary cup = outcome.cup();
        return seasonProgress.cupResultLineOf(cup);
    }
}

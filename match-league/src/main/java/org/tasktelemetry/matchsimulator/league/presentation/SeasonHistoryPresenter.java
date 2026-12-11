package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.history.SeasonHistory;
import org.tasktelemetry.matchsimulator.league.history.SeasonRecord;
import org.tasktelemetry.matchsimulator.league.history.UserSeasonOutcome;
import org.tasktelemetry.matchsimulator.league.leaders.GoalkeeperRow;
import org.tasktelemetry.matchsimulator.league.leaders.GroupPodium;
import org.tasktelemetry.matchsimulator.league.leaders.ScorerRow;
import org.tasktelemetry.matchsimulator.league.transition.CupSummary;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class SeasonHistoryPresenter {

    private static final String NO_TEXT = "";

    private final HundredthsFormatter hundredthsFormatter = new HundredthsFormatter();
    private final UserMessages messages;
    private final SeasonProgressPresenter seasonProgress;

    public SeasonHistoryPresenter(UserMessages leagueMessages, SeasonProgressPresenter progress) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.seasonProgress = Objects.requireNonNull(progress, "season progress presenter must not be null");
    }

    public SeasonHistoryView viewOf(SeasonHistory history) {
        String title = messages.text(LeagueText.HISTORY_TITLE);
        String emptyText = messages.text(LeagueText.HISTORY_EMPTY);
        List<SeasonRecord> mostRecentFirst = history.records().reversed();
        List<SeasonHistoryLineView> lines = mostRecentFirst.stream()
                .map(this::describeRecord)
                .toList();
        return new SeasonHistoryView(title, emptyText, lines);
    }

    private SeasonHistoryLineView describeRecord(SeasonRecord record) {
        String seasonLine = describeSeasonLine(record);
        String cupLine = describeCupLine(record);
        Optional<GroupPodium> podium = podiumOfTheUserSeries(record);
        String scorersLine = podium.map(this::describeScorersLine).orElse(NO_TEXT);
        String goalkeepersLine = podium.map(this::describeGoalkeepersLine).orElse(NO_TEXT);
        return new SeasonHistoryLineView(seasonLine, cupLine, scorersLine, goalkeepersLine);
    }

    private Optional<GroupPodium> podiumOfTheUserSeries(SeasonRecord record) {
        Optional<UserSeasonOutcome> outcome = record.userOutcome();
        if (outcome.isEmpty()) {
            return Optional.empty();
        }
        String division = outcome.get().division();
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

    private String describeSeasonLine(SeasonRecord record) {
        int seasonNumber = record.seasonNumber();
        Optional<UserSeasonOutcome> outcome = record.userOutcome();
        if (outcome.isEmpty()) {
            return messages.text(LeagueText.HISTORY_SEASON_ONLY_LINE, seasonNumber);
        }
        UserSeasonOutcome userOutcome = outcome.get();
        String division = messages.text(LeagueText.DIVISION_TITLE, userOutcome.division());
        return messages.text(LeagueText.HISTORY_SEASON_LINE, seasonNumber, division, userOutcome.finalPosition());
    }

    private String describeCupLine(SeasonRecord record) {
        Optional<UserSeasonOutcome> outcome = record.userOutcome();
        if (outcome.isEmpty()) {
            return NO_TEXT;
        }
        UserSeasonOutcome userOutcome = outcome.get();
        CupSummary cup = userOutcome.cup();
        return seasonProgress.cupResultLineOf(cup);
    }
}

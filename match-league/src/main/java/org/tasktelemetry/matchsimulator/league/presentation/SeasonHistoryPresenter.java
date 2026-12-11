package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.history.SeasonHistory;
import org.tasktelemetry.matchsimulator.league.history.SeasonRecord;
import org.tasktelemetry.matchsimulator.league.history.UserSeasonOutcome;
import org.tasktelemetry.matchsimulator.league.transition.CupSummary;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class SeasonHistoryPresenter {

    private static final String NO_TEXT = "";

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
        return new SeasonHistoryLineView(seasonLine, cupLine);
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

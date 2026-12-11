package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.history.SeasonHistory;
import org.tasktelemetry.matchsimulator.league.history.SeasonRecord;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class PastRatingsPresenter {

    private static final int TENTHS_PER_POINT = 10;

    private final UserMessages messages;

    public PastRatingsPresenter(UserMessages leagueMessages) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
    }

    public PastRatingsView viewOf(SeasonHistory history, String teamName, String playerName) {
        PlayerKey key = new PlayerKey(teamName, playerName);
        List<SeasonRecord> mostRecentFirst = history.records().reversed();
        List<String> lines = mostRecentFirst.stream()
                .map(record -> describeSeason(record, key))
                .flatMap(Optional::stream)
                .toList();
        if (lines.isEmpty()) {
            return PastRatingsView.none();
        }
        String title = messages.text(LeagueText.PAST_RATINGS_TITLE);
        return new PastRatingsView(title, lines);
    }

    private Optional<String> describeSeason(SeasonRecord record, PlayerKey key) {
        Optional<SeasonPerformance> performance = record.ratings().performanceOf(key);
        return performance.map(found -> describePerformance(record.seasonNumber(), found));
    }

    private String describePerformance(int seasonNumber, SeasonPerformance performance) {
        int averageTenths = performance.averageTenths();
        int wholePoints = averageTenths / TENTHS_PER_POINT;
        int tenths = averageTenths % TENTHS_PER_POINT;
        int matches = performance.matches();
        LeagueText line = matches == 1 ? LeagueText.PAST_RATING_LINE_ONE_MATCH
                : LeagueText.PAST_RATING_LINE_MANY_MATCHES;
        return messages.text(line, seasonNumber, wholePoints, tenths, matches);
    }
}

package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.records.BrokenRecord;
import org.tasktelemetry.matchsimulator.league.records.RecordKey;
import org.tasktelemetry.matchsimulator.league.records.RecordMark;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class RecordNewsPresenter {

    private final UserMessages messages;
    private final RecordBoardPresenter board;

    public RecordNewsPresenter(UserMessages leagueMessages, RecordBoardPresenter boardPresenter) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.board = Objects.requireNonNull(boardPresenter, "record board presenter must not be null");
    }

    public Optional<RecordNewsView> viewOf(List<BrokenRecord> broken) {
        Objects.requireNonNull(broken, "broken records must not be null");
        if (broken.isEmpty()) {
            return Optional.empty();
        }
        String title = messages.text(LeagueText.RECORD_NEWS_TITLE);
        List<RecordNewsGroupView> groups = board.sections().stream()
                .map(section -> describeGroup(section, broken))
                .filter(group -> !group.lines().isEmpty())
                .toList();
        RecordNewsView view = new RecordNewsView(title, groups);
        return Optional.of(view);
    }

    private RecordNewsGroupView describeGroup(RecordBoardPresenter.Section section, List<BrokenRecord> broken) {
        List<RecordNewsLineView> lines = broken.stream()
                .filter(record -> section.keys().contains(record.key()))
                .map(this::describeLine)
                .toList();
        return new RecordNewsGroupView(section.title(), lines);
    }

    private RecordNewsLineView describeLine(BrokenRecord record) {
        RecordKey key = record.key();
        RecordMark current = record.current();
        String name = board.nameOf(key);
        String value = board.describeValue(key, current.value());
        String holder = board.describeHolder(current.holder());
        String previous = describePrevious(key, record.previous());
        return new RecordNewsLineView(name, value, holder, previous);
    }

    private String describePrevious(RecordKey key, RecordMark previous) {
        String value = board.describeValue(key, previous.value());
        String holder = board.describeHolder(previous.holder());
        return messages.text(LeagueText.RECORD_PREVIOUS_LINE, value, holder);
    }
}

package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.records.CareerTotals;
import org.tasktelemetry.matchsimulator.league.records.MatchReference;
import org.tasktelemetry.matchsimulator.league.records.RecordBook;
import org.tasktelemetry.matchsimulator.league.records.RecordGroup;
import org.tasktelemetry.matchsimulator.league.records.RecordHolder;
import org.tasktelemetry.matchsimulator.league.records.RecordKey;
import org.tasktelemetry.matchsimulator.league.records.RecordKind;
import org.tasktelemetry.matchsimulator.league.records.RecordMark;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class RecordBoardPresenter {

    private static final String NO_TEXT = "";
    private static final RecordBookResetView NO_RESET = null;

    private final UserMessages messages;
    private final List<String> divisions;
    private final RecordValueFormatter valueFormatter;

    public RecordBoardPresenter(UserMessages leagueMessages, List<String> divisionCodes,
            RecordValueFormatter formatter) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        Objects.requireNonNull(divisionCodes, "division codes must not be null");
        this.divisions = List.copyOf(divisionCodes);
        this.valueFormatter = Objects.requireNonNull(formatter, "record value formatter must not be null");
    }

    public static RecordBoardPresenter standard(UserMessages leagueMessages) {
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        List<String> divisionCodes = leagueProfile.divisions().stream()
                .map(DivisionProfile::code)
                .toList();
        RecordValueFormatter formatter = new RecordValueFormatter(leagueMessages);
        return new RecordBoardPresenter(leagueMessages, divisionCodes, formatter);
    }

    public RecordBoardView viewOf(RecordBook book, RecordBookStatus status, CareerTotals currentTotals) {
        Objects.requireNonNull(book, "record book must not be null");
        Objects.requireNonNull(status, "record book status must not be null");
        Objects.requireNonNull(currentTotals, "current career totals must not be null");
        String title = messages.text(LeagueText.RECORD_BOARD_TITLE);
        String notice = describeNotice(status);
        RecordBookResetView resetOffer = offerResetFor(status);
        List<RecordBoardGroupView> groups = sections().stream()
                .map(section -> describeGroup(section, book, currentTotals))
                .toList();
        return new RecordBoardView(title, notice, resetOffer, groups);
    }

    List<Section> sections() {
        return Arrays.stream(RecordGroup.values())
                .flatMap(this::sectionsOf)
                .toList();
    }

    String nameOf(RecordKey key) {
        String divisionTitle = divisionTitleOf(key.division());
        return messages.text(key.kind(), divisionTitle);
    }

    String describeValue(RecordKey key, int value) {
        return valueFormatter.format(key.kind().unit(), value);
    }

    String describeHolder(RecordHolder holder) {
        Optional<MatchReference> match = holder.match();
        return match
                .map(reference -> describeMatchHolder(holder, reference))
                .orElseGet(() -> describeClubHolder(holder));
    }

    private Stream<Section> sectionsOf(RecordGroup group) {
        if (group == RecordGroup.SEASON) {
            return divisions.stream()
                    .map(this::seasonSectionOf);
        }
        Section section = sectionOf(group);
        return Stream.of(section);
    }

    private Section sectionOf(RecordGroup group) {
        String title = messages.text(group);
        List<RecordKey> keys = kindsOf(group)
                .flatMap(this::keysOf)
                .toList();
        return new Section(title, keys);
    }

    private Section seasonSectionOf(String division) {
        String divisionTitle = divisionTitleOf(division);
        String title = messages.text(RecordGroup.SEASON, divisionTitle);
        List<RecordKey> keys = kindsOf(RecordGroup.SEASON)
                .map(kind -> new RecordKey(kind, division))
                .toList();
        return new Section(title, keys);
    }

    private Stream<RecordKind> kindsOf(RecordGroup group) {
        return Arrays.stream(RecordKind.values())
                .filter(kind -> kind.group() == group);
    }

    private Stream<RecordKey> keysOf(RecordKind kind) {
        if (kind.separatedByDivision()) {
            return divisions.stream()
                    .map(division -> new RecordKey(kind, division));
        }
        RecordKey undivided = RecordKey.of(kind);
        return Stream.of(undivided);
    }

    private String divisionTitleOf(String division) {
        return messages.text(LeagueText.DIVISION_TITLE, division);
    }

    private RecordBoardGroupView describeGroup(Section section, RecordBook book, CareerTotals currentTotals) {
        List<RecordLineView> lines = section.keys().stream()
                .map(key -> describeLine(key, book, currentTotals))
                .toList();
        return new RecordBoardGroupView(section.title(), lines);
    }

    private RecordLineView describeLine(RecordKey key, RecordBook book, CareerTotals currentTotals) {
        String name = nameOf(key);
        Optional<RecordMark> mark = book.markOf(key);
        String value = mark
                .map(written -> describeValue(key, written.value()))
                .orElseGet(() -> messages.text(LeagueText.RECORD_NOT_SET));
        String holder = mark
                .map(written -> describeHolder(written.holder()))
                .orElse(NO_TEXT);
        String current = describeCurrentTotal(key, currentTotals);
        return new RecordLineView(name, value, holder, current);
    }

    private String describeCurrentTotal(RecordKey key, CareerTotals currentTotals) {
        if (key.kind().group() != RecordGroup.CAREER_TOTAL) {
            return NO_TEXT;
        }
        int total = currentTotals.valueOf(key);
        return describeValue(key, total);
    }

    private String describeClubHolder(RecordHolder holder) {
        if (holder.playerName().isEmpty()) {
            return messages.text(LeagueText.RECORD_HOLDER_LINE, holder.teamName(), holder.seasonNumber());
        }
        return messages.text(LeagueText.RECORD_PLAYER_HOLDER_LINE, holder.teamName(), holder.seasonNumber(),
                holder.playerName());
    }

    private String describeMatchHolder(RecordHolder holder, MatchReference reference) {
        String competition = messages.text(reference.competition());
        return messages.text(LeagueText.RECORD_MATCH_HOLDER_LINE, holder.teamName(), holder.seasonNumber(),
                reference.opponent(), reference.goalsFor(), reference.goalsAgainst(), competition);
    }

    private String describeNotice(RecordBookStatus status) {
        return switch (status) {
            case READABLE -> NO_TEXT;
            case UNREADABLE -> messages.text(LeagueText.RECORD_NOTICE_UNREADABLE);
            case NOT_SAVED -> messages.text(LeagueText.RECORD_NOTICE_NOT_SAVED);
        };
    }

    private RecordBookResetView offerResetFor(RecordBookStatus status) {
        if (status != RecordBookStatus.UNREADABLE) {
            return NO_RESET;
        }
        String buttonLabel = messages.text(LeagueText.RECORD_RESET_BUTTON);
        String question = messages.text(LeagueText.RECORD_RESET_QUESTION);
        String confirmLabel = messages.text(LeagueText.RECORD_RESET_CONFIRM);
        String cancelLabel = messages.text(LeagueText.RECORD_RESET_CANCEL);
        return new RecordBookResetView(buttonLabel, question, confirmLabel, cancelLabel);
    }

    record Section(String title, List<RecordKey> keys) {
    }
}

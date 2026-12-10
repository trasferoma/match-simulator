package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.CupDecision;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class CupBoardPresenter {

    private static final String NO_TEXT = "";
    private static final int BRACKET_FIELD_SIZE = 16;
    private static final int BRACKET_COLUMNS = Integer.numberOfTrailingZeros(BRACKET_FIELD_SIZE);
    private static final CupBracketSlotView EMPTY_SLOT = new CupBracketSlotView.Empty();

    private final UserMessages messages;
    private final CupBracketArranger arranger;

    public CupBoardPresenter(UserMessages leagueMessages, CupBracketArranger arranger) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.arranger = Objects.requireNonNull(arranger, "cup bracket arranger must not be null");
    }

    public static CupBoardPresenter standard(UserMessages leagueMessages) {
        CupBracketArranger arranger = new CupBracketArranger();
        return new CupBoardPresenter(leagueMessages, arranger);
    }

    public Optional<CupBoardView> boardOf(Cup cup, String userTeamName) {
        Objects.requireNonNull(cup, "cup must not be null");
        Objects.requireNonNull(userTeamName, "user team name must not be null");
        if (!cup.isScheduled()) {
            return Optional.empty();
        }
        CupBoardView board = describeBoard(cup, userTeamName);
        return Optional.of(board);
    }

    private CupBoardView describeBoard(Cup cup, String userTeamName) {
        String title = describeBoardTitle();
        String turnsTitle = describeTurnsTitle();
        String bracketTitle = describeBracketTitle();
        CupViewMode mode = viewModeOf(cup);
        List<CupTurnView> turns = describeTurns(cup, userTeamName);
        List<CupBracketColumnView> bracketColumns = describeBracketColumns(cup, mode, userTeamName);
        return new CupBoardView(title, turnsTitle, bracketTitle, mode, turns, bracketColumns);
    }

    private String describeBoardTitle() {
        return messages.text(LeagueText.CUP_TITLE);
    }

    private String describeTurnsTitle() {
        return messages.text(LeagueText.CUP_TURNS_TITLE);
    }

    private String describeBracketTitle() {
        return messages.text(LeagueText.CUP_BRACKET_TITLE);
    }

    private CupViewMode viewModeOf(Cup cup) {
        boolean reachedRoundOfSixteen = cup.closedTurns().stream()
                .anyMatch(this::isRoundOfSixteen);
        return reachedRoundOfSixteen ? CupViewMode.BRACKET : CupViewMode.TABLE;
    }

    private boolean isRoundOfSixteen(CupTurnResult turn) {
        boolean hasSixteenTeams = turn.survivorsAtStart() == BRACKET_FIELD_SIZE;
        return hasSixteenTeams && turn.byes().isEmpty();
    }

    private List<CupTurnView> describeTurns(Cup cup, String userTeamName) {
        return cup.closedTurns().stream()
                .map(turn -> describeTurn(turn, userTeamName))
                .toList();
    }

    private CupTurnView describeTurn(CupTurnResult turn, String userTeamName) {
        int survivorsAtStart = turn.survivorsAtStart();
        String name = describeRound(survivorsAtStart);
        List<CupTieView> ties = describeTies(turn, userTeamName);
        String byesLabel = describeByesLabel(turn.byes());
        boolean userResting = isResting(userTeamName, turn);
        return new CupTurnView(name, ties, byesLabel, turn.byes(), userResting);
    }

    private List<CupTieView> describeTies(CupTurnResult turn, String userTeamName) {
        return turn.ties().stream()
                .map(tie -> describeTie(tie, userTeamName))
                .toList();
    }

    private boolean isResting(String team, CupTurnResult turn) {
        return turn.byes().contains(team);
    }

    private CupTieView describeTie(CupTie tie, String userTeamName) {
        boolean userTie = tie.home().equals(userTeamName) || tie.away().equals(userTeamName);
        String shootoutLine = describeShootout(tie);
        return new CupTieView(tie.home(), tie.away(), tie.homeGoals(), tie.awayGoals(), shootoutLine, tie.winner(),
                userTie);
    }

    private String describeShootout(CupTie tie) {
        if (tie.decision() != CupDecision.PENALTIES) {
            return NO_TEXT;
        }
        return messages.text(LeagueText.CUP_SHOOTOUT_LINE, tie.homeShootoutGoals(), tie.awayShootoutGoals());
    }

    private String describeByesLabel(List<String> byes) {
        if (byes.isEmpty()) {
            return NO_TEXT;
        }
        return messages.text(LeagueText.CUP_BYES_LINE);
    }

    private String describeRound(int survivors) {
        CupRoundName roundName = CupRoundName.forSurvivors(survivors);
        return messages.text(roundName, survivors);
    }

    private List<CupBracketColumnView> describeBracketColumns(Cup cup, CupViewMode mode, String userTeamName) {
        if (mode == CupViewMode.TABLE) {
            return List.of();
        }
        List<CupTurnResult> turnsFromRoundOfSixteen = turnsFromRoundOfSixteenOf(cup);
        List<List<CupTie>> arrangedTies = arrangeBracketTies(turnsFromRoundOfSixteen);
        return describeColumns(arrangedTies, userTeamName);
    }

    private List<List<CupTie>> arrangeBracketTies(List<CupTurnResult> turns) {
        return arranger.arrange(turns);
    }

    private List<CupBracketColumnView> describeColumns(List<List<CupTie>> arrangedTies, String userTeamName) {
        return IntStream.range(0, BRACKET_COLUMNS)
                .mapToObj(column -> describeColumn(column, arrangedTies, userTeamName))
                .toList();
    }

    private List<CupTurnResult> turnsFromRoundOfSixteenOf(Cup cup) {
        return cup.closedTurns().stream()
                .dropWhile(turn -> !isRoundOfSixteen(turn))
                .toList();
    }

    private CupBracketColumnView describeColumn(int column, List<List<CupTie>> arrangedTies, String userTeamName) {
        int survivors = BRACKET_FIELD_SIZE >> column;
        int slotCount = survivors / 2;
        String name = describeRound(survivors);
        List<CupTie> playedTies = column < arrangedTies.size() ? arrangedTies.get(column) : List.of();
        List<CupBracketSlotView> slots = describeSlots(playedTies, slotCount, userTeamName);
        return new CupBracketColumnView(name, slots);
    }

    private List<CupBracketSlotView> describeSlots(List<CupTie> playedTies, int slotCount, String userTeamName) {
        Stream<CupBracketSlotView> played = playedTies.stream()
                .map(tie -> describePlayedSlot(tie, userTeamName));
        int emptyCount = slotCount - playedTies.size();
        Stream<CupBracketSlotView> empty = Collections.nCopies(emptyCount, EMPTY_SLOT).stream();
        return Stream.concat(played, empty).toList();
    }

    private CupBracketSlotView describePlayedSlot(CupTie tie, String userTeamName) {
        CupTieView tieView = describeTie(tie, userTeamName);
        return new CupBracketSlotView.Played(tieView);
    }
}

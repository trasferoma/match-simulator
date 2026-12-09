package org.tasktelemetry.matchsimulator.dugout;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.coach.human.PlannedMoves;
import org.tasktelemetry.matchsimulator.coach.human.PlayerStatus;
import org.tasktelemetry.matchsimulator.coach.human.ProjectedLineup;
import org.tasktelemetry.matchsimulator.coach.human.SheetPlayer;
import org.tasktelemetry.matchsimulator.coach.human.TeamSheet;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention;
import org.tasktelemetry.matchsimulator.engine.intervention.InterventionResult;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class DugoutPresenter {

    private static final String LIST_SEPARATOR = ", ";
    private static final String NO_TEXT = "";
    private static final StarRater WHOLE_SCALE_STAR_RATER = new StarRater();

    private final UserMessages messages;
    private final String coachName;
    private final MoveWording wording;
    private final RoleWording roleWording;
    private final StarRater starRater;

    public DugoutPresenter(UserMessages messages, String coachName) {
        this(messages, coachName, WHOLE_SCALE_STAR_RATER);
    }

    public DugoutPresenter(UserMessages messages, String coachName, StarRater starRater) {
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.coachName = Objects.requireNonNull(coachName, "coach name must not be null");
        this.starRater = Objects.requireNonNull(starRater, "star rater must not be null");
        this.wording = new MoveWording(messages);
        this.roleWording = new RoleWording(messages);
    }

    public static DugoutPresenter italian(String coachName) {
        return italian(coachName, WHOLE_SCALE_STAR_RATER);
    }

    public static DugoutPresenter italian(String coachName, StarRater starRater) {
        UserMessages italian = UserMessages.italian();
        return new DugoutPresenter(italian, coachName, starRater);
    }

    public DugoutDesk deskFor(TeamSheet sheet, PlannedMoves moves) {
        Objects.requireNonNull(sheet, "team sheet must not be null");
        Objects.requireNonNull(moves, "planned moves must not be null");
        return new DugoutDesk(sheet, moves, this, wording);
    }

    public List<String> outcomeLines(List<Intervention> moves, List<InterventionResult> results) {
        if (moves.size() != results.size()) {
            throw new IllegalArgumentException("moves and results must have the same size, were " + moves.size()
                    + " and " + results.size());
        }
        return IntStream.range(0, moves.size())
                .mapToObj(index -> wording.outcomeLine(moves.get(index), results.get(index)))
                .toList();
    }

    DugoutView viewOf(TeamSheet sheet, PlannedMoves moves) {
        List<String> header = describeHeader(sheet, moves);
        List<SheetPlayer> projectedPlayers = projectedPlayersOf(moves);
        List<RosterSection> sections = describeSections(sheet, projectedPlayers);
        List<String> plannedMoves = describePlannedMoves(moves);
        List<FormationChoice> formationChoices = offerFormations(moves);
        List<StyleChoice> styleChoices = offerStyles();
        return new DugoutView(header, sections, plannedMoves, formationChoices, styleChoices);
    }

    private List<SheetPlayer> projectedPlayersOf(PlannedMoves moves) {
        ProjectedLineup projected = moves.projectedLineup();
        return projected.players();
    }

    List<FormationChoice> offerFormations(PlannedMoves moves) {
        Deployment resulting = moves.resultingDeployment();
        List<Deployment> available = moves.availableFormations();
        return available.stream()
                .filter(formation -> !formation.equals(resulting))
                .map(this::describeFormationChoice)
                .toList();
    }

    private List<StyleChoice> offerStyles() {
        return Stream.of(PlayStyle.values())
                .map(this::describeStyleChoice)
                .toList();
    }

    private FormationChoice describeFormationChoice(Deployment formation) {
        return new FormationChoice(formation, formation.label());
    }

    private StyleChoice describeStyleChoice(PlayStyle style) {
        String label = messages.text(style);
        return new StyleChoice(style, label);
    }

    private List<String> describeHeader(TeamSheet sheet, PlannedMoves moves) {
        String title = describeTitle(sheet);
        String styleAndFormation = describeStyleAndFormation(sheet);
        String availableFormations = describeAvailableFormations(moves);
        return List.of(title, styleAndFormation, availableFormations);
    }

    private String describeTitle(TeamSheet sheet) {
        String minute = sheet.time().display();
        String score = describeScore(sheet);
        return messages.text(DugoutText.HEADER, sheet.teamName(), coachName, minute, score);
    }

    private String describeScore(TeamSheet sheet) {
        String ownName = sheet.teamName();
        String opponentName = sheet.opponentName();
        int ownGoals = sheet.ownGoals();
        int opponentGoals = sheet.opponentGoals();
        if (sheet.side() == MatchSide.HOME) {
            return messages.text(DugoutText.SCORE, ownName, ownGoals, opponentGoals, opponentName);
        }
        return messages.text(DugoutText.SCORE, opponentName, opponentGoals, ownGoals, ownName);
    }

    private String describeStyleAndFormation(TeamSheet sheet) {
        String styleText = messages.text(sheet.style());
        Deployment deployment = sheet.deployment();
        String formation = deployment.label();
        int substitutionsMade = sheet.substitutionsMade();
        int maximumSubstitutions = sheet.maximumSubstitutions();
        return messages.text(DugoutText.STYLE_AND_FORMATION, styleText, formation, substitutionsMade,
                maximumSubstitutions);
    }

    private String describeAvailableFormations(PlannedMoves moves) {
        List<Deployment> available = moves.availableFormations();
        String labels = available.stream()
                .map(Deployment::label)
                .collect(Collectors.joining(LIST_SEPARATOR));
        return messages.text(DugoutText.AVAILABLE_FORMATIONS, labels);
    }

    private List<RosterSection> describeSections(TeamSheet sheet, List<SheetPlayer> players) {
        RosterSection onPitch = describeSection(RosterKind.ON_PITCH, DugoutText.ON_PITCH_TITLE, players,
                SheetPlayer::isOnPitch, player -> describePitchRow(sheet, player));
        RosterSection onBench = describeSection(RosterKind.ON_BENCH, DugoutText.ON_BENCH_TITLE, players,
                SheetPlayer::isAvailableOnBench, player -> describeBenchRow(sheet, player));
        RosterSection unavailable = describeSection(RosterKind.UNAVAILABLE, DugoutText.UNAVAILABLE_TITLE, players,
                this::isUnavailable, player -> describeUnavailableRow(sheet, player));
        return Stream.of(onPitch, onBench, unavailable)
                .filter(section -> !section.rows().isEmpty())
                .toList();
    }

    private RosterSection describeSection(RosterKind kind, DugoutText title, List<SheetPlayer> players,
            Predicate<SheetPlayer> belongs, Function<SheetPlayer, RosterRow> describeRow) {
        List<RosterRow> rows = players.stream()
                .filter(belongs)
                .map(describeRow)
                .toList();
        String heading = messages.text(title);
        return new RosterSection(kind, heading, rows);
    }

    private boolean isUnavailable(SheetPlayer player) {
        return player.status().isUnavailable();
    }

    private RosterRow describePitchRow(TeamSheet sheet, SheetPlayer player) {
        String position = describePosition(player);
        String fatigue = messages.text(player.fatigue());
        String caution = describeCautioned(player);
        return describeRow(sheet, player, position, fatigue, caution, NO_TEXT);
    }

    private RosterRow describeBenchRow(TeamSheet sheet, SheetPlayer player) {
        return describeRow(sheet, player, NO_TEXT, NO_TEXT, NO_TEXT, NO_TEXT);
    }

    private RosterRow describeUnavailableRow(TeamSheet sheet, SheetPlayer player) {
        String reason = messages.text(player.status());
        return describeRow(sheet, player, NO_TEXT, NO_TEXT, NO_TEXT, reason);
    }

    private RosterRow describeRow(TeamSheet sheet, SheetPlayer player, String position, String fatigue, String caution,
            String unavailableReason) {
        String role = roleWording.describe(player.player().role());
        int stars = starRater.starsOf(player.player());
        boolean outOfPosition = isOutOfPositionOnPitch(player);
        String letter = describeStartingLetter(sheet, player);
        boolean letterEnabled = isLetterEnabled(player);
        return new RosterRow(player.number(), player.player().name(), position, role, stars, outOfPosition, fatigue,
                caution, unavailableReason, letter, letterEnabled);
    }

    private String describeStartingLetter(TeamSheet sheet, SheetPlayer player) {
        LineupLetter letter = sheet.startingLetterOf(player.player());
        return messages.text(letter);
    }

    private boolean isLetterEnabled(SheetPlayer player) {
        PlayerStatus status = player.status();
        return status != PlayerStatus.INJURED && status != PlayerStatus.SENT_OFF;
    }

    private boolean isOutOfPositionOnPitch(SheetPlayer player) {
        return player.isOnPitch() && player.isOutOfPosition();
    }

    private String describePosition(SheetPlayer player) {
        String sectorText = messages.text(player.sector());
        String baseRole = roleWording.describe(player.player().role());
        return messages.text(DugoutText.POSITION, sectorText, baseRole);
    }

    private String describeCautioned(SheetPlayer player) {
        if (player.cautioned()) {
            return messages.text(DugoutText.CAUTIONED);
        }
        return NO_TEXT;
    }

    private List<String> describePlannedMoves(PlannedMoves moves) {
        List<Intervention> accepted = moves.accepted();
        if (accepted.isEmpty()) {
            String none = messages.text(DugoutText.NO_PLANNED_MOVES);
            return List.of(none);
        }
        String title = messages.text(DugoutText.PLANNED_MOVES_TITLE);
        List<String> rows = IntStream.range(0, accepted.size())
                .mapToObj(index -> describePlannedMove(index + 1, accepted.get(index)))
                .toList();
        String resultingLineup = describeResultingLineup(moves);
        List<String> titleRow = List.of(title);
        List<String> resultingLineupRow = List.of(resultingLineup);
        return Stream.of(titleRow, rows, resultingLineupRow)
                .flatMap(List::stream)
                .toList();
    }

    private String describePlannedMove(int position, Intervention move) {
        String description = wording.describe(move);
        return messages.text(DugoutText.PLANNED_MOVE_ROW, position, description);
    }

    private String describeResultingLineup(PlannedMoves moves) {
        String styleText = messages.text(moves.resultingStyle());
        Deployment deployment = moves.resultingDeployment();
        String formation = deployment.label();
        return messages.text(DugoutText.RESULTING_LINEUP, styleText, formation);
    }
}

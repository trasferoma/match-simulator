package org.tasktelemetry.matchsimulator.dugout;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.coach.human.PlannedMoves;
import org.tasktelemetry.matchsimulator.coach.human.SheetPlayer;
import org.tasktelemetry.matchsimulator.coach.human.TeamSheet;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention;
import org.tasktelemetry.matchsimulator.engine.intervention.InterventionResult;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class DugoutPresenter {

    private static final String LIST_SEPARATOR = ", ";
    private static final String NO_TEXT = "";

    private final UserMessages messages;
    private final String coachName;
    private final MoveWording wording;

    public DugoutPresenter(UserMessages messages, String coachName) {
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.coachName = Objects.requireNonNull(coachName, "coach name must not be null");
        this.wording = new MoveWording(messages);
    }

    public static DugoutPresenter italian(String coachName) {
        UserMessages italian = UserMessages.italian();
        return new DugoutPresenter(italian, coachName);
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
        List<RosterSection> sections = describeSections(sheet.players());
        List<String> plannedMoves = describePlannedMoves(moves);
        List<FormationChoice> formationChoices = offerFormations(moves);
        List<StyleChoice> styleChoices = offerStyles();
        return new DugoutView(header, sections, plannedMoves, formationChoices, styleChoices);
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

    private List<RosterSection> describeSections(List<SheetPlayer> players) {
        RosterSection onPitch = describeSection(RosterKind.ON_PITCH, DugoutText.ON_PITCH_TITLE, players,
                SheetPlayer::isOnPitch, this::describePitchRow);
        RosterSection onBench = describeSection(RosterKind.ON_BENCH, DugoutText.ON_BENCH_TITLE, players,
                SheetPlayer::isAvailableOnBench, this::describeBenchRow);
        RosterSection unavailable = describeSection(RosterKind.UNAVAILABLE, DugoutText.UNAVAILABLE_TITLE, players,
                this::isUnavailable, this::describeUnavailableRow);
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

    private RosterRow describePitchRow(SheetPlayer player) {
        String position = describePosition(player);
        String fatigue = messages.text(player.fatigue());
        String caution = describeCautioned(player);
        return describeRow(player, position, fatigue, caution, NO_TEXT);
    }

    private RosterRow describeBenchRow(SheetPlayer player) {
        return describeRow(player, NO_TEXT, NO_TEXT, NO_TEXT, NO_TEXT);
    }

    private RosterRow describeUnavailableRow(SheetPlayer player) {
        String reason = messages.text(player.status());
        return describeRow(player, NO_TEXT, NO_TEXT, NO_TEXT, reason);
    }

    private RosterRow describeRow(SheetPlayer player, String position, String fatigue, String caution,
            String unavailableReason) {
        String role = describeBaseRole(player.player().role());
        List<AttributeValue> attributes = describeAttributes(player.player().attributes());
        return new RosterRow(player.number(), player.player().name(), position, role, attributes, fatigue, caution,
                unavailableReason);
    }

    private String describePosition(SheetPlayer player) {
        String sectorText = messages.text(player.sector());
        String baseRole = describeBaseRole(player.player().role());
        if (player.isOutOfPosition()) {
            return messages.text(DugoutText.POSITION_OUT_OF_ROLE, sectorText, baseRole);
        }
        return messages.text(DugoutText.POSITION, sectorText, baseRole);
    }

    private String describeCautioned(SheetPlayer player) {
        if (player.cautioned()) {
            return messages.text(DugoutText.CAUTIONED);
        }
        return NO_TEXT;
    }

    private String describeBaseRole(Role role) {
        DugoutText text = switch (role) {
            case GOALKEEPER -> DugoutText.ROLE_GOALKEEPER;
            case DEFENDER -> DugoutText.ROLE_DEFENDER;
            case MIDFIELDER -> DugoutText.ROLE_MIDFIELDER;
            case FORWARD -> DugoutText.ROLE_FORWARD;
        };
        return messages.text(text);
    }

    private List<AttributeValue> describeAttributes(PlayerAttributes attributes) {
        AttributeValue passing = describeAttribute(DugoutText.PASSING_ABBREVIATION, attributes.passing());
        AttributeValue dribbling = describeAttribute(DugoutText.DRIBBLING_ABBREVIATION, attributes.dribbling());
        AttributeValue shooting = describeAttribute(DugoutText.SHOOTING_ABBREVIATION, attributes.shooting());
        AttributeValue tackling = describeAttribute(DugoutText.TACKLING_ABBREVIATION, attributes.tackling());
        AttributeValue positioning = describeAttribute(DugoutText.POSITIONING_ABBREVIATION,
                attributes.positioning());
        AttributeValue pace = describeAttribute(DugoutText.PACE_ABBREVIATION, attributes.pace());
        AttributeValue aerial = describeAttribute(DugoutText.AERIAL_ABBREVIATION, attributes.aerial());
        AttributeValue goalkeeping = describeAttribute(DugoutText.GOALKEEPING_ABBREVIATION,
                attributes.goalkeeping());
        AttributeValue stamina = describeAttribute(DugoutText.STAMINA_ABBREVIATION, attributes.stamina());
        return List.of(passing, dribbling, shooting, tackling, positioning, pace, aerial, goalkeeping, stamina);
    }

    private AttributeValue describeAttribute(DugoutText abbreviation, int value) {
        String text = messages.text(abbreviation);
        return new AttributeValue(text, value);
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

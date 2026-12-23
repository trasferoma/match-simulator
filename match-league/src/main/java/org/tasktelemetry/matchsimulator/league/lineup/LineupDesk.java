package org.tasktelemetry.matchsimulator.league.lineup;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.league.availability.MatchSquad;

public final class LineupDesk {

    private static final String OPENING_FORMATION_LABEL = "4-4-2";
    private static final int MINIMUM_REQUIRED_RESERVES = 1;
    private static final LineupLetter NO_SELECTION = null;
    private static final List<Optional<PlayStyle>> STYLE_OPTIONS = catalogOfStyleOptions();

    private final MatchSquad matchSquad;
    private final CoachConfig config;
    private final LineupDraft draft;
    private final LineupLetter selectedLetter;
    private final LineupNotice notice;

    private LineupDesk(
            MatchSquad matchSquad,
            CoachConfig config,
            LineupDraft draft,
            LineupLetter selectedLetter,
            LineupNotice notice) {
        this.matchSquad = matchSquad;
        this.config = config;
        this.draft = draft;
        this.selectedLetter = selectedLetter;
        this.notice = notice;
    }

    public static LineupDesk open(MatchSquad matchSquad, LineupDraft remembered, CoachConfig config) {
        Objects.requireNonNull(matchSquad, "match squad must not be null");
        Objects.requireNonNull(remembered, "remembered lineup must not be null");
        Objects.requireNonNull(config, "coach configuration must not be null");
        LineupDraft playable = withoutLettersOfPlayersWithoutAPlace(remembered, matchSquad);
        return new LineupDesk(matchSquad, config, playable, NO_SELECTION, LineupNotice.NONE);
    }

    public static LineupDesk openEmpty(MatchSquad matchSquad, CoachConfig config) {
        Objects.requireNonNull(matchSquad, "match squad must not be null");
        Objects.requireNonNull(config, "coach configuration must not be null");
        Formation formation = openingFormationOf(config);
        int requiredReserves = reservesTheSquadCanSupply(matchSquad, config);
        LineupDraft empty = LineupDraft.empty(formation, requiredReserves);
        return new LineupDesk(matchSquad, config, empty, NO_SELECTION, LineupNotice.NONE);
    }

    public LineupDesk chooseFormation(int formationIndex) {
        List<Formation> formations = formations();
        boolean indexInCatalog = formationIndex >= 0 && formationIndex < formations.size();
        if (!indexInCatalog) {
            throw new IllegalArgumentException("formation index must be between 0 and " + (formations.size() - 1)
                    + ", was " + formationIndex);
        }
        Formation formation = formations.get(formationIndex);
        LineupDraft withFormation = draft.withFormation(formation);
        return new LineupDesk(matchSquad, config, withFormation, NO_SELECTION, LineupNotice.NONE);
    }

    public LineupDesk chooseStyle(int styleIndex) {
        boolean indexInCatalog = styleIndex >= 0 && styleIndex < STYLE_OPTIONS.size();
        if (!indexInCatalog) {
            throw new IllegalArgumentException("style index must be between 0 and " + (STYLE_OPTIONS.size() - 1)
                    + ", was " + styleIndex);
        }
        Optional<PlayStyle> style = STYLE_OPTIONS.get(styleIndex);
        LineupDraft withStyle = style
                .map(draft::withStyle)
                .orElseGet(draft::withAutomaticStyle);
        return new LineupDesk(matchSquad, config, withStyle, selectedLetter, LineupNotice.NONE);
    }

    public LineupDesk selectLetter(LineupLetter letter) {
        Objects.requireNonNull(letter, "letter must not be null");
        if (!draft.canAssign(letter)) {
            return withNotice(LineupNotice.LETTER_EXHAUSTED);
        }
        return new LineupDesk(matchSquad, config, draft, letter, LineupNotice.NONE);
    }

    public LineupDesk tapPlayer(int index) {
        Player player = playerAt(index);
        if (isUnavailable(player)) {
            return withNotice(LineupNotice.PLAYER_UNAVAILABLE);
        }
        if (draft.letterOf(player).isPresent()) {
            return withLetterRemovedFrom(player);
        }
        if (selectedLetter == NO_SELECTION) {
            return withAutomaticLetterAssignedTo(player);
        }
        return withSelectedLetterAssignedTo(player);
    }

    public Optional<LineupDraft> completeDraft() {
        return Optional.of(draft)
                .filter(LineupDraft::isComplete);
    }

    public LineupNotice notice() {
        return notice;
    }

    public LineupDraft draft() {
        return draft;
    }

    public MatchSquad matchSquad() {
        return matchSquad;
    }

    public List<Formation> formations() {
        return config.formations().formations();
    }

    public int formationIndex() {
        return formations().indexOf(draft.formation());
    }

    public List<Optional<PlayStyle>> styleOptions() {
        return STYLE_OPTIONS;
    }

    public int styleIndex() {
        return STYLE_OPTIONS.indexOf(draft.style());
    }

    public Optional<LineupLetter> selectedLetter() {
        return Optional.ofNullable(selectedLetter);
    }

    public boolean isSelected(LineupLetter letter) {
        return selectedLetter == letter;
    }

    public Player playerAt(int index) {
        List<Player> players = matchSquad.squad().players();
        boolean indexInSquad = index >= 0 && index < players.size();
        if (!indexInSquad) {
            throw new IllegalArgumentException("player index must be between 0 and " + (players.size() - 1)
                    + ", was " + index);
        }
        return players.get(index);
    }

    public boolean isUnavailable(Player player) {
        return matchSquad.unavailable().contains(player);
    }

    public boolean isYouth(Player player) {
        return matchSquad.youth().contains(player);
    }

    private LineupDesk withNotice(LineupNotice newNotice) {
        return new LineupDesk(matchSquad, config, draft, selectedLetter, newNotice);
    }

    private LineupDesk withLetterRemovedFrom(Player player) {
        LineupDraft withoutLetter = draft.withoutLetter(player);
        return new LineupDesk(matchSquad, config, withoutLetter, selectedLetter, LineupNotice.NONE);
    }

    private LineupDesk withSelectedLetterAssignedTo(Player player) {
        LineupDraft withLetter = draft.withLetter(player, selectedLetter);
        LineupLetter stillSelected = withLetter.canAssign(selectedLetter) ? selectedLetter : NO_SELECTION;
        return new LineupDesk(matchSquad, config, withLetter, stillSelected, LineupNotice.NONE);
    }

    private LineupDesk withAutomaticLetterAssignedTo(Player player) {
        LineupLetter naturalLetter = LineupLetter.of(player.role());
        if (draft.canAssign(naturalLetter)) {
            return withLetterAssignedTo(player, naturalLetter);
        }
        if (draft.canAssign(LineupLetter.RESERVE)) {
            return withLetterAssignedTo(player, LineupLetter.RESERVE);
        }
        return withNotice(LineupNotice.LINEUP_FULL);
    }

    private LineupDesk withLetterAssignedTo(Player player, LineupLetter letter) {
        LineupDraft withLetter = draft.withLetter(player, letter);
        return new LineupDesk(matchSquad, config, withLetter, NO_SELECTION, LineupNotice.NONE);
    }

    private static List<Optional<PlayStyle>> catalogOfStyleOptions() {
        List<Optional<PlayStyle>> options = new ArrayList<>();
        Optional<PlayStyle> automatic = Optional.empty();
        options.add(automatic);
        for (PlayStyle style : PlayStyle.values()) {
            if (style.isSituational()) {
                continue;
            }
            Optional<PlayStyle> explicit = Optional.of(style);
            options.add(explicit);
        }
        return List.copyOf(options);
    }

    private static Formation openingFormationOf(CoachConfig config) {
        return config.formations().formations().stream()
                .filter(formation -> formation.label().equals(OPENING_FORMATION_LABEL))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "the formation catalog has no formation " + OPENING_FORMATION_LABEL));
    }

    private static int reservesTheSquadCanSupply(MatchSquad matchSquad, CoachConfig config) {
        int selectable = matchSquad.squad().players().size() - matchSquad.unavailable().size();
        int besideTheStarters = selectable - Team.STARTERS_COUNT;
        int supplied = Math.min(config.maximumBenchSize(), besideTheStarters);
        return Math.max(MINIMUM_REQUIRED_RESERVES, supplied);
    }

    private static LineupDraft withoutLettersOfPlayersWithoutAPlace(LineupDraft remembered, MatchSquad matchSquad) {
        List<Player> inTheSquad = matchSquad.squad().players();
        List<Player> unavailable = matchSquad.unavailable();
        List<Player> withoutAPlace = remembered.letters().keySet().stream()
                .filter(player -> unavailable.contains(player) || !inTheSquad.contains(player))
                .toList();
        return remembered.without(withoutAPlace);
    }
}

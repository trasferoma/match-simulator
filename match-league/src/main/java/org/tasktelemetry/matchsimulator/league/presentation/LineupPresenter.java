package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.dugout.RoleWording;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.availability.Absence;
import org.tasktelemetry.matchsimulator.league.availability.AbsenceCause;
import org.tasktelemetry.matchsimulator.league.availability.AvailabilityRules;
import org.tasktelemetry.matchsimulator.league.availability.MatchSquadAssembler;
import org.tasktelemetry.matchsimulator.league.availability.UserLineupReadiness;
import org.tasktelemetry.matchsimulator.league.cup.UserCupMatchFinder;
import org.tasktelemetry.matchsimulator.league.generation.PrimaveraGenerator;
import org.tasktelemetry.matchsimulator.league.generation.PrimaveraProfile;
import org.tasktelemetry.matchsimulator.league.lineup.LineupDesk;
import org.tasktelemetry.matchsimulator.league.lineup.LineupNotice;
import org.tasktelemetry.matchsimulator.league.lineup.NextMatchLineupOpener;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.seed.MatchSeedDeriver;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class LineupPresenter {

    private static final String NO_TEXT = "";
    private static final String SURPLUS_SEPARATOR = " ";

    private final UserMessages leagueMessages;
    private final SquadGroupDescriber groupDescriber;
    private final StyleOptionDescriber styleDescriber;
    private final NextMatchLineupOpener opener;

    LineupPresenter(
            UserMessages leagueMessages, SquadGroupDescriber groupDescriber, StyleOptionDescriber styleDescriber,
            NextMatchLineupOpener opener) {
        this.leagueMessages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.groupDescriber = Objects.requireNonNull(groupDescriber, "group describer must not be null");
        this.styleDescriber = Objects.requireNonNull(styleDescriber, "style describer must not be null");
        this.opener = Objects.requireNonNull(opener, "lineup opener must not be null");
    }

    static LineupPresenter standard(
            UserMessages leagueMessages, UserMessages liveMessages, RoleWording roleWording, StarRater stars,
            StarScale leagueScale) {
        SquadGroupDescriber groupDescriber = new SquadGroupDescriber(leagueMessages, liveMessages, roleWording,
                stars);
        StyleOptionDescriber styleDescriber = new StyleOptionDescriber(leagueMessages, liveMessages);
        NextMatchLineupOpener opener = standardOpener(leagueScale);
        return new LineupPresenter(leagueMessages, groupDescriber, styleDescriber, opener);
    }

    private static NextMatchLineupOpener standardOpener(StarScale leagueScale) {
        AvailabilityRules rules = new AvailabilityRules();
        PrimaveraProfile primaveraProfile = PrimaveraProfile.defaults();
        PrimaveraGenerator generator = new PrimaveraGenerator(primaveraProfile, leagueScale);
        MatchSeedDeriver seeds = new MatchSeedDeriver();
        CoachConfig config = CoachConfig.defaults();
        MatchSquadAssembler assembler = new MatchSquadAssembler(rules, generator, seeds, config);
        UserLineupReadiness readiness = new UserLineupReadiness();
        UserCupMatchFinder cupMatches = UserCupMatchFinder.standard();
        return new NextMatchLineupOpener(assembler, seeds, readiness, config, cupMatches);
    }

    public LineupView view(LineupDesk desk) {
        Objects.requireNonNull(desk, "lineup desk must not be null");
        List<FormationOptionView> formations = describeFormations(desk);
        List<StyleOptionView> styles = styleDescriber.describe(desk);
        List<LineupButtonView> buttons = describeButtons(desk);
        List<SquadGroupView> groups = describeGroups(desk);
        boolean confirmEnabled = isConfirmationPossible(desk);
        String notice = describeNotice(desk);
        return new LineupView(formations, styles, buttons, groups, StarRater.MAX_STARS, confirmEnabled, notice);
    }

    public LineupDesk open(Season season) {
        return opener.open(season);
    }

    public LineupDesk reopen(Season season, LineupDraft parked) {
        return opener.reopen(season, parked);
    }

    public List<SquadGroupView> squadGroups(Season season) {
        return squadGroups(season, player -> NO_TEXT);
    }

    public List<SquadGroupView> squadGroups(Season season, Function<Player, String> contractMarkOf) {
        LineupDesk desk = opener.open(season);
        String teamName = desk.matchSquad().squad().name();
        return groupDescriber.byDecreasingStars(desk, player -> describeAbsence(season, teamName, player),
                contractMarkOf);
    }

    public List<SquadGroupView> squadGroups(Squad squad) {
        Objects.requireNonNull(squad, "squad must not be null");
        List<Player> roster = squad.players();
        return groupDescriber.byDecreasingStarsAllAvailable(roster);
    }

    public String lineupLine(Season season) {
        if (season.isOver()) {
            return NO_TEXT;
        }
        Optional<LineupDraft> ready = opener.readyLineupOf(season);
        return ready
                .map(this::describeReadyLineup)
                .orElseGet(() -> describeUnreadyLineup(season));
    }

    public boolean isLineupReady(Season season) {
        Optional<LineupDraft> ready = opener.readyLineupOf(season);
        return ready.isPresent();
    }

    private List<SquadGroupView> describeGroups(LineupDesk desk) {
        return groupDescriber.byDecreasingStars(desk, this::describeUnavailable);
    }

    private boolean isConfirmationPossible(LineupDesk desk) {
        return desk.completeDraft().isPresent();
    }

    private String describeNotice(LineupDesk desk) {
        LineupNotice notice = desk.notice();
        if (notice != LineupNotice.NONE) {
            return leagueMessages.text(notice);
        }
        return describeSurplus(desk.draft());
    }

    private String describeSurplus(LineupDraft draft) {
        return Arrays.stream(Role.values())
                .filter(role -> hasSurplus(draft, role))
                .map(role -> describeSurplusOf(draft, role))
                .collect(Collectors.joining(SURPLUS_SEPARATOR));
    }

    private boolean hasSurplus(LineupDraft draft, Role role) {
        LineupLetter letter = LineupLetter.of(role);
        return draft.surplusOf(letter) > 0;
    }

    private String describeSurplusOf(LineupDraft draft, Role role) {
        LineupLetter letter = LineupLetter.of(role);
        String departmentTitle = groupDescriber.departmentTitleOf(role);
        String department = departmentTitle.toLowerCase(Locale.ITALIAN);
        int assigned = draft.assignedOf(letter);
        int required = draft.requiredOf(letter);
        String symbol = groupDescriber.symbolOf(letter);
        return leagueMessages.text(LeagueText.LINEUP_SURPLUS, department, assigned, required, symbol);
    }

    private List<FormationOptionView> describeFormations(LineupDesk desk) {
        int formationCount = desk.formations().size();
        return IntStream.range(0, formationCount)
                .mapToObj(index -> describeFormationAt(desk, index))
                .toList();
    }

    private FormationOptionView describeFormationAt(LineupDesk desk, int index) {
        Formation formation = desk.formations().get(index);
        String label = formation.label();
        boolean selected = index == desk.formationIndex();
        return new FormationOptionView(index, label, selected);
    }

    private List<LineupButtonView> describeButtons(LineupDesk desk) {
        return Arrays.stream(LineupLetter.values())
                .map(letter -> describeButton(desk, letter))
                .toList();
    }

    private LineupButtonView describeButton(LineupDesk desk, LineupLetter letter) {
        LineupDraft draft = desk.draft();
        String symbol = groupDescriber.symbolOf(letter);
        int assigned = draft.assignedOf(letter);
        int required = draft.requiredOf(letter);
        String label = leagueMessages.text(LeagueText.LETTER_BUTTON, symbol, assigned, required);
        boolean enabled = draft.canAssign(letter);
        boolean selected = desk.isSelected(letter);
        return new LineupButtonView(letter, label, enabled, selected);
    }

    private String describeUnavailable(Player player) {
        return leagueMessages.text(LeagueText.UNAVAILABLE_STATUS);
    }

    String absenceLine(Season season, String teamName, Player player) {
        if (season.isOver()) {
            return NO_TEXT;
        }
        int round = season.nextRound();
        Optional<PlayerId> id = season.league().findIdOf(teamName, player.name());
        Optional<Absence> absence = id.flatMap(season.absences()::absenceOf);
        return absence
                .filter(registered -> registered.isAbsentAt(round))
                .map(registered -> describeAbsenceAt(registered, round))
                .orElse(NO_TEXT);
    }

    private String describeAbsence(Season season, String teamName, Player player) {
        PlayerId id = season.league().idOf(teamName, player.name());
        Absence absence = season.absences().absenceOf(id)
                .orElseThrow(() -> new IllegalStateException(
                        "the unavailable player " + player.name() + " has no registered absence"));
        int round = season.nextRound();
        return describeAbsenceAt(absence, round);
    }

    private String describeAbsenceAt(Absence absence, int round) {
        int roundsLeft = absence.roundsLeftAt(round);
        LeagueText text = absenceTextOf(absence.cause(), roundsLeft);
        return leagueMessages.text(text, roundsLeft);
    }

    private LeagueText absenceTextOf(AbsenceCause cause, int roundsLeft) {
        boolean singular = roundsLeft == 1;
        return switch (cause) {
            case INJURED -> singular ? LeagueText.INJURED_ONE_ROUND : LeagueText.INJURED_MANY_ROUNDS;
            case SUSPENDED -> singular ? LeagueText.SUSPENDED_ONE_ROUND : LeagueText.SUSPENDED_MANY_ROUNDS;
        };
    }

    private String describeReadyLineup(LineupDraft draft) {
        String formationLabel = draft.formation().label();
        return leagueMessages.text(LeagueText.LINEUP_READY_LINE, formationLabel);
    }

    private String describeUnreadyLineup(Season season) {
        boolean hasRememberedLineup = season.userLineup().isPresent();
        if (hasRememberedLineup) {
            return leagueMessages.text(LeagueText.LINEUP_UNAVAILABLE_PLAYERS_LINE);
        }
        return leagueMessages.text(LeagueText.LINEUP_INCOMPLETE_LINE);
    }
}

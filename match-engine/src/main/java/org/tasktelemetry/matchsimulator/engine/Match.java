package org.tasktelemetry.matchsimulator.engine;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.config.KnockoutConfig;
import org.tasktelemetry.matchsimulator.engine.event.BallPosition;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.FoulSeverity;
import org.tasktelemetry.matchsimulator.engine.event.InjuryOrigin;
import org.tasktelemetry.matchsimulator.engine.event.InjurySeverity;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention;
import org.tasktelemetry.matchsimulator.engine.intervention.InterventionResult;
import org.tasktelemetry.matchsimulator.engine.intervention.PreviewVerdict;
import org.tasktelemetry.matchsimulator.engine.intervention.RefusalReason;
import org.tasktelemetry.matchsimulator.engine.knockout.ShootoutKickOutcome;
import org.tasktelemetry.matchsimulator.engine.knockout.ShootoutSequence;
import org.tasktelemetry.matchsimulator.engine.pitch.PitchLayout;
import org.tasktelemetry.matchsimulator.engine.pitch.Zone;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.resolution.ActionOutcome;
import org.tasktelemetry.matchsimulator.engine.resolution.fatigue.FatigueUpdate;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.LineupOutcome;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.PlayerMove;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.Substitution;
import org.tasktelemetry.matchsimulator.engine.state.MatchClock;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.MatchState;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.state.SetPieceKind;
import org.tasktelemetry.matchsimulator.engine.state.TeamOnPitch;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public final class Match {

    private record PendingIntervention(Intervention intervention, Score scoreAtRequest) {
    }

    private record TakenKick(Player taker, Player goalkeeper, ShootoutKickOutcome outcome, int kickNumber) {

        boolean isScored() {
            return outcome == ShootoutKickOutcome.SCORED;
        }
    }

    private record DeploymentShift(Deployment before, Deployment after) {

        static DeploymentShift between(TeamOnPitch teamBefore, TeamOnPitch teamAfter) {
            Deployment before = Deployment.of(teamBefore);
            Deployment after = Deployment.of(teamAfter);
            return new DeploymentShift(before, after);
        }
    }

    private final PitchLayout layout;
    private final Map<MatchSide, TeamOnPitch> teams;
    private final ActionResolvers resolvers;
    private final List<MatchEvent> events = new ArrayList<>();
    private final Map<MatchSide, PendingIntervention> pendingInterventions = new EnumMap<>(MatchSide.class);
    private final MatchFormat format;
    private final KnockoutConfig knockout;

    private MatchClock clock = MatchClock.beforeKickOff();
    private MatchState state;
    private Score score = Score.goalless();
    private ShootoutSequence shootout;

    Match(PitchLayout layout, Map<MatchSide, TeamOnPitch> teams, ActionResolvers resolvers, MatchFormat format,
            KnockoutConfig knockout) {
        this.layout = layout;
        this.teams = teams;
        this.resolvers = resolvers;
        this.format = format;
        this.knockout = knockout;
        this.state = restartAtCentre(MatchSide.HOME);
    }

    public void step() {
        switch (clock.period()) {
            case BEFORE_KICK_OFF -> startPeriod(MatchPeriod.FIRST_HALF, MatchSide.HOME, EventType.KICK_OFF);
            case HALF_TIME -> startPeriod(MatchPeriod.SECOND_HALF, MatchSide.AWAY, EventType.SECOND_HALF_START);
            case REGULATION_BREAK ->
                    startPeriod(MatchPeriod.EXTRA_TIME_FIRST_HALF, MatchSide.HOME, EventType.EXTRA_TIME_START);
            case EXTRA_TIME_BREAK -> startPeriod(MatchPeriod.EXTRA_TIME_SECOND_HALF, MatchSide.AWAY,
                    EventType.EXTRA_TIME_SECOND_HALF_START);
            case FIRST_HALF, SECOND_HALF, EXTRA_TIME_FIRST_HALF, EXTRA_TIME_SECOND_HALF -> playAction();
            case SHOOTOUT -> playShootoutStep();
            case FINISHED, SUSPENDED -> throw new IllegalStateException("the match is over, no step can be played");
        }
        settlePendingInterventions();
    }

    public InterventionResult apply(Intervention intervention) {
        Objects.requireNonNull(intervention, "intervention must not be null");
        TeamOnPitch team = teams.get(intervention.side());
        Optional<RefusalReason> refusal = findRefusalToRequest(team, intervention);
        if (refusal.isPresent()) {
            return InterventionResult.refused(refusal.get());
        }
        if (isBallLive()) {
            return keepPending(intervention);
        }
        execute(intervention);
        return InterventionResult.executed();
    }

    public List<PreviewVerdict> previewInterventions(List<Intervention> requests) {
        Objects.requireNonNull(requests, "requests must not be null");
        if (requests.isEmpty()) {
            return List.of();
        }
        MatchSide side = sideOfTheRequests(requests);
        TeamOnPitch projected = teams.get(side);
        List<PreviewVerdict> verdicts = new ArrayList<>();
        for (Intervention request : requests) {
            Optional<RefusalReason> refusal = findRefusalToRequest(projected, request);
            PreviewVerdict verdict = verdictOf(refusal);
            verdicts.add(verdict);
            if (refusal.isEmpty()) {
                projected = teamAfter(projected, request);
            }
        }
        return verdicts;
    }

    public boolean isFinished() {
        return clock.period().isOver();
    }

    public boolean isBallLive() {
        boolean isPlayed = clock.period().isPlayed();
        return isPlayed && (state.hasCrossInFlight() || state.isAwaitingPenalty());
    }

    public List<MatchEvent> events() {
        return List.copyOf(events);
    }

    TeamOnPitch teamOnPitch(MatchSide side) {
        return teams.get(side);
    }

    MatchState state() {
        return state;
    }

    private MatchSide sideOfTheRequests(List<Intervention> requests) {
        MatchSide side = requests.get(0).side();
        boolean areAllForTheSameSide = requests.stream().allMatch(request -> request.side() == side);
        if (!areAllForTheSameSide) {
            throw new IllegalArgumentException("all the requests of a preview must be for the same side");
        }
        return side;
    }

    private PreviewVerdict verdictOf(Optional<RefusalReason> refusal) {
        if (refusal.isPresent()) {
            return PreviewVerdict.refused(refusal.get());
        }
        return PreviewVerdict.accepted();
    }

    private Optional<RefusalReason> findRefusalToRequest(TeamOnPitch team, Intervention intervention) {
        Optional<RefusalReason> refusalOfTheMatch = findRefusalOfTheMatchFor(intervention.side());
        if (refusalOfTheMatch.isPresent()) {
            return refusalOfTheMatch;
        }
        return findRefusalOf(team, intervention);
    }

    private Optional<RefusalReason> findRefusalOfTheMatchFor(MatchSide side) {
        if (!clock.period().isInProgress()) {
            return Optional.of(RefusalReason.MATCH_NOT_IN_PLAY);
        }
        if (pendingInterventions.containsKey(side)) {
            return Optional.of(RefusalReason.INTERVENTION_ALREADY_PENDING);
        }
        return Optional.empty();
    }

    private InterventionResult keepPending(Intervention intervention) {
        pendingInterventions.put(intervention.side(), new PendingIntervention(intervention, score));
        return InterventionResult.pending();
    }

    private void settlePendingInterventions() {
        if (pendingInterventions.isEmpty() || isBallLive()) {
            return;
        }
        List<PendingIntervention> due = List.copyOf(pendingInterventions.values());
        pendingInterventions.clear();
        for (PendingIntervention pending : due) {
            if (!clock.period().isInProgress()) {
                return;
            }
            executeIfStillValid(pending);
        }
    }

    private void executeIfStillValid(PendingIntervention pending) {
        Intervention intervention = pending.intervention();
        boolean isOutdatedByAGoal = !score.equals(pending.scoreAtRequest());
        TeamOnPitch team = teams.get(intervention.side());
        if (isOutdatedByAGoal || findRefusalOf(team, intervention).isPresent()) {
            return;
        }
        execute(intervention);
    }

    private Optional<RefusalReason> findRefusalOf(TeamOnPitch team, Intervention intervention) {
        return switch (intervention) {
            case Intervention.StyleChange change -> findStyleRefusalOf(team, change);
            case Intervention.VoluntarySubstitution request -> findSubstitutionRefusalOf(team, request);
            case Intervention.SectorMove request -> findMoveRefusalOf(team, request);
            case Intervention.FormationChange request -> findFormationChangeRefusalOf(team, request);
        };
    }

    private TeamOnPitch teamAfter(TeamOnPitch team, Intervention intervention) {
        return switch (intervention) {
            case Intervention.StyleChange change -> team.withStyle(change.style());
            case Intervention.VoluntarySubstitution request ->
                    resolvers.voluntarySubstitution().substitute(team, request);
            case Intervention.SectorMove request -> resolvers.sectorMove().move(team, request);
            case Intervention.FormationChange request -> resolvers.formationChange().change(team, request);
        };
    }

    private Optional<RefusalReason> findFormationChangeRefusalOf(TeamOnPitch team,
            Intervention.FormationChange request) {
        return resolvers.formationChange().refusalOf(team, request);
    }

    private Optional<RefusalReason> findSubstitutionRefusalOf(TeamOnPitch team,
            Intervention.VoluntarySubstitution request) {
        return resolvers.voluntarySubstitution().refusalOf(team, request);
    }

    private Optional<RefusalReason> findMoveRefusalOf(TeamOnPitch team, Intervention.SectorMove request) {
        return resolvers.sectorMove().refusalOf(team, request);
    }

    private Optional<RefusalReason> findStyleRefusalOf(TeamOnPitch team, Intervention.StyleChange change) {
        if (team.style() == change.style()) {
            return Optional.of(RefusalReason.STYLE_ALREADY_IN_USE);
        }
        int lead = score.leadOf(change.side());
        return resolvers.styleChange().refusalOf(change, lead);
    }

    private void execute(Intervention intervention) {
        switch (intervention) {
            case Intervention.StyleChange change -> changeStyle(change);
            case Intervention.VoluntarySubstitution request -> substituteVoluntarily(request);
            case Intervention.SectorMove request -> moveToSector(request);
            case Intervention.FormationChange request -> changeFormation(request);
        }
    }

    private void changeStyle(Intervention.StyleChange change) {
        MatchSide side = change.side();
        TeamOnPitch beforeChange = teams.get(side);
        PlayStyle previousStyle = beforeChange.style();
        TeamOnPitch restyled = teamAfter(beforeChange, change);
        teams.put(side, restyled);
        recordStyleChange(side, previousStyle, change);
    }

    private void substituteVoluntarily(Intervention.VoluntarySubstitution request) {
        MatchSide side = request.side();
        TeamOnPitch beforeChange = teams.get(side);
        Substitution substitution = bringInTheSubstitute(request);
        TeamOnPitch afterChange = teams.get(side);
        DeploymentShift shift = DeploymentShift.between(beforeChange, afterChange);
        recordVoluntarySubstitution(side, substitution, shift);
    }

    private void moveToSector(Intervention.SectorMove request) {
        MatchSide side = request.side();
        TeamOnPitch beforeMove = teams.get(side);
        TeamOnPitch moved = teamAfter(beforeMove, request);
        teams.put(side, moved);
        PlayerMove move = new PlayerMove(request.player(), request.sector(), request.reason());
        DeploymentShift shift = DeploymentShift.between(beforeMove, moved);
        recordMove(side, move, shift);
    }

    private void changeFormation(Intervention.FormationChange request) {
        MatchSide side = request.side();
        TeamOnPitch beforeChange = teams.get(side);
        TeamOnPitch reformed = teamAfter(beforeChange, request);
        teams.put(side, reformed);
        List<PlayerMove> moves = movesOf(request);
        recordMoves(side, beforeChange, moves);
    }

    private List<PlayerMove> movesOf(Intervention.FormationChange request) {
        return request.shifts().stream()
                .map(shift -> new PlayerMove(shift.player(), shift.sector(), request.reason()))
                .toList();
    }

    private Substitution bringInTheSubstitute(Intervention.VoluntarySubstitution request) {
        MatchSide side = request.side();
        TeamOnPitch beforeChange = teams.get(side);
        TeamOnPitch changed = teamAfter(beforeChange, request);
        teams.put(side, changed);
        Role sector = changed.roleOf(request.entering());
        return new Substitution(request.leaving(), request.entering(), sector, request.reason());
    }

    private void recordVoluntarySubstitution(MatchSide side, Substitution substitution, DeploymentShift shift) {
        if (clock.period().isBreak()) {
            appendSubstitution(side, substitution, shift, 0);
            return;
        }
        forgetPassOf(side, substitution.leaving());
        recordSubstitution(side, substitution, shift);
        announceStoppageAndClosePeriodIfDue();
    }

    private void announceStoppageAndClosePeriodIfDue() {
        announceStoppageIfDue();
        closePeriodIfExpired();
    }

    private void recordStyleChange(MatchSide side, PlayStyle previousStyle, Intervention.StyleChange change) {
        EventDetail detail = EventDetail.styleChange(previousStyle, change.style(), change.reason());
        Participants nobody = Participants.nobody();
        appendEvent(EventType.STYLE_CHANGED, side, state, nobody, 0, detail);
    }

    private void startPeriod(MatchPeriod period, MatchSide kickingOffSide, EventType type) {
        clock = clock.inPeriod(period);
        state = restartAtCentre(kickingOffSide);
        EventDetail detail = EventDetail.none();
        recordPeriodEvent(type, detail);
        state = state.inOpenPlay();
    }

    private void playAction() {
        resolveAndRecordNextAction();
        if (isFinished()) {
            return;
        }
        strikeInjuries();
        if (isFinished()) {
            return;
        }
        announceStoppageIfDue();
        completeCrossInFlightAtTheWhistle();
        takePenaltyAwardedAtTheWhistle();
        closePeriodIfExpired();
    }

    private void resolveAndRecordNextAction() {
        MatchState before = state;
        ActionOutcome outcome = resolveNextAction();
        advanceClock(outcome.durationSeconds());
        recordActionEvent(before, outcome);
        state = outcome.next();
        tireThePlayers(outcome);
        countGoal(before, outcome);
        sanctionFoul(before, outcome);
        strikeFoulInjury(outcome);
    }

    private void tireThePlayers(ActionOutcome outcome) {
        for (MatchSide side : MatchSide.values()) {
            TeamOnPitch team = teams.get(side);
            FatigueUpdate update = resolvers.energyDrain().drain(team, side, outcome);
            teams.put(side, update.team());
            recordFatigueEvents(side, EventType.PLAYER_TIRED, update);
        }
    }

    private void recoverAtHalfTime() {
        for (MatchSide side : MatchSide.values()) {
            TeamOnPitch team = teams.get(side);
            FatigueUpdate update = resolvers.halfTimeRecovery().recover(team);
            teams.put(side, update.team());
            recordFatigueEvents(side, EventType.PLAYER_RECOVERED, update);
        }
    }

    private void recordFatigueEvents(MatchSide side, EventType type, FatigueUpdate update) {
        for (FatigueUpdate.BandShift shift : update.shifts()) {
            Participants participants = Participants.of(shift.player(), side);
            EventDetail detail = EventDetail.fatigue(shift.band());
            appendEvent(type, side, state, participants, 0, detail);
        }
    }

    private void completeCrossInFlightAtTheWhistle() {
        if (isCrossAwaitedAtTheWhistle()) {
            resolveAndRecordNextAction();
        }
    }

    private boolean isCrossAwaitedAtTheWhistle() {
        return clock.hasExpired() && state.hasCrossInFlight();
    }

    private void takePenaltyAwardedAtTheWhistle() {
        if (isPenaltyAwaitedAtTheWhistle()) {
            resolveAndRecordNextAction();
        }
    }

    private boolean isPenaltyAwaitedAtTheWhistle() {
        return clock.hasExpired() && state.isAwaitingPenalty();
    }

    private void strikeInjuries() {
        for (MatchSide side : MatchSide.values()) {
            if (!canBeInjured()) {
                return;
            }
            strikeInjuryOf(side);
        }
    }

    private boolean canBeInjured() {
        boolean playIsOn = !isFinished() && !clock.reachedRegulationTime();
        return playIsOn && !state.hasCrossInFlight();
    }

    private void strikeInjuryOf(MatchSide side) {
        Optional<Player> injured = drawInjuredPlayer(side);
        injured.ifPresent(player -> treatInjury(side, player, InjuryOrigin.CHANCE));
    }

    private void strikeFoulInjury(ActionOutcome outcome) {
        if (outcome.type() != EventType.FOUL || isFinished()) {
            return;
        }
        FoulSeverity foulSeverity = foulSeverityOf(outcome);
        MatchSide fouledSide = fouledSideOf(outcome);
        if (!isFouledPlayerInjured(foulSeverity, fouledSide)) {
            return;
        }
        Player fouled = fouledPlayerOf(outcome);
        treatInjury(fouledSide, fouled, InjuryOrigin.FOUL);
    }

    private boolean isFouledPlayerInjured(FoulSeverity foulSeverity, MatchSide fouledSide) {
        TeamOnPitch fouledTeam = teams.get(fouledSide);
        return resolvers.injury().isInjuredByFoul(foulSeverity, fouledTeam);
    }

    private Player fouledPlayerOf(ActionOutcome foul) {
        return foul.participants().secondary().orElseThrow();
    }

    private MatchSide fouledSideOf(ActionOutcome foul) {
        return foul.participants().secondarySide().orElseThrow();
    }

    private FoulSeverity foulSeverityOf(ActionOutcome foul) {
        if (foul.detail() instanceof EventDetail.Foul detail) {
            return detail.severity();
        }
        throw new IllegalArgumentException("a foul outcome needs a foul detail, but the detail is " + foul.detail());
    }

    private Optional<Player> drawInjuredPlayer(MatchSide side) {
        TeamOnPitch team = teams.get(side);
        return resolvers.injury().injuredIn(team);
    }

    private void treatInjury(MatchSide side, Player injured, InjuryOrigin origin) {
        recordInjury(side, injured, origin);
        forgetPassOf(side, injured);
        TeamOnPitch beforeInjury = teams.get(side);
        LineupOutcome outcome = replaceInjured(beforeInjury, injured);
        TeamOnPitch beforeChanges = lineupBeforeChangesAfterInjury(beforeInjury, injured, outcome);
        applyLineupOutcome(side, beforeChanges, outcome);
    }

    private TeamOnPitch lineupBeforeChangesAfterInjury(TeamOnPitch beforeInjury, Player injured,
            LineupOutcome outcome) {
        boolean isLeftWithoutReplacement = outcome.substitutions().isEmpty();
        if (isLeftWithoutReplacement) {
            return beforeInjury.withoutPlayer(injured);
        }
        return beforeInjury;
    }

    private void forgetPassOf(MatchSide side, Player leaving) {
        if (isLastPasserOfThePossessingSide(side, leaving)) {
            state = state.withoutLastPasser();
        }
        if (isReceiverOfThePossessingSide(side, leaving)) {
            state = state.withoutReceiver();
        }
    }

    private boolean isReceiverOfThePossessingSide(MatchSide side, Player player) {
        boolean isPossessingSide = side == state.possession();
        return isPossessingSide && player.equals(state.receiver());
    }

    private boolean isLastPasserOfThePossessingSide(MatchSide side, Player player) {
        boolean isPossessingSide = side == state.possession();
        return isPossessingSide && player.equals(state.lastPasser());
    }

    private LineupOutcome replaceInjured(TeamOnPitch beforeInjury, Player injured) {
        return resolvers.injury().replaceInjured(beforeInjury, injured);
    }

    private void recordInjury(MatchSide side, Player injured, InjuryOrigin origin) {
        int duration = resolvers.injury().drawInjurySeconds();
        advanceClock(duration);
        InjurySeverity severity = resolvers.injury().drawSeverity(injured);
        Participants participants = Participants.of(injured, side);
        EventDetail detail = injuryDetail(side, injured, severity, origin);
        appendEvent(EventType.INJURY, side, state, participants, duration, detail);
    }

    private EventDetail injuryDetail(MatchSide side, Player injured, InjurySeverity severity, InjuryOrigin origin) {
        TeamOnPitch withoutInjured = teams.get(side).withoutPlayer(injured);
        Deployment deploymentAfter = Deployment.of(withoutInjured);
        return EventDetail.injury(severity, origin, deploymentAfter);
    }

    private ActionOutcome resolveNextAction() {
        if (state.hasCrossInFlight()) {
            return resolveCrossInFlight();
        }
        if (state.phase() == PlayPhase.SET_PIECE) {
            return resolveSetPiece();
        }
        if (state.phase() == PlayPhase.COUNTER_ATTACK) {
            return resolveCounterAttack();
        }
        return resolveOpenPlay();
    }

    private ActionOutcome resolveCrossInFlight() {
        TeamOnPitch attackers = teams.get(state.possession());
        MatchSide defendingSide = state.possession().opposite();
        TeamOnPitch defenders = teams.get(defendingSide);
        return resolvers.cross().resolveCrossInFlight(state, score, attackers, defenders);
    }

    private ActionOutcome resolveSetPiece() {
        TeamOnPitch restartingTeam = teams.get(state.possession());
        MatchSide opposingSide = state.possession().opposite();
        TeamOnPitch opponents = teams.get(opposingSide);
        return resolvers.setPiece().resolve(state, score, restartingTeam, opponents);
    }

    private ActionOutcome resolveOpenPlay() {
        TeamOnPitch attackers = teams.get(state.possession());
        MatchSide defendingSide = state.possession().opposite();
        TeamOnPitch defenders = teams.get(defendingSide);
        ActionOutcome outcome = resolvers.possession().resolve(state, score, attackers, defenders);
        ActionOutcome checkedForOffside = resolvers.offside().callOffsideIfCaught(outcome, attackers, defenders);
        return resolvers.counterAttack().openCounterAttackIfBallRecovered(checkedForOffside, defenders);
    }

    private ActionOutcome resolveCounterAttack() {
        TeamOnPitch attackers = teams.get(state.possession());
        MatchSide defendingSide = state.possession().opposite();
        TeamOnPitch defenders = teams.get(defendingSide);
        ActionOutcome outcome = resolvers.counterAttack().resolve(state, score, attackers, defenders);
        return resolvers.counterAttack().openCounterAttackIfBallRecovered(outcome, defenders);
    }

    private void countGoal(MatchState before, ActionOutcome outcome) {
        if (outcome.type() == EventType.GOAL) {
            score = score.withGoalBy(before.possession());
        }
    }

    private void sanctionFoul(MatchState before, ActionOutcome outcome) {
        if (outcome.type() != EventType.FOUL) {
            return;
        }
        MatchSide foulingSide = before.possession().opposite();
        Optional<ActionOutcome> sanction = decideSanction(outcome, foulingSide);
        sanction.ifPresent(card -> applyCard(before, foulingSide, card));
    }

    private Optional<ActionOutcome> decideSanction(ActionOutcome foul, MatchSide foulingSide) {
        TeamOnPitch foulingTeam = teams.get(foulingSide);
        return resolvers.foul().sanctionFor(foul, foulingTeam);
    }

    private void applyCard(MatchState at, MatchSide cardedSide, ActionOutcome card) {
        Occurrence occurrence = new Occurrence(card.type(), cardedSide, at, card.next());
        recordEvent(occurrence, card.participants(), 0, card.detail());
        Player carded = card.participants().primary().orElseThrow();
        if (card.type().isDismissal()) {
            dismiss(cardedSide, carded);
            return;
        }
        cautionPlayer(cardedSide, carded);
    }

    private void cautionPlayer(MatchSide side, Player player) {
        TeamOnPitch cautionedTeam = teams.get(side).withCautioned(player);
        teams.put(side, cautionedTeam);
    }

    private void dismiss(MatchSide side, Player dismissed) {
        TeamOnPitch beforeDismissal = teams.get(side);
        LineupOutcome outcome = resolveDismissal(side, dismissed);
        TeamOnPitch beforeChanges = beforeDismissal.withoutPlayer(dismissed);
        applyLineupOutcome(side, beforeChanges, outcome);
    }

    private void applyLineupOutcome(MatchSide side, TeamOnPitch beforeChanges, LineupOutcome outcome) {
        teams.put(side, outcome.team());
        if (outcome.suspendsTheMatch()) {
            suspendMatch(side);
            return;
        }
        TeamOnPitch afterSubstitutions = recordSubstitutions(side, beforeChanges, outcome.substitutions());
        recordMoves(side, afterSubstitutions, outcome.moves());
    }

    private LineupOutcome resolveDismissal(MatchSide side, Player dismissed) {
        TeamOnPitch beforeDismissal = teams.get(side);
        int lead = score.leadOf(side);
        return resolvers.dismissal().dismiss(beforeDismissal, dismissed, lead);
    }

    private TeamOnPitch recordSubstitutions(MatchSide side, TeamOnPitch beforeAll,
            List<Substitution> substitutions) {
        TeamOnPitch current = beforeAll;
        for (Substitution substitution : substitutions) {
            Player leaving = substitution.leaving();
            Player entering = substitution.entering();
            TeamOnPitch changed = current.withSubstitution(leaving, entering, substitution.sector());
            DeploymentShift shift = DeploymentShift.between(current, changed);
            recordSubstitution(side, substitution, shift);
            current = changed;
        }
        return current;
    }

    private void recordMoves(MatchSide side, TeamOnPitch beforeAll, List<PlayerMove> moves) {
        TeamOnPitch current = beforeAll;
        for (PlayerMove move : moves) {
            TeamOnPitch moved = current.withRole(move.player(), move.sector());
            DeploymentShift shift = DeploymentShift.between(current, moved);
            recordMove(side, move, shift);
            current = moved;
        }
    }

    private void recordMove(MatchSide side, PlayerMove move, DeploymentShift shift) {
        Participants participants = Participants.of(move.player(), side);
        EventDetail detail = EventDetail.lineupChange(move.sector(), move.reason(), shift.before(), shift.after());
        appendEvent(EventType.PLAYER_MOVED, side, state, participants, 0, detail);
    }

    private void recordSubstitution(MatchSide side, Substitution substitution, DeploymentShift shift) {
        int duration = resolvers.substitutionTimer().drawSubstitutionSeconds();
        advanceClock(duration);
        appendSubstitution(side, substitution, shift, duration);
    }

    private void appendSubstitution(MatchSide side, Substitution substitution, DeploymentShift shift,
            int durationSeconds) {
        Participants participants = Participants.of(substitution.leaving(), side, substitution.entering(), side);
        EventDetail detail = EventDetail.lineupChange(substitution.sector(), substitution.reason(), shift.before(),
                shift.after());
        appendEvent(EventType.SUBSTITUTION, side, state, participants, durationSeconds, detail);
    }

    private void suspendMatch(MatchSide responsibleSide) {
        Score official = resolvers.minimumPlayers().officialResult(responsibleSide, score);
        EventDetail detail = EventDetail.suspension(responsibleSide, score, official);
        Participants nobody = Participants.nobody();
        appendEvent(EventType.MATCH_SUSPENDED, responsibleSide, state, nobody, 0, detail);
        clock = clock.inPeriod(MatchPeriod.SUSPENDED);
    }

    private void advanceClock(int seconds) {
        clock = clock.advancedBy(seconds);
    }

    private void announceStoppageIfDue() {
        if (!clock.reachedRegulationTime() || clock.isStoppageAnnounced()) {
            return;
        }
        int minutes = announcedStoppageMinutesOf(clock.period());
        clock = clock.withAnnouncedStoppage(minutes);
        EventDetail detail = EventDetail.stoppageAnnounced(minutes);
        recordPeriodEvent(EventType.STOPPAGE_ANNOUNCED, detail);
    }

    private int announcedStoppageMinutesOf(MatchPeriod period) {
        if (period.isExtraTime()) {
            return knockout.extraTimeStoppageMinutes();
        }
        return resolvers.stoppage().announcedMinutes(events, period);
    }

    private void closePeriodIfExpired() {
        if (!clock.hasExpired()) {
            return;
        }
        switch (clock.period()) {
            case FIRST_HALF -> closeFirstHalf();
            case SECOND_HALF -> closeSecondHalf();
            case EXTRA_TIME_FIRST_HALF -> endPeriod(EventType.EXTRA_TIME_FIRST_HALF_END, MatchPeriod.EXTRA_TIME_BREAK);
            case EXTRA_TIME_SECOND_HALF -> closeExtraTime();
            default -> throw new IllegalStateException("only a half can expire, but the period is "
                    + clock.period());
        }
    }

    private void closeFirstHalf() {
        endPeriod(EventType.FIRST_HALF_END, MatchPeriod.HALF_TIME);
        recoverAtHalfTime();
    }

    private void closeSecondHalf() {
        if (isLevelInAKnockout()) {
            endPeriod(EventType.REGULATION_TIME_END, MatchPeriod.REGULATION_BREAK);
            return;
        }
        endPeriod(EventType.MATCH_END, MatchPeriod.FINISHED);
    }

    private void closeExtraTime() {
        if (isLevelInAKnockout()) {
            endPeriod(EventType.EXTRA_TIME_END, MatchPeriod.SHOOTOUT);
            return;
        }
        endPeriod(EventType.MATCH_END, MatchPeriod.FINISHED);
    }

    private boolean isLevelInAKnockout() {
        boolean isKnockout = format == MatchFormat.KNOCKOUT;
        return isKnockout && score.home() == score.away();
    }

    private void playShootoutStep() {
        if (shootout == null) {
            startShootout();
            return;
        }
        takeNextShootoutKick();
    }

    private void startShootout() {
        List<Player> homePlayers = teams.get(MatchSide.HOME).players();
        List<Player> awayPlayers = teams.get(MatchSide.AWAY).players();
        shootout = ShootoutSequence.starting(knockout.kicksPerSide(), homePlayers, awayPlayers);
        EventDetail detail = EventDetail.none();
        recordPeriodEvent(EventType.SHOOTOUT_START, detail);
    }

    private void takeNextShootoutKick() {
        MatchSide kickingSide = sideDueToKick();
        TakenKick kick = resolveNextShootoutKick(kickingSide);
        countShootoutKick(kick);
        recordShootoutKick(kickingSide, kick);
        endMatchIfShootoutDecided();
    }

    private MatchSide sideDueToKick() {
        return shootout.nextSide();
    }

    private void countShootoutKick(TakenKick kick) {
        shootout = shootout.withKick(kick.isScored());
    }

    private void endMatchIfShootoutDecided() {
        if (shootout.isDecided()) {
            endPeriod(EventType.MATCH_END, MatchPeriod.FINISHED);
        }
    }

    private TakenKick resolveNextShootoutKick(MatchSide kickingSide) {
        Player taker = shootout.nextTaker();
        int kickNumber = shootout.nextKickNumber();
        MatchSide defendingSide = kickingSide.opposite();
        Player goalkeeper = teams.get(defendingSide).goalkeeper();
        ShootoutKickOutcome outcome = resolvers.shootout().resolveKick(taker, goalkeeper);
        return new TakenKick(taker, goalkeeper, outcome, kickNumber);
    }

    private void recordShootoutKick(MatchSide kickingSide, TakenKick kick) {
        MatchSide defendingSide = kickingSide.opposite();
        int homeScore = shootout.scoreOf(MatchSide.HOME);
        int awayScore = shootout.scoreOf(MatchSide.AWAY);
        EventDetail detail = EventDetail.shootoutKick(kick.outcome(), homeScore, awayScore, kick.kickNumber());
        Participants participants = Participants.of(kick.taker(), kickingSide, kick.goalkeeper(), defendingSide);
        Zone defendingBox = layout.ownBoxZone(defendingSide);
        MatchState atThePenaltySpot = MatchState.forSetPiece(kickingSide, defendingBox, SetPieceKind.PENALTY);
        appendEvent(EventType.SHOOTOUT_KICK, kickingSide, atThePenaltySpot, participants, 0, detail);
    }

    private void endPeriod(EventType type, MatchPeriod next) {
        EventDetail detail = EventDetail.none();
        recordPeriodEvent(type, detail);
        clock = clock.inPeriod(next);
    }

    private void recordActionEvent(MatchState before, ActionOutcome outcome) {
        MatchState ballAt = ballAfter(before, outcome);
        Occurrence occurrence = new Occurrence(outcome.type(), before.possession(), before, ballAt);
        recordEvent(occurrence, outcome.participants(), outcome.durationSeconds(), outcome.detail());
    }

    private MatchState ballAfter(MatchState before, ActionOutcome outcome) {
        if (outcome.type() == EventType.GOAL) {
            return ballInTheNet(before);
        }
        return outcome.next();
    }

    private MatchState ballInTheNet(MatchState before) {
        MatchSide scoringSide = before.possession();
        MatchSide concedingSide = scoringSide.opposite();
        Zone concedingBox = layout.ownBoxZone(concedingSide);
        return MatchState.openPlay(scoringSide, concedingBox);
    }

    private void recordPeriodEvent(EventType type, EventDetail detail) {
        Participants participants = Participants.nobody();
        appendEvent(type, state.possession(), state, participants, 0, detail);
    }

    private void appendEvent(EventType type, MatchSide side, MatchState at, Participants participants,
            int durationSeconds, EventDetail detail) {
        Occurrence occurrence = new Occurrence(type, side, at, at);
        recordEvent(occurrence, participants, durationSeconds, detail);
    }

    private void recordEvent(Occurrence occurrence, Participants participants, int durationSeconds,
            EventDetail detail) {
        int order = events.size() + 1;
        MatchTime time = timeOfNextEvent();
        MatchState at = occurrence.at();
        ZoneRole zoneRole = layout.roleOf(at.zone(), occurrence.side());
        BallPosition ball = ballPositionAt(occurrence.ballAt());
        MatchEvent event = new MatchEvent(order, time, occurrence.type(), occurrence.side(), zoneRole, ball,
                at.phase(), participants, durationSeconds, detail);
        events.add(event);
    }

    private MatchTime timeOfNextEvent() {
        MatchPeriod period = clock.period();
        if (period.isBreak()) {
            MatchPeriod halfAfterTheBreak = period.halfAfterBreak();
            return new MatchTime(halfAfterTheBreak, 0);
        }
        if (period == MatchPeriod.SHOOTOUT) {
            return timeOfTheLastEvent();
        }
        return new MatchTime(period, clock.seconds());
    }

    private MatchTime timeOfTheLastEvent() {
        int lastIndex = events.size() - 1;
        MatchEvent last = events.get(lastIndex);
        return last.time();
    }

    private BallPosition ballPositionAt(MatchState ballAt) {
        ZoneRole zoneRole = layout.roleOf(ballAt.zone(), ballAt.possession());
        return new BallPosition(ballAt.possession(), zoneRole);
    }

    private MatchState restartAtCentre(MatchSide possession) {
        Zone kickOffZone = layout.kickOffZone();
        return MatchState.forSetPiece(possession, kickOffZone, SetPieceKind.KICK_OFF);
    }

    private record Occurrence(EventType type, MatchSide side, MatchState at, MatchState ballAt) {
    }
}

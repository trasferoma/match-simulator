package org.tasktelemetry.matchsimulator.engine.resolution;

import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.config.DurationRange;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.event.ShotKind;
import org.tasktelemetry.matchsimulator.engine.pitch.PitchLayout;
import org.tasktelemetry.matchsimulator.engine.pitch.Zone;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.resolution.shot.CrossResolver;
import org.tasktelemetry.matchsimulator.engine.resolution.shot.ShotResolver;
import org.tasktelemetry.matchsimulator.engine.resolution.stoppage.FoulResolver;
import org.tasktelemetry.matchsimulator.engine.state.MatchState;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.state.TeamOnPitch;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;

public final class PossessionActionResolver {

    private final EngineConfig config;
    private final PitchLayout layout;
    private final MatchRandom random;
    private final Matchups matchups;
    private final ShotResolver shotResolver;
    private final CrossResolver crossResolver;
    private final FoulResolver foulResolver;
    private final ZonePresence zonePresence;

    public PossessionActionResolver(EngineConfig config, PitchLayout layout, MatchRandom random,
            Matchups matchups, ShotResolver shotResolver, CrossResolver crossResolver, FoulResolver foulResolver,
            ZonePresence zonePresence) {
        this.config = config;
        this.zonePresence = zonePresence;
        this.layout = layout;
        this.random = random;
        this.matchups = matchups;
        this.shotResolver = shotResolver;
        this.crossResolver = crossResolver;
        this.foulResolver = foulResolver;
    }

    public ActionOutcome resolve(MatchState state, Score score, TeamOnPitch attackers, TeamOnPitch defenders) {
        if (isOnAttackingThird(state) && decidesToCross(attackers)) {
            return attemptCross(state, attackers, defenders);
        }
        MatchState current = state.withoutReceiver();
        Player carrier = findCarrier(state, attackers);
        Player opponent = pickOpponent(current, defenders);
        ActionOutcome outcome = resolveDuelAction(current, score, carrier, opponent, attackers, defenders);
        return involveTheDuelists(current, outcome, carrier, opponent);
    }

    public Duel passingDuel(MatchState state, TeamOnPitch attackers, Player passer, TeamOnPitch defenders,
            Player interceptor) {
        return matchups.openPlayDuel(DuelAttributes.PASSING, state, attackers, passer, defenders, interceptor);
    }

    public Duel dribblingDuel(MatchState state, TeamOnPitch attackers, Player dribbler, TeamOnPitch defenders,
            Player tackler) {
        return matchups.openPlayDuel(DuelAttributes.DRIBBLING, state, attackers, dribbler, defenders, tackler);
    }

    private ActionOutcome resolveDuelAction(MatchState state, Score score, Player carrier, Player opponent,
            TeamOnPitch attackers, TeamOnPitch defenders) {
        if (decidesToDribble()) {
            return resolveDribble(state, score, carrier, opponent, attackers, defenders);
        }
        if (hasNoTeammateToPassTo(state, attackers, carrier)) {
            return resolveInsteadOfPassing(state, score, carrier, opponent, attackers, defenders);
        }
        return resolvePass(state, score, carrier, opponent, attackers, defenders);
    }

    private ActionOutcome involveTheDuelists(MatchState state, ActionOutcome outcome, Player carrier,
            Player opponent) {
        MatchSide attackingSide = state.possession();
        MatchSide defendingSide = attackingSide.opposite();
        return outcome.involving(carrier, attackingSide).involving(opponent, defendingSide);
    }

    private ActionOutcome resolvePass(MatchState state, Score score, Player passer, Player interceptor,
            TeamOnPitch attackers, TeamOnPitch defenders) {
        Duel duel = passingDuel(state, attackers, passer, defenders, interceptor);
        if (attackerWins(duel)) {
            return completePass(state, score, attackers, passer, defenders);
        }
        return turnOverPossession(state, EventType.INTERCEPTION, interceptor);
    }

    private ActionOutcome resolveDribble(MatchState state, Score score, Player dribbler, Player tackler,
            TeamOnPitch attackers, TeamOnPitch defenders) {
        Duel duel = dribblingDuel(state, attackers, dribbler, defenders, tackler);
        if (attackerWins(duel)) {
            return completeDribble(state, score, attackers, dribbler, defenders);
        }
        return loseDribble(state, defenders, dribbler, tackler);
    }

    private ActionOutcome resolveInsteadOfPassing(MatchState state, Score score, Player carrier, Player opponent,
            TeamOnPitch attackers, TeamOnPitch defenders) {
        Duel duel = dribblingDuel(state, attackers, carrier, defenders, opponent);
        if (!isWorthDribblingInsteadOfPassing(duel)) {
            return circulateBall(state, carrier);
        }
        if (attackerWins(duel)) {
            return completeDribble(state, score, attackers, carrier, defenders);
        }
        return loseDribble(state, defenders, carrier, opponent);
    }

    private ActionOutcome completeDribble(MatchState state, Score score, TeamOnPitch attackers, Player dribbler,
            TeamOnPitch defenders) {
        if (isInOpponentBox(state)) {
            return shotResolver.resolveShot(state, score, attackers, dribbler, ShotKind.FOOT, defenders);
        }
        return advanceWithDribble(state, dribbler);
    }

    private ActionOutcome loseDribble(MatchState state, TeamOnPitch defenders, Player dribbler, Player tackler) {
        return loseDuel(state, EventType.TACKLE, defenders, dribbler, tackler);
    }

    private ActionOutcome circulateBall(MatchState state, Player carrier) {
        int duration = drawDuration(state);
        InvolvedPlayers involved = InvolvedPlayers.of(carrier, state.possession());
        return ActionOutcome.byPlayer(EventType.BALL_CIRCULATED, carrier, state.possession(), state, duration,
                involved);
    }

    private ActionOutcome completePass(MatchState state, Score score, TeamOnPitch attackers, Player passer,
            TeamOnPitch defenders) {
        if (isInOpponentBox(state)) {
            return shotResolver.resolveShot(state, score, attackers, passer, ShotKind.FOOT, defenders);
        }
        return advanceWithPass(state, attackers, passer);
    }

    private ActionOutcome advanceWithDribble(MatchState state, Player dribbler) {
        Zone target = forwardZone(state);
        MatchState next = state.movedTo(target);
        int duration = drawDuration(state);
        InvolvedPlayers involved = InvolvedPlayers.of(dribbler, state.possession());
        return ActionOutcome.byPlayer(EventType.DRIBBLE_COMPLETED, dribbler, state.possession(), next, duration,
                involved);
    }

    private ActionOutcome advanceWithPass(MatchState state, TeamOnPitch attackers, Player passer) {
        MatchSide side = state.possession();
        Zone target = forwardZone(state);
        MatchState moved = state.movedTo(target);
        int duration = drawDuration(state);
        Player receiver = pickPassReceiver(moved, attackers, passer);
        MatchState next = moved.withLastPasser(passer).withReceiver(receiver);
        Participants participants = Participants.of(passer, side);
        EventDetail detail = EventDetail.pass(receiver, side);
        InvolvedPlayers involved = InvolvedPlayers.of(passer, side);
        return new ActionOutcome(EventType.PASS_COMPLETED, participants, next, duration, detail, involved);
    }

    private ActionOutcome loseDuel(MatchState state, EventType recovery, TeamOnPitch defenders, Player attacker,
            Player defender) {
        Optional<ActionOutcome> foul = foulResolver.resolveFoul(state, defenders, defender, attacker);
        return foul.orElseGet(() -> turnOverPossession(state, recovery, defender));
    }

    private ActionOutcome turnOverPossession(MatchState state, EventType type, Player recoverer) {
        MatchSide recoveringSide = state.possession().opposite();
        MatchState next = new MatchState(recoveringSide, state.zone(), state.phase());
        int duration = drawDuration(state);
        InvolvedPlayers involved = InvolvedPlayers.of(recoverer, recoveringSide);
        return ActionOutcome.byPlayer(type, recoverer, recoveringSide, next, duration, involved);
    }

    private ActionOutcome attemptCross(MatchState state, TeamOnPitch attackers, TeamOnPitch defenders) {
        return crossResolver.resolveCross(state, attackers, defenders);
    }

    private boolean isOnAttackingThird(MatchState state) {
        ZoneRole zoneRole = layout.roleOf(state.zone(), state.possession());
        return zoneRole == ZoneRole.ATTACKING_THIRD;
    }

    private boolean isInOpponentBox(MatchState state) {
        ZoneRole zoneRole = layout.roleOf(state.zone(), state.possession());
        return zoneRole == ZoneRole.OPPONENT_BOX;
    }

    private Zone forwardZone(MatchState state) {
        return layout.advance(state.zone(), state.possession())
                .orElseThrow(() -> new IllegalStateException("no zone ahead of " + state.zone()));
    }

    private int drawDuration(MatchState state) {
        ZoneRole zoneRole = layout.roleOf(state.zone(), state.possession());
        DurationRange range = durationFor(zoneRole);
        return random.nextIntInclusive(range.minSeconds(), range.maxSeconds());
    }

    private DurationRange durationFor(ZoneRole zoneRole) {
        return switch (zoneRole) {
            case OWN_BOX, DEFENCE, MIDFIELD -> config.buildUpAndMidfieldDuration();
            case ATTACKING_THIRD, OPPONENT_BOX -> config.attackingThirdDuration();
        };
    }

    private Player findCarrier(MatchState state, TeamOnPitch attackers) {
        if (state.hasReceiver()) {
            return state.receiver();
        }
        return matchups.pickAttacker(state, attackers);
    }

    private Player pickPassReceiver(MatchState arrival, TeamOnPitch attackers, Player passer) {
        return matchups.pickPassReceiver(arrival, attackers, passer);
    }

    private Player pickOpponent(MatchState state, TeamOnPitch defenders) {
        return matchups.pickDefender(state, defenders);
    }

    private boolean hasNoTeammateToPassTo(MatchState state, TeamOnPitch attackers, Player carrier) {
        if (isInOpponentBox(state)) {
            return false;
        }
        Zone zoneAhead = forwardZone(state);
        ZoneRole arrivalRole = layout.roleOf(zoneAhead, state.possession());
        double teammatesInArrivalZone = zonePresence.menInZoneWithout(attackers, arrivalRole, carrier);
        return teammatesInArrivalZone < config.zonePresence().passMinimumPlayers();
    }

    private boolean isWorthDribblingInsteadOfPassing(Duel duel) {
        double probability = duel.attackerWinProbability();
        return probability >= config.noTeammateDribbleThreshold();
    }

    private boolean decidesToCross(TeamOnPitch attackers) {
        PlayStyle style = attackers.style();
        double probability = crossResolver.crossProbability(style);
        return random.occurs(probability);
    }

    private boolean decidesToDribble() {
        return random.occurs(config.dribbleProbability());
    }

    private boolean attackerWins(Duel duel) {
        double probability = duel.attackerWinProbability();
        return random.occurs(probability);
    }
}

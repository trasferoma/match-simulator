package org.tasktelemetry.matchsimulator.engine.resolution.stoppage;

import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.config.DurationRange;
import org.tasktelemetry.matchsimulator.engine.config.FoulConfig;
import org.tasktelemetry.matchsimulator.engine.config.PlayStyleModifiers;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.FoulSeverity;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.pitch.PitchLayout;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.resolution.ActionOutcome;
import org.tasktelemetry.matchsimulator.engine.resolution.InvolvedPlayers;
import org.tasktelemetry.matchsimulator.engine.resolution.OutOfPositionPenalty;
import org.tasktelemetry.matchsimulator.engine.resolution.fatigue.FatiguePenalty;
import org.tasktelemetry.matchsimulator.engine.state.MatchState;
import org.tasktelemetry.matchsimulator.engine.state.SetPieceKind;
import org.tasktelemetry.matchsimulator.engine.state.TeamOnPitch;
import org.tasktelemetry.matchsimulator.engine.team.Player;

public final class FoulResolver {

    private final FoulConfig config;
    private final PitchLayout layout;
    private final MatchRandom random;
    private final OutOfPositionPenalty outOfPosition;
    private final FatiguePenalty fatigue;
    private final PlayStyleModifiers playStyles;

    public FoulResolver(FoulConfig config, PitchLayout layout, MatchRandom random,
            OutOfPositionPenalty outOfPosition, FatiguePenalty fatigue, PlayStyleModifiers playStyles) {
        this.config = config;
        this.layout = layout;
        this.random = random;
        this.outOfPosition = outOfPosition;
        this.fatigue = fatigue;
        this.playStyles = playStyles;
    }

    public double foulProbability(TeamOnPitch foulingTeam, Player defender) {
        return foulProbabilityFrom(config.baseFoulProbability(), foulingTeam, defender);
    }

    public double penaltyAreaFoulProbability(TeamOnPitch foulingTeam, Player defender) {
        double base = config.baseFoulProbability() * config.penaltyAreaFoulFactor();
        return foulProbabilityFrom(base, foulingTeam, defender);
    }

    public Optional<ActionOutcome> resolveFoul(MatchState state, TeamOnPitch foulingTeam, Player fouler,
            Player fouled) {
        double probability = foulProbabilityIn(state, foulingTeam, fouler);
        if (!random.occurs(probability)) {
            return Optional.empty();
        }
        ActionOutcome foul = concedeFoul(state, fouler, fouled);
        return Optional.of(foul);
    }

    public Optional<ActionOutcome> sanctionFor(ActionOutcome foul, TeamOnPitch foulingTeam) {
        EventDetail.Foul detail = foulDetailOf(foul);
        Player fouler = foul.participants().primary()
                .orElseThrow(() -> new IllegalArgumentException("a foul must name the player who committed it"));
        MatchSide foulingSide = foul.participants().primarySide().orElseThrow();
        FoulSeverity severity = detail.severity();
        double sanctionRisk = playStyles.effectOf(foulingTeam.style()).sanctionRisk();
        double red = config.redProbability().get(severity) * sanctionRisk;
        double yellow = config.yellowProbability().get(severity) * sanctionRisk;
        double draw = random.nextDouble();
        if (draw < red) {
            ActionOutcome redCard = showCard(EventType.RED_CARD, foulingTeam, fouler, foulingSide, foul);
            return Optional.of(redCard);
        }
        if (draw < red + yellow) {
            EventType yellowType = yellowTypeFor(foulingTeam, fouler);
            ActionOutcome yellowCard = showCard(yellowType, foulingTeam, fouler, foulingSide, foul);
            return Optional.of(yellowCard);
        }
        return Optional.empty();
    }

    private double foulProbabilityIn(MatchState state, TeamOnPitch foulingTeam, Player defender) {
        if (isInsideTheBoxOfTheFouler(state)) {
            return penaltyAreaFoulProbability(foulingTeam, defender);
        }
        return foulProbability(foulingTeam, defender);
    }

    private double foulProbabilityFrom(double baseProbability, TeamOnPitch foulingTeam, Player defender) {
        double tackling = effectiveTacklingOf(foulingTeam, defender);
        double tacklingBelowNeutral = config.neutralTackling() - tackling;
        double tacklingShift = config.tacklingSlope() * tacklingBelowNeutral;
        return shiftOdds(baseProbability, tacklingShift);
    }

    private double effectiveTacklingOf(TeamOnPitch team, Player player) {
        double positionFactor = outOfPosition.factorOf(team, player);
        double fatigueFactor = fatigue.factorOf(team, player);
        return player.attributes().tackling() * positionFactor * fatigueFactor;
    }

    private ActionOutcome concedeFoul(MatchState state, Player fouler, Player fouled) {
        FoulSeverity severity = drawSeverity();
        boolean penalty = isInsideTheBoxOfTheFouler(state);
        SetPieceKind restart = penalty ? SetPieceKind.PENALTY : SetPieceKind.FREE_KICK;
        MatchState next = MatchState.forSetPiece(state.possession(), state.zone(), restart);
        int duration = drawDuration(config.foulDuration());
        MatchSide foulingSide = state.possession().opposite();
        Participants participants = Participants.of(fouler, foulingSide, fouled, state.possession());
        EventDetail detail = EventDetail.foul(severity, penalty);
        InvolvedPlayers involved = InvolvedPlayers.ofDuel(fouled, state.possession(), fouler);
        return new ActionOutcome(EventType.FOUL, participants, next, duration, detail, involved);
    }

    private ActionOutcome showCard(EventType card, TeamOnPitch cardedTeam, Player carded, MatchSide cardedSide,
            ActionOutcome foul) {
        Participants participants = Participants.of(carded, cardedSide);
        EventDetail detail = cardDetail(card, cardedTeam, carded);
        InvolvedPlayers nobody = InvolvedPlayers.none();
        return new ActionOutcome(card, participants, foul.next(), 0, detail, nobody);
    }

    private EventDetail cardDetail(EventType card, TeamOnPitch cardedTeam, Player carded) {
        if (!card.isDismissal()) {
            return EventDetail.none();
        }
        TeamOnPitch withoutCarded = cardedTeam.withoutPlayer(carded);
        Deployment deploymentAfter = Deployment.of(withoutCarded);
        return EventDetail.playerRemoved(deploymentAfter);
    }

    private EventType yellowTypeFor(TeamOnPitch foulingTeam, Player fouler) {
        return foulingTeam.isCautioned(fouler) ? EventType.SECOND_YELLOW_CARD : EventType.YELLOW_CARD;
    }

    private FoulSeverity drawSeverity() {
        double draw = random.nextDouble();
        if (draw < config.lightShare()) {
            return FoulSeverity.LIGHT;
        }
        if (draw < config.lightShare() + config.hardShare()) {
            return FoulSeverity.HARD;
        }
        return FoulSeverity.RECKLESS;
    }

    private boolean isInsideTheBoxOfTheFouler(MatchState state) {
        ZoneRole zoneRole = layout.roleOf(state.zone(), state.possession());
        return zoneRole == ZoneRole.OPPONENT_BOX;
    }

    private EventDetail.Foul foulDetailOf(ActionOutcome foul) {
        if (foul.detail() instanceof EventDetail.Foul detail) {
            return detail;
        }
        throw new IllegalArgumentException("a sanction needs a foul outcome, but the detail is " + foul.detail());
    }

    private int drawDuration(DurationRange range) {
        return random.nextIntInclusive(range.minSeconds(), range.maxSeconds());
    }

    private static double shiftOdds(double probability, double shift) {
        double odds = probability / (1.0 - probability);
        double shiftedOdds = odds * StrictMath.exp(shift);
        return shiftedOdds / (1.0 + shiftedOdds);
    }
}

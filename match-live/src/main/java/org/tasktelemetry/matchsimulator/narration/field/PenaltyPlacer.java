package org.tasktelemetry.matchsimulator.narration.field;

import static org.tasktelemetry.matchsimulator.narration.field.ContestantPlacer.facing;

import java.util.List;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.narration.field.ChoreographyConfig.Offset;
import org.tasktelemetry.matchsimulator.narration.field.FieldChoreographer.Placement;
import org.tasktelemetry.matchsimulator.narration.field.SetPieceStaging.Penalty;

final class PenaltyPlacer {

    private static final double MIDDLE = 0.5;
    private static final double GOAL_LINE = 1.0;

    private final SetPieceStaging staging;
    private final ContestantPlacer contestantPlacer;

    PenaltyPlacer(SetPieceStaging staging, ContestantPlacer contestantPlacer) {
        this.staging = staging;
        this.contestantPlacer = contestantPlacer;
    }

    PitchPoint spotFor(MatchSide attackers) {
        double spotMetres = staging.penalty().spotMetres();
        double spotDistance = staging.lengthFraction(spotMetres);
        double spotHeight = GOAL_LINE - spotDistance;
        PitchPoint spotInTeamFrame = new PitchPoint(MIDDLE, spotHeight);
        return facing(attackers, spotInTeamFrame);
    }

    Placement withEveryoneInPlace(Placement base, FieldPlayer taker, FieldLineups lineups) {
        MatchSide attackers = taker.side();
        MatchSide defenders = attackers.opposite();
        Penalty penalty = staging.penalty();
        PitchPoint spot = base.ball();
        Offset takerOffset = staging.takerBehindBall();
        PitchPoint behindTheSpot = contestantPlacer.behindThePoint(attackers, spot, takerOffset);
        Placement withTaker = base.withPlayerAt(taker, behindTheSpot);
        Placement withKeeper = withGoalkeeperOnTheLine(withTaker, defenders, lineups);
        List<FieldPlayer> otherAttackers = outfieldPlayersOf(attackers, lineups, taker);
        List<FieldPlayer> otherDefenders = outfieldPlayersOf(defenders, lineups, taker);
        double attackersLineMetres = penalty.attackersLineMetres();
        double defendersLineMetres = penalty.defendersLineMetres();
        Placement withAttackersWaiting = waitingOnTheLine(withKeeper, attackers, otherAttackers,
                attackersLineMetres);
        return waitingOnTheLine(withAttackersWaiting, attackers, otherDefenders, defendersLineMetres);
    }

    private Placement withGoalkeeperOnTheLine(Placement placement, MatchSide defenders, FieldLineups lineups) {
        Optional<FieldPlayer> goalkeeper = lineups.fieldPlayers().stream()
                .filter(player -> player.side() == defenders)
                .filter(player -> lineups.sectorOf(player).filter(Role.GOALKEEPER::equals).isPresent())
                .findFirst();
        if (goalkeeper.isEmpty()) {
            return placement;
        }
        double goalkeeperHeight = staging.penalty().goalkeeperHeight();
        PitchPoint onTheLine = new PitchPoint(MIDDLE, goalkeeperHeight);
        PitchPoint spot = facing(defenders, onTheLine);
        FieldPlayer keeper = goalkeeper.get();
        return placement.withPlayerAt(keeper, spot);
    }

    private List<FieldPlayer> outfieldPlayersOf(MatchSide side, FieldLineups lineups, FieldPlayer taker) {
        return lineups.fieldPlayers().stream()
                .filter(player -> player.side() == side)
                .filter(player -> !player.equals(taker))
                .filter(player -> lineups.sectorOf(player).filter(sector -> sector != Role.GOALKEEPER).isPresent())
                .toList();
    }

    private Placement waitingOnTheLine(Placement placement, MatchSide attackers, List<FieldPlayer> players,
            double lineMetres) {
        double lineDistance = staging.lengthFraction(lineMetres);
        double lineHeight = GOAL_LINE - lineDistance;
        double lineWidth = staging.penalty().lineWidth();
        int playersOnTheLine = players.size();
        Placement waiting = placement;
        for (int index = 0; index < playersOnTheLine; index++) {
            double slot = (index + MIDDLE) / playersOnTheLine;
            double x = MIDDLE + (slot - MIDDLE) * lineWidth;
            PitchPoint spotInTeamFrame = new PitchPoint(x, lineHeight);
            PitchPoint spot = facing(attackers, spotInTeamFrame);
            FieldPlayer player = players.get(index);
            waiting = waiting.withPlayerAt(player, spot);
        }
        return waiting;
    }
}

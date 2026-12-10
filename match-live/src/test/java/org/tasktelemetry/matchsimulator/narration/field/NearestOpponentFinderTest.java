package org.tasktelemetry.matchsimulator.narration.field;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.narration.NarrationEvents;
import org.tasktelemetry.matchsimulator.narration.field.FieldChoreographer.Placement;

class NearestOpponentFinderTest {

    private static final PitchPoint BALL = new PitchPoint(0.5, 0.5);
    private static final Player NATURAL_KEEPER = NarrationEvents.player("Natural keeper", Role.GOALKEEPER);
    private static final Player CURRENT_KEEPER = NarrationEvents.player("Current keeper", Role.DEFENDER);
    private static final Player DEFENDER = NarrationEvents.player("Defender", Role.DEFENDER);
    private static final Team TEAM = team();
    private static final FieldLineups LINEUPS = FieldLineups.startingWith(TEAM, TEAM);

    private final NearestOpponentFinder finder = new NearestOpponentFinder();

    @Test
    void theFirstInThePlacementWinsATie() {
        FieldPlayer first = awayPlayer(DEFENDER);
        FieldPlayer second = awayPlayer(NATURAL_KEEPER);
        Map<FieldPlayer, PitchPoint> positions = new LinkedHashMap<>();
        positions.put(first, new PitchPoint(0.75, 0.5));
        positions.put(second, new PitchPoint(0.25, 0.5));
        Placement placement = new Placement(positions, BALL);

        assertThat(finder.closestToBall(placement, MatchSide.AWAY, LINEUPS)).contains(first);
    }

    @Test
    void distanceUsesThePitchDimensionsAndExcludesTheCurrentGoalkeeper() {
        FieldPlayer shorterAcrossThePitch = awayPlayer(NATURAL_KEEPER);
        FieldPlayer fartherAlongThePitch = awayPlayer(DEFENDER);
        FieldPlayer keeper = awayPlayer(CURRENT_KEEPER);
        FieldPlayer teammate = new FieldPlayer(DEFENDER, MatchSide.HOME);
        Map<FieldPlayer, PitchPoint> positions = new LinkedHashMap<>();
        positions.put(fartherAlongThePitch, new PitchPoint(0.5, 0.6));
        positions.put(shorterAcrossThePitch, new PitchPoint(0.625, 0.5));
        positions.put(keeper, BALL);
        positions.put(teammate, BALL);
        Placement placement = new Placement(positions, BALL);

        assertThat(finder.closestToBall(placement, MatchSide.AWAY, LINEUPS)).contains(shorterAcrossThePitch);
    }

    @Test
    void theGoalkeeperCanBeChosenWhenHeIsTheOnlyOpponent() {
        FieldPlayer keeper = awayPlayer(CURRENT_KEEPER);
        FieldPlayer teammate = new FieldPlayer(DEFENDER, MatchSide.HOME);
        Map<FieldPlayer, PitchPoint> positions = Map.of(keeper, new PitchPoint(0.5, 0.9), teammate, BALL);
        Placement placement = new Placement(positions, BALL);

        assertThat(finder.closestToBall(placement, MatchSide.AWAY, LINEUPS)).contains(keeper);
    }

    @Test
    void nobodyIsChosenWhenThereIsNoOpponent() {
        FieldPlayer teammate = new FieldPlayer(DEFENDER, MatchSide.HOME);
        Map<FieldPlayer, PitchPoint> positions = Map.of(teammate, BALL);
        Placement placement = new Placement(positions, BALL);

        assertThat(finder.closestToBall(placement, MatchSide.AWAY, LINEUPS)).isEmpty();
    }

    private static FieldPlayer awayPlayer(Player player) {
        return new FieldPlayer(player, MatchSide.AWAY);
    }

    private static Team team() {
        List<Player> players = new ArrayList<>(List.of(NATURAL_KEEPER, CURRENT_KEEPER, DEFENDER));
        for (int index = 0; index < 4; index++) {
            players.add(NarrationEvents.player("Midfielder " + index, Role.MIDFIELDER));
            players.add(NarrationEvents.player("Forward " + index, Role.FORWARD));
        }
        Map<Player, Role> assigned = Map.of(NATURAL_KEEPER, Role.DEFENDER, CURRENT_KEEPER, Role.GOALKEEPER);
        return new Team("Team", PlayStyle.BALANCED, players, List.of(), assigned);
    }
}

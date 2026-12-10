package org.tasktelemetry.matchsimulator.narration.field;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.narration.NarrationEvents;
import org.tasktelemetry.matchsimulator.narration.field.FieldChoreographer.Placement;

class ContestantPlacerTest {

    @Test
    void movesOnlyTheNamedDefenderWithinThePitchAtTheCorner() {
        ChoreographyConfig config = ChoreographyConfig.defaults();
        ContestantPlacer placer = new ContestantPlacer(config);
        FieldPlayer named = awayDefender("Named");
        FieldPlayer nearer = awayDefender("Nearer");
        PitchPoint ball = config.specialPoints().cornerFlag();
        PitchPoint namedBefore = new PitchPoint(0.5, 0.5);
        PitchPoint nearerBefore = new PitchPoint(0.95, 0.97);
        Map<FieldPlayer, PitchPoint> positions = new LinkedHashMap<>();
        positions.put(named, namedBefore);
        positions.put(nearer, nearerBefore);
        Placement before = new Placement(positions, ball);

        Placement after = placer.besideTheBall(before, named, MatchSide.AWAY);

        assertThat(after.ball()).isEqualTo(ball);
        assertThat(after.positions().keySet()).containsExactly(named, nearer);
        assertThat(after.positions()).containsEntry(nearer, nearerBefore);
        assertThat(before.positions()).containsEntry(named, namedBefore);
        PitchPoint moved = after.positions().get(named);
        double expectedX = 1.0 - config.sideMargin();
        double expectedY = 1.0 - config.opponentBesideBall().ahead();
        assertThat(moved.x()).isCloseTo(expectedX, within(1e-9));
        assertThat(moved.y()).isCloseTo(expectedY, within(1e-9));
    }

    private FieldPlayer awayDefender(String name) {
        var defender = NarrationEvents.player(name, Role.DEFENDER);
        return new FieldPlayer(defender, MatchSide.AWAY);
    }
}

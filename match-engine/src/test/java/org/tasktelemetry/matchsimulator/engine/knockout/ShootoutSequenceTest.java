package org.tasktelemetry.matchsimulator.engine.knockout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.TestTeams;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class ShootoutSequenceTest {

    private static final int KICKS_PER_SIDE = 5;
    private static final int NEUTRAL_SHOOTING = 50;

    @Test
    void theHomeSideKicksFirstAndTheSidesAlternate() {
        ShootoutSequence sequence = evenSequence();

        List<MatchSide> sides = new ArrayList<>();
        for (int kick = 0; kick < 6; kick++) {
            sides.add(sequence.nextSide());
            sequence = sequence.withKick(false);
        }

        assertThat(sides).containsExactly(MatchSide.HOME, MatchSide.AWAY, MatchSide.HOME, MatchSide.AWAY,
                MatchSide.HOME, MatchSide.AWAY);
    }

    @Test
    void theTakersAreTheBestShootersFirstAndAtTheSameValueKeepTheOrderOfThePlayers() {
        List<Player> players = List.of(
                outfielder("first", 50), outfielder("second", 80), outfielder("third", 80),
                outfielder("fourth", 60), outfielder("fifth", 90), outfielder("sixth", 50));

        ShootoutSequence sequence = ShootoutSequence.starting(KICKS_PER_SIDE, players, players);

        assertThat(sequence.homeTakers()).extracting(Player::name)
                .containsExactly("fifth", "second", "third", "fourth", "first", "sixth");
        assertThat(sequence.awayTakers()).isEqualTo(sequence.homeTakers());
    }

    @Test
    void theNextTakerIsTheNextOneOfTheSideThatKicksAndTheNumberCountsTheKicksOfThatSide() {
        ShootoutSequence sequence = evenSequence();

        assertThat(sequence.nextTaker()).isEqualTo(sequence.homeTakers().get(0));
        assertThat(sequence.nextKickNumber()).isEqualTo(1);
        sequence = sequence.withKick(true);
        assertThat(sequence.nextTaker()).isEqualTo(sequence.awayTakers().get(0));
        assertThat(sequence.nextKickNumber()).isEqualTo(1);
        sequence = sequence.withKick(false);
        assertThat(sequence.nextTaker()).isEqualTo(sequence.homeTakers().get(1));
        assertThat(sequence.nextKickNumber()).isEqualTo(2);
    }

    @Test
    void aSideThatCannotBeReachedAnymoreWinsBeforeAllTheKicksAreTaken() {
        ShootoutSequence sequence = evenSequence();

        sequence = kick(sequence, true, false);
        sequence = kick(sequence, true, false);
        assertThat(sequence.isDecided()).isFalse();
        sequence = sequence.withKick(true);
        assertThat(sequence.isDecided()).isFalse();
        sequence = sequence.withKick(false);

        assertThat(sequence.isDecided()).isTrue();
        assertThat(sequence.winner()).isEqualTo(MatchSide.HOME);
        assertThat(sequence.kicksTakenBy(MatchSide.HOME)).isEqualTo(3);
        assertThat(sequence.kicksTakenBy(MatchSide.AWAY)).isEqualTo(3);
    }

    @Test
    void aLeadThatTheOtherSideCanStillCatchDoesNotDecideTheShootout() {
        ShootoutSequence sequence = evenSequence();

        sequence = kick(sequence, true, false);
        sequence = kick(sequence, true, false);
        sequence = kick(sequence, false, false);

        assertThat(sequence.isDecided()).isFalse();
    }

    @Test
    void theSideThatKicksSecondCanWinWithoutTakingItsLastKick() {
        ShootoutSequence sequence = evenSequence();

        sequence = kick(sequence, false, true);
        for (int pair = 0; pair < 3; pair++) {
            sequence = kick(sequence, false, false);
        }
        assertThat(sequence.isDecided()).isFalse();
        sequence = sequence.withKick(false);

        assertThat(sequence.isDecided()).isTrue();
        assertThat(sequence.winner()).isEqualTo(MatchSide.AWAY);
        assertThat(sequence.kicksTakenBy(MatchSide.HOME)).isEqualTo(KICKS_PER_SIDE);
        assertThat(sequence.kicksTakenBy(MatchSide.AWAY)).isEqualTo(KICKS_PER_SIDE - 1);
    }

    @Test
    void aShootoutLevelAfterTheRegularKicksGoesOnInPairsUntilOneSideLeads() {
        ShootoutSequence sequence = evenSequence();
        for (int pair = 0; pair < KICKS_PER_SIDE; pair++) {
            sequence = kick(sequence, true, true);
        }
        assertThat(sequence.isDecided()).isFalse();

        sequence = sequence.withKick(true);
        assertThat(sequence.isDecided()).isFalse();
        sequence = sequence.withKick(true);
        assertThat(sequence.isDecided()).isFalse();
        sequence = sequence.withKick(true);
        assertThat(sequence.isDecided()).isFalse();
        sequence = sequence.withKick(false);

        assertThat(sequence.isDecided()).isTrue();
        assertThat(sequence.winner()).isEqualTo(MatchSide.HOME);
        assertThat(sequence.kicksTakenBy(MatchSide.HOME)).isEqualTo(KICKS_PER_SIDE + 2);
    }

    @Test
    void theAwaySideWinsInTheSuddenDeathWhenItScoresAndTheHomeSideDoesNot() {
        ShootoutSequence sequence = evenSequence();
        for (int pair = 0; pair < KICKS_PER_SIDE; pair++) {
            sequence = kick(sequence, false, false);
        }

        sequence = kick(sequence, false, true);

        assertThat(sequence.isDecided()).isTrue();
        assertThat(sequence.winner()).isEqualTo(MatchSide.AWAY);
    }

    @Test
    void aSideWithNineMenStartsAgainFromItsFirstTakerWhileTheOtherSideContinuesItsRound() {
        ShootoutSequence sequence = ShootoutSequence.starting(KICKS_PER_SIDE, outfielders("home", 9),
                outfielders("away", 11));
        for (int pair = 0; pair < 9; pair++) {
            sequence = kick(sequence, false, false);
        }

        assertThat(sequence.nextSide()).isEqualTo(MatchSide.HOME);
        assertThat(sequence.nextKickNumber()).isEqualTo(10);
        assertThat(sequence.nextTaker()).isEqualTo(sequence.homeTakers().get(0));
        sequence = sequence.withKick(false);
        assertThat(sequence.nextSide()).isEqualTo(MatchSide.AWAY);
        assertThat(sequence.nextKickNumber()).isEqualTo(10);
        assertThat(sequence.nextTaker()).isEqualTo(sequence.awayTakers().get(9));
    }

    @Test
    void aSideWithSevenMenStartsAgainAfterItsSeventhTaker() {
        ShootoutSequence sequence = ShootoutSequence.starting(KICKS_PER_SIDE, outfielders("home", 7),
                outfielders("away", 11));
        for (int pair = 0; pair < 7; pair++) {
            sequence = kick(sequence, false, false);
        }

        assertThat(sequence.nextKickNumber()).isEqualTo(8);
        assertThat(sequence.nextTaker()).isEqualTo(sequence.homeTakers().get(0));
        sequence = kick(sequence, false, false);
        assertThat(sequence.nextTaker()).isEqualTo(sequence.homeTakers().get(1));
    }

    @Test
    void nothingCanBeAskedOfADecidedShootoutAndTheWinnerOfAnOpenOneIsUnknown() {
        ShootoutSequence open = evenSequence();
        ShootoutSequence afterFirstPair = kick(evenSequence(), true, false);
        ShootoutSequence afterSecondPair = kick(afterFirstPair, true, false);
        ShootoutSequence decided = kick(afterSecondPair, true, false);

        assertThatThrownBy(open::winner).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(decided::nextSide).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(decided::nextTaker).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> decided.withKick(true)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsNoKicksAndASideWithoutTakers() {
        List<Player> takers = outfielders("any", 11);
        List<Player> nobody = List.of();

        assertThatThrownBy(() -> ShootoutSequence.starting(0, takers, takers))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least 1");
        assertThatThrownBy(() -> ShootoutSequence.starting(KICKS_PER_SIDE, nobody, takers))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least one taker");
    }

    private ShootoutSequence evenSequence() {
        return ShootoutSequence.starting(KICKS_PER_SIDE, outfielders("home", 11), outfielders("away", 11));
    }

    private ShootoutSequence kick(ShootoutSequence sequence, boolean homeScores, boolean awayScores) {
        ShootoutSequence afterHome = sequence.withKick(homeScores);
        return afterHome.withKick(awayScores);
    }

    private List<Player> outfielders(String prefix, int count) {
        List<Player> players = new ArrayList<>();
        for (int number = 1; number <= count; number++) {
            players.add(outfielder(prefix + "-" + number, NEUTRAL_SHOOTING));
        }
        return players;
    }

    private Player outfielder(String name, int shooting) {
        PlayerAttributes attributes = TestTeams.withShootingAndGoalkeeping(shooting, NEUTRAL_SHOOTING);
        return TestTeams.player(name, Role.MIDFIELDER, attributes);
    }
}

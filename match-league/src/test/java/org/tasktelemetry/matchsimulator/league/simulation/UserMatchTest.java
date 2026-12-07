package org.tasktelemetry.matchsimulator.league.simulation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.model.ExternalMatchResult;

class UserMatchTest {

    private final Squad home = TestSquads.squad("Rossi");
    private final Squad away = TestSquads.squad("Verdi");

    @Test
    void resultWithTakesTheTeamNamesFromTheSquadsAndTheGoalsFromTheScore() {
        UserMatch match = new UserMatch(3, home, away, 42L, MatchSide.AWAY);

        ExternalMatchResult result = match.resultWith(new Score(2, 1));

        assertThat(result).isEqualTo(new ExternalMatchResult("Rossi", "Verdi", 2, 1));
    }

    @Test
    void resultWithKeepsTheGoalsOnTheirSideWhateverTheUserSide() {
        UserMatch match = new UserMatch(1, home, away, 7L, MatchSide.HOME);

        ExternalMatchResult result = match.resultWith(new Score(0, 4));

        assertThat(result).isEqualTo(new ExternalMatchResult("Rossi", "Verdi", 0, 4));
    }

    @Test
    void resultWithRejectsANullScore() {
        UserMatch match = new UserMatch(1, home, away, 7L, MatchSide.HOME);

        assertThatNullPointerException().isThrownBy(() -> match.resultWith(null));
    }

    @Test
    void aRoundBelowOneIsRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new UserMatch(0, home, away, 7L, MatchSide.HOME))
                .withMessageContaining("round");
    }

    @Test
    void firstRoundIsAccepted() {
        assertThat(new UserMatch(1, home, away, 7L, MatchSide.HOME).round()).isEqualTo(1);
    }

    @Test
    void nullComponentsAreRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> new UserMatch(1, null, away, 7L, MatchSide.HOME))
                .withMessageContaining("home");
        assertThatNullPointerException()
                .isThrownBy(() -> new UserMatch(1, home, null, 7L, MatchSide.HOME))
                .withMessageContaining("away");
        assertThatNullPointerException()
                .isThrownBy(() -> new UserMatch(1, home, away, 7L, null))
                .withMessageContaining("user side");
    }
}

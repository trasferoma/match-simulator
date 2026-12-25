package org.tasktelemetry.matchsimulator.engine.agents;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import org.tasktelemetry.matchsimulator.engine.PlayableMatch;
import org.tasktelemetry.matchsimulator.engine.TestTeams;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutResult;
import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutResultReader;
import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutStage;
import org.tasktelemetry.matchsimulator.engine.motion.MotionFrame;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class AgentKnockoutMatchTest {

    private static final long SEEDS_AT_MOST = 100;
    private static final Team HOME = TestTeams.uniformTeam("home", 70);
    private static final Team AWAY = TestTeams.uniformTeam("away", 70);
    private static final KnockoutResultReader READER = new KnockoutResultReader();
    private static final List<Played> MATCHES = new ArrayList<>();

    private record Played(long seed, List<MatchEvent> events) {

        boolean reached(EventType type) {
            return events.stream().anyMatch(event -> event.type() == type);
        }
    }

    @BeforeAll
    static void playUntilBothAQuickWinAndAShootoutAreSeen() {
        for (long seed = 1; seed <= SEEDS_AT_MOST && !areBothSeen(); seed++) {
            PlayableMatch match = WatchedMatch.engine().startKnockout(HOME, AWAY, seed);
            WatchedMatch.playToTheEnd(match);
            MATCHES.add(new Played(seed, match.events()));
        }
    }

    @Test
    void aLevelMatchGoesToExtraTimeThenToPenaltiesAndAlwaysHasAWinner() {
        assertThat(MATCHES).anyMatch(match -> match.reached(EventType.SHOOTOUT_START));
        assertThat(MATCHES).allSatisfy(match -> {
            KnockoutResult result = READER.read(match.events());

            assertThat(result.winner()).isNotNull();
            assertThat(match.reached(EventType.EXTRA_TIME_START))
                    .isEqualTo(match.reached(EventType.REGULATION_TIME_END));
            if (match.reached(EventType.SHOOTOUT_START)) {
                assertThat(match.reached(EventType.EXTRA_TIME_END)).isTrue();
                assertThat(result.decidedIn()).isEqualTo(KnockoutStage.SHOOTOUT);
            }
        });
    }

    @Test
    void theSideAheadAfterNinetyMinutesWinsAtOnceAsInARegularMatch() {
        Played decided = MATCHES.stream()
                .filter(match -> !match.reached(EventType.REGULATION_TIME_END))
                .findFirst()
                .orElseThrow();
        PlayableMatch regular = WatchedMatch.engine().start(HOME, AWAY, decided.seed());

        WatchedMatch.playToTheEnd(regular);

        assertThat(decided.events()).containsExactlyElementsOf(regular.events());
    }

    @Test
    void duringTheShootoutPlayIsStoppedAndTheBallIsOnThePenaltySpot() {
        Played decidedOnPenalties = MATCHES.stream()
                .filter(match -> match.reached(EventType.SHOOTOUT_START))
                .findFirst()
                .orElseThrow();
        List<MotionFrame> frames = new ArrayList<>();
        AgentMatchEngine watched = WatchedMatch.engine().watchedBy(frame -> {
            if (frame.period() == MatchPeriod.SHOOTOUT) {
                frames.add(frame);
            }
        });
        PlayableMatch match = watched.startKnockout(HOME, AWAY, decidedOnPenalties.seed());

        WatchedMatch.playToTheEnd(match);

        assertThat(frames).isNotEmpty()
                .allSatisfy(frame -> {
                    double depthToGoalLine = Math.min(frame.ball().x(), 105 - frame.ball().x());
                    assertThat(frame.stopped()).isTrue();
                    assertThat(depthToGoalLine).isEqualTo(11);
                });
    }

    private static boolean areBothSeen() {
        boolean quickWin = MATCHES.stream().anyMatch(match -> !match.reached(EventType.REGULATION_TIME_END));
        boolean shootout = MATCHES.stream().anyMatch(match -> match.reached(EventType.SHOOTOUT_START));
        return quickWin && shootout;
    }
}

package org.tasktelemetry.matchsimulator.engine.agents;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.PlayableMatch;
import org.tasktelemetry.matchsimulator.engine.agents.event.ZoneLocator;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.config.agents.AgentEngineConfig;
import org.tasktelemetry.matchsimulator.engine.config.agents.InjuryRiskConfig;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.GoalContext;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason;
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention;
import org.tasktelemetry.matchsimulator.engine.intervention.InterventionResult;
import org.tasktelemetry.matchsimulator.engine.intervention.RefusalReason;
import org.tasktelemetry.matchsimulator.engine.motion.BallSpot;
import org.tasktelemetry.matchsimulator.engine.motion.MotionFrame;
import org.tasktelemetry.matchsimulator.engine.motion.PlayerSpot;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;

class AgentMatchTest {

    private static final Set<EventType> PASS_OUTCOMES = EnumSet.of(EventType.PASS_COMPLETED, EventType.INTERCEPTION,
            EventType.OFFSIDE, EventType.PASS_OUT_OF_PLAY, EventType.CROSS_COMPLETED, EventType.CROSS_FAILED,
            EventType.CROSS_DEFLECTED_TO_CORNER);
    private static final Set<EventType> SHOT_OUTCOMES = EnumSet.of(EventType.GOAL, EventType.SHOT_SAVED,
            EventType.SHOT_OFF_TARGET, EventType.SHOT_BLOCKED);
    private static final double SURELY_BREAKING_SECONDS = 2.5;
    private static final double SURELY_SETTLED_SECONDS = 3.5;
    private static final double LONGEST_PLAYED_SECONDS = 210 * 8;

    private static final List<WatchedMatch> MATCHES = new ArrayList<>();

    @BeforeAll
    static void playSomeMatches() {
        for (long seed = 1; seed <= 3; seed++) {
            MATCHES.add(WatchedMatch.of(seed));
        }
    }

    @Test
    void theClockOfEachHalfIsTheSumOfTheDurationsAndTheMatchEnds() {
        for (WatchedMatch match : MATCHES) {
            for (MatchPeriod half : List.of(MatchPeriod.FIRST_HALF, MatchPeriod.SECOND_HALF)) {
                List<MatchEvent> events = match.events().stream()
                        .filter(event -> event.time().period() == half)
                        .toList();
                int durations = events.stream()
                        .mapToInt(MatchEvent::durationSeconds)
                        .sum();

                assertThat(events.getLast().time().seconds()).isEqualTo(durations)
                        .isGreaterThanOrEqualTo(half.lengthSeconds());
            }
            assertThat(match.events().getLast().type()).isEqualTo(EventType.MATCH_END);
        }
    }

    @Test
    void aWholeMatchWatchedAtEightTimesTheSpeedLastsAtMostThreeAndAHalfMinutes() {
        for (WatchedMatch match : MATCHES) {
            double played = playedSecondsOf(match, MatchPeriod.FIRST_HALF)
                    + playedSecondsOf(match, MatchPeriod.SECOND_HALF);

            assertThat(played).isLessThanOrEqualTo(LONGEST_PLAYED_SECONDS);
        }
    }

    @Test
    void everyGoalCountsTheOnesScoredBeforeIt() {
        for (WatchedMatch match : MATCHES) {
            Score score = Score.goalless();
            for (MatchEvent event : match.events()) {
                if (event.detail() instanceof EventDetail.Goal goal) {
                    assertThat(goal.context()).isEqualTo(GoalContext.of(event.side(), score));
                    score = score.withGoalBy(event.side());
                }
            }
        }
    }

    @Test
    void theKickOffAfterACelebrationFindsEveryoneInHisOwnHalf() {
        AgentEngineConfig config = AgentEngineConfig.defaults();
        PitchGeometry geometry = new PitchGeometry(config.pitchLength(), config.pitchWidth());
        double limit = geometry.centreX() + config.restart().movement().arrivalDistance();

        assertThat(framesOfTheKickOffsAfterAGoal()).isNotEmpty()
                .allSatisfy(kickOff -> assertThat(kickOff.players())
                        .allSatisfy(player -> assertThat(geometry.depthOf(player.side(), player.x()))
                                .isLessThanOrEqualTo(limit)));
    }

    @Test
    void everyBallThatLeavesACarrierHasExactlyOneOutcome() {
        for (WatchedMatch match : MATCHES) {
            List<Integer> departures = departuresOf(match);
            for (int departure = 0; departure < departures.size(); departure++) {
                List<EventType> outcomes = outcomesBetween(match, departures, departure);

                assertThat(outcomes).as("outcomes of departure %d", departure).isNotEmpty();
                boolean shot = SHOT_OUTCOMES.contains(outcomes.getFirst());
                boolean followedByAHeader = outcomes.getFirst() == EventType.CROSS_COMPLETED;
                assertThat(outcomes).hasSizeLessThanOrEqualTo(followedByAHeader ? 2 : 1);
                assertThat(shot || PASS_OUTCOMES.contains(outcomes.getFirst())).isTrue();
            }
        }
    }

    @Test
    void aPassThatLeavesThePitchIsRecordedForThePasserAlone() {
        List<MatchEvent> outOfPlay = eventsOfType(EventType.PASS_OUT_OF_PLAY);

        assertThat(outOfPlay)
                .allSatisfy(event -> assertThat(event.participants().secondary()).isEmpty())
                .anySatisfy(event -> assertThat(event.ball().possession()).isEqualTo(event.side().opposite()));
    }

    @Test
    void zoneSideAndPlayersOfAPassAreTheOnesOnThePitch() {
        AgentEngineConfig config = AgentEngineConfig.defaults();
        PitchGeometry geometry = new PitchGeometry(config.pitchLength(), config.pitchWidth());
        ZoneLocator locator = new ZoneLocator(geometry, config.ball().recording());
        for (WatchedMatch match : MATCHES) {
            for (MatchEvent event : match.events()) {
                if (event.type() == EventType.PASS_COMPLETED || event.type() == EventType.INTERCEPTION) {
                    PlayerSpot passer = carrierBefore(match, event);
                    MotionFrame received = match.frameOf(event);
                    PlayerSpot receiver = received.ball().carrier().orElseThrow();
                    BallSpot departure = departureOf(match, event);
                    ZoneRole departureZone = locator.roleOf(departure.x(), departure.y(), passer.side());

                    assertThat(event.side()).isEqualTo(passer.side());
                    assertThat(event.zoneRole()).isEqualTo(departureZone);
                    if (event.type() == EventType.PASS_COMPLETED) {
                        EventDetail.Pass pass = (EventDetail.Pass) event.detail();
                        assertThat(event.participants().primary()).contains(passer.player());
                        assertThat(receiver.player()).isEqualTo(pass.receiver());
                    } else {
                        assertThat(event.participants().primary()).contains(receiver.player());
                        assertThat(event.participants().secondary()).contains(passer.player());
                    }
                    ZoneRole ballZone = locator.roleOf(received.ball().x(), received.ball().y(),
                            received.possession());
                    assertThat(event.ball().possession()).isEqualTo(received.possession());
                    assertThat(event.ball().zoneRole()).isEqualTo(ballZone);
                }
            }
        }
    }

    @Test
    void theBreakAfterARecoveryIsACounterAttackAndThenTurnsBackIntoBuildUp() {
        List<PlayPhase> expectedAndSeen = new ArrayList<>();
        for (WatchedMatch match : MATCHES) {
            for (MatchEvent event : match.events()) {
                boolean openPlayPass = event.type() == EventType.PASS_COMPLETED
                        && event.phase() != PlayPhase.SET_PIECE;
                if (openPlayPass) {
                    double held = secondsSinceTheBallWasWon(match, event);
                    if (held < SURELY_BREAKING_SECONDS) {
                        assertThat(event.phase()).isEqualTo(PlayPhase.COUNTER_ATTACK);
                        expectedAndSeen.add(event.phase());
                    }
                    if (held > SURELY_SETTLED_SECONDS) {
                        assertThat(event.phase()).isEqualTo(PlayPhase.BUILD_UP);
                        expectedAndSeen.add(event.phase());
                    }
                }
            }
        }
        assertThat(expectedAndSeen).contains(PlayPhase.COUNTER_ATTACK, PlayPhase.BUILD_UP);
    }

    @Test
    void fromTheBallGoingOutToTheRestartTheFramesSayStoppedAndWhoRestarts() {
        for (WatchedMatch match : MATCHES) {
            for (MatchEvent event : match.events()) {
                if (event.type() == EventType.PASS_OUT_OF_PLAY) {
                    int index = match.snapshotIndexOf(event);
                    MatchSide restarting = event.ball().possession();
                    MatchPeriod half = event.time().period();
                    while (index < match.snapshots().size() && match.frame(index).stopped()
                            && match.frame(index).period() == half) {
                        assertThat(match.frame(index).possession()).isEqualTo(restarting);
                        index++;
                    }
                    assertThat(index).isGreaterThan(match.snapshotIndexOf(event) + 1);
                }
            }
        }
    }

    @Test
    void aBallInFlightBelongsToWhoeverPlayedIt() {
        for (WatchedMatch match : MATCHES) {
            for (int departure : departuresOf(match)) {
                MotionFrame left = match.frame(departure);
                MatchSide playing = left.ball().carrier()
                        .map(PlayerSpot::side)
                        .orElse(left.possession());

                assertThat(match.frame(departure + 1).possession()).isEqualTo(playing);
            }
        }
    }

    @Test
    void aCarrierIsNotChallengedRightAfterTakingTheBall() {
        AgentEngineConfig config = AgentEngineConfig.defaults();
        double protectedSeconds = config.takeOn().trigger().protectionSteps() * config.stepSeconds();
        for (WatchedMatch match : MATCHES) {
            for (MatchEvent event : match.events()) {
                if (event.type() == EventType.TACKLE || event.type() == EventType.DRIBBLE_COMPLETED) {
                    assertThat(secondsCarriedBefore(match, event)).isGreaterThanOrEqualTo(protectedSeconds - 1e-9);
                }
            }
        }
    }

    @Test
    void anInjuryIsWaitedOutWithPlayStoppedAndFramesUpToItsInstant() {
        InjuryRiskConfig fragile = new InjuryRiskConfig(2.5, 0.0001, 0.01, 1.5);
        WatchedMatch match = WatchedMatch.of(fragile, 1);
        int clockPace = AgentEngineConfig.defaults().clockPace();

        List<MatchEvent> injuries = match.events().stream()
                .filter(event -> event.type() == EventType.INJURY)
                .toList();

        assertThat(injuries).isNotEmpty()
                .allSatisfy(injury -> {
                    MotionFrame seen = match.frameOf(injury);
                    assertThat(seen.stopped()).isTrue();
                    assertThat(seen.periodSeconds() * clockPace)
                            .isGreaterThanOrEqualTo(injury.time().seconds() - 1e-9);
                });
    }

    @Test
    void interventionsAreRefusedBeforeTheKickOff() {
        PlayableMatch match = WatchedMatch.start(WatchedMatch.engine(), 1);
        Intervention change = new Intervention.StyleChange(MatchSide.HOME, PlayStyle.ATTACKING,
                ChangeReason.CHASE_GAME);

        InterventionResult result = match.apply(change);

        assertThat(result).isEqualTo(InterventionResult.refused(RefusalReason.MATCH_NOT_IN_PLAY));
    }

    private static List<MotionFrame> framesOfTheKickOffsAfterAGoal() {
        return MATCHES.stream()
                .flatMap(match -> match.events().stream()
                        .filter(event -> event.type() == EventType.KICK_OFF_AFTER_GOAL)
                        .map(match::frameOf))
                .toList();
    }

    private static double playedSecondsOf(WatchedMatch match, MatchPeriod half) {
        return match.snapshots().stream()
                .map(WatchedMatch.Snapshot::frame)
                .filter(frame -> frame.period() == half)
                .mapToDouble(MotionFrame::periodSeconds)
                .max()
                .orElseThrow();
    }

    private static List<MatchEvent> eventsOfType(EventType type) {
        return MATCHES.stream()
                .flatMap(match -> match.events().stream())
                .filter(event -> event.type() == type)
                .toList();
    }

    private static List<Integer> departuresOf(WatchedMatch match) {
        List<Integer> departures = new ArrayList<>();
        for (int index = 0; index + 1 < match.snapshots().size(); index++) {
            MotionFrame next = match.frame(index + 1);
            boolean leaves = match.frame(index).ball().carrier().isPresent() && next.ball().carrier().isEmpty()
                    && !next.stopped();
            if (leaves || isRestartWithoutEvent(match, index + 1)) {
                departures.add(index);
            }
        }
        return departures;
    }

    private static List<EventType> outcomesBetween(WatchedMatch match, List<Integer> departures, int departure) {
        int first = match.snapshots().get(departures.get(departure)).eventsSoFar();
        int last = departure + 1 < departures.size()
                ? match.snapshots().get(departures.get(departure + 1)).eventsSoFar()
                : match.events().size();
        return match.events().subList(first, last).stream()
                .map(MatchEvent::type)
                .filter(type -> PASS_OUTCOMES.contains(type) || SHOT_OUTCOMES.contains(type))
                .toList();
    }

    private static PlayerSpot carrierBefore(WatchedMatch match, MatchEvent event) {
        for (int index = match.snapshotIndexOf(event) - 1; index >= 0; index--) {
            if (match.frame(index).ball().carrier().isPresent()) {
                return match.frame(index).ball().carrier().get();
            }
            if (isRestartWithoutEvent(match, index)) {
                return playerOnTheBall(match.frame(index));
            }
        }
        throw new AssertionError("nobody carried the ball before " + event);
    }

    private static BallSpot departureOf(WatchedMatch match, MatchEvent event) {
        for (int index = match.snapshotIndexOf(event) - 1; index >= 0; index--) {
            if (match.frame(index).ball().carrier().isPresent()) {
                return match.frame(index + 1).ball();
            }
            if (isRestartWithoutEvent(match, index)) {
                return match.frame(index).ball();
            }
        }
        throw new AssertionError("the ball never left anybody before " + event);
    }

    private static boolean isRestartWithoutEvent(WatchedMatch match, int index) {
        if (index == 0) {
            return false;
        }
        MotionFrame before = match.frame(index - 1);
        MotionFrame after = match.frame(index);
        return before.stopped() && before.ball().carrier().isEmpty() && !after.stopped()
                && after.ball().carrier().isEmpty();
    }

    private static PlayerSpot playerOnTheBall(MotionFrame frame) {
        return frame.players().stream()
                .filter(player -> player.x() == frame.ball().x() && player.y() == frame.ball().y())
                .findFirst()
                .orElseThrow();
    }

    private static double secondsCarriedBefore(WatchedMatch match, MatchEvent event) {
        PlayerSpot carrier = carrierBefore(match, event);
        int index = match.snapshotIndexOf(event) - 1;
        while (match.frame(index).ball().carrier().isEmpty()) {
            index--;
        }
        while (index > 0 && isCarriedBy(match.frame(index - 1), carrier)) {
            index--;
        }
        return match.frameOf(event).periodSeconds() - match.frame(index).periodSeconds();
    }

    private static boolean isCarriedBy(MotionFrame frame, PlayerSpot player) {
        return frame.ball().carrier()
                .filter(holder -> holder.player().equals(player.player()))
                .isPresent();
    }

    private static double secondsSinceTheBallWasWon(WatchedMatch match, MatchEvent event) {
        int index = match.snapshotIndexOf(event) - 1;
        while (match.frame(index).ball().carrier().isEmpty()) {
            index--;
        }
        MotionFrame departure = match.frame(index);
        while (index > 0 && match.frame(index - 1).possession() == departure.possession()
                && match.frame(index - 1).period() == departure.period()) {
            index--;
        }
        return departure.periodSeconds() - match.frame(index).periodSeconds();
    }
}

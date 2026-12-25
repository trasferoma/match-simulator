package org.tasktelemetry.matchsimulator.engine.event;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.TestTeams;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class MatchFingerprintTest {

    private static final Player PASSER = player("Passer");
    private static final Player RECEIVER = player("Receiver");
    private static final double EXPECTED_GOALS = 0.25;

    @Test
    void theFingerprintIsTheSha256OfOneLinePerEventWithItsFieldsInOrder() throws NoSuchAlgorithmException {
        MatchEvent kickOff = new MatchEvent(1, new MatchTime(MatchPeriod.FIRST_HALF, 0), EventType.KICK_OFF,
                MatchSide.HOME, ZoneRole.MIDFIELD, new BallPosition(MatchSide.HOME, ZoneRole.MIDFIELD),
                PlayPhase.BUILD_UP, Participants.nobody(), 0, EventDetail.none());
        MatchEvent pass = new MatchEvent(2, new MatchTime(MatchPeriod.FIRST_HALF, 4), EventType.PASS_COMPLETED,
                MatchSide.HOME, ZoneRole.MIDFIELD, new BallPosition(MatchSide.HOME, ZoneRole.ATTACKING_THIRD),
                PlayPhase.BUILD_UP, Participants.of(PASSER, MatchSide.HOME), 4,
                EventDetail.pass(RECEIVER, MatchSide.HOME));
        MatchEvent shot = shot(EXPECTED_GOALS);
        ShotProfile profile = ShotProfile.ofShot(EXPECTED_GOALS, ShotKind.FOOT, ShotQuality.HALF_CHANCE);
        MatchEvent save = attempt(4, EventType.SHOT_SAVED, EventDetail.save(profile, SaveQuality.ROUTINE));
        MatchEvent goal = attempt(5, EventType.GOAL, EventDetail.goal(profile, GoalContext.TAKES_THE_LEAD));
        String text = "1|FIRST_HALF|0|KICK_OFF|HOME|MIDFIELD|HOME|MIDFIELD|BUILD_UP|-|-|0|-\n"
                + "2|FIRST_HALF|4|PASS_COMPLETED|HOME|MIDFIELD|HOME|ATTACKING_THIRD|BUILD_UP|Passer|-|4|Receiver,HOME\n"
                + "3|FIRST_HALF|9|SHOT_OFF_TARGET|HOME|OPPONENT_BOX|AWAY|OWN_BOX|BUILD_UP|Passer|Receiver|5|"
                + "3fd0000000000000\n"
                + "4|FIRST_HALF|9|SHOT_SAVED|HOME|OPPONENT_BOX|AWAY|OWN_BOX|BUILD_UP|Passer|Receiver|5|"
                + "3fd0000000000000\n"
                + "5|FIRST_HALF|9|GOAL|HOME|OPPONENT_BOX|AWAY|OWN_BOX|BUILD_UP|Passer|Receiver|5|"
                + "3fd0000000000000\n";

        MatchFingerprint fingerprint = MatchFingerprint.of(List.of(kickOff, pass, shot, save, goal));

        assertThat(fingerprint.value()).isEqualTo(sha256Of(text));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("shotsWithOneFieldChanged")
    void changingASingleFieldChangesTheFingerprint(String field, MatchEvent changed) {
        MatchFingerprint original = MatchFingerprint.of(List.of(shot(EXPECTED_GOALS)));

        MatchFingerprint fingerprint = MatchFingerprint.of(List.of(changed));

        assertThat(fingerprint).isNotEqualTo(original);
    }

    private static Stream<Arguments> shotsWithOneFieldChanged() {
        MatchEvent base = shot(EXPECTED_GOALS);
        return Stream.of(
                changed("order", new MatchEvent(4, base.time(), base.type(), base.side(), base.zoneRole(),
                        base.ball(), base.phase(), base.participants(), base.durationSeconds(), base.detail())),
                changed("period", new MatchEvent(base.order(), new MatchTime(MatchPeriod.SECOND_HALF, 9),
                        base.type(), base.side(), base.zoneRole(), base.ball(), base.phase(), base.participants(),
                        base.durationSeconds(), base.detail())),
                changed("seconds", new MatchEvent(base.order(), new MatchTime(MatchPeriod.FIRST_HALF, 10),
                        base.type(), base.side(), base.zoneRole(), base.ball(), base.phase(), base.participants(),
                        base.durationSeconds(), base.detail())),
                changed("type", new MatchEvent(base.order(), base.time(), EventType.SHOT_BLOCKED, base.side(),
                        base.zoneRole(), base.ball(), base.phase(), base.participants(), base.durationSeconds(),
                        base.detail())),
                changed("side", new MatchEvent(base.order(), base.time(), base.type(), MatchSide.AWAY,
                        base.zoneRole(), base.ball(), base.phase(), base.participants(), base.durationSeconds(),
                        base.detail())),
                changed("zone", new MatchEvent(base.order(), base.time(), base.type(), base.side(),
                        ZoneRole.MIDFIELD, base.ball(), base.phase(), base.participants(), base.durationSeconds(),
                        base.detail())),
                changed("ball possession", new MatchEvent(base.order(), base.time(), base.type(), base.side(),
                        base.zoneRole(), new BallPosition(MatchSide.HOME, ZoneRole.OWN_BOX), base.phase(),
                        base.participants(), base.durationSeconds(), base.detail())),
                changed("ball zone", new MatchEvent(base.order(), base.time(), base.type(), base.side(),
                        base.zoneRole(), new BallPosition(MatchSide.AWAY, ZoneRole.DEFENCE), base.phase(),
                        base.participants(), base.durationSeconds(), base.detail())),
                changed("phase", new MatchEvent(base.order(), base.time(), base.type(), base.side(),
                        base.zoneRole(), base.ball(), PlayPhase.COUNTER_ATTACK, base.participants(),
                        base.durationSeconds(), base.detail())),
                changed("primary", new MatchEvent(base.order(), base.time(), base.type(), base.side(),
                        base.zoneRole(), base.ball(), base.phase(),
                        Participants.of(RECEIVER, MatchSide.HOME, RECEIVER, MatchSide.AWAY), base.durationSeconds(),
                        base.detail())),
                changed("secondary", new MatchEvent(base.order(), base.time(), base.type(), base.side(),
                        base.zoneRole(), base.ball(), base.phase(), Participants.of(PASSER, MatchSide.HOME),
                        base.durationSeconds(), base.detail())),
                changed("duration", new MatchEvent(base.order(), base.time(), base.type(), base.side(),
                        base.zoneRole(), base.ball(), base.phase(), base.participants(), 6, base.detail())),
                changed("expected goals", shot(Math.nextUp(EXPECTED_GOALS))));
    }

    private static Arguments changed(String field, MatchEvent event) {
        return Arguments.of(field, event);
    }

    private static MatchEvent shot(double expectedGoals) {
        ShotProfile profile = ShotProfile.ofShot(expectedGoals, ShotKind.FOOT, ShotQuality.HALF_CHANCE);
        return attempt(3, EventType.SHOT_OFF_TARGET, EventDetail.shot(profile));
    }

    private static MatchEvent attempt(int order, EventType type, EventDetail detail) {
        return new MatchEvent(order, new MatchTime(MatchPeriod.FIRST_HALF, 9), type,
                MatchSide.HOME, ZoneRole.OPPONENT_BOX, new BallPosition(MatchSide.AWAY, ZoneRole.OWN_BOX),
                PlayPhase.BUILD_UP, Participants.of(PASSER, MatchSide.HOME, RECEIVER, MatchSide.AWAY), 5,
                detail);
    }

    private static Player player(String name) {
        return TestTeams.player(name, Role.FORWARD, TestTeams.uniform(60));
    }

    private static String sha256Of(String text) throws NoSuchAlgorithmException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
        return HexFormat.of().formatHex(digest);
    }
}

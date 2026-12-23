package org.tasktelemetry.matchsimulator.narration.field;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.EnumSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.narration.ReferenceChronicle;

class RealMatchContestantTest {

    private static final double PITCH_WIDTH_METRES = 68;
    private static final double PITCH_LENGTH_METRES = 105;
    private static final double ROUNDING_TOLERANCE_METRES = 1e-9;

    private static final ChoreographyConfig CONFIG = ChoreographyConfig.defaults();
    private static final Set<EventType> CONTESTS = EnumSet.of(EventType.INTERCEPTION, EventType.TACKLE,
            EventType.DRIBBLE_COMPLETED, EventType.SHOT_BLOCKED, EventType.CROSS_FAILED,
            EventType.CROSS_DEFLECTED_TO_CORNER, EventType.CLEARANCE);
    private static final Set<EventType> REBUILT_SCENES = EnumSet.of(EventType.KICK_OFF, EventType.SECOND_HALF_START,
            EventType.EXTRA_TIME_START, EventType.EXTRA_TIME_SECOND_HALF_START, EventType.KICK_OFF_AFTER_GOAL,
            EventType.PASS_COMPLETED, EventType.BALL_CIRCULATED, EventType.GOAL_KICK, EventType.FREE_KICK,
            EventType.OFFSIDE_FREE_KICK, EventType.FOUL, EventType.CROSS_COMPLETED, EventType.CORNER_KICK,
            EventType.FREE_KICK_CROSS, EventType.OFFSIDE);

    private static final List<Baseline> BASELINES = List.of(
            new Baseline(1, "ad70161267768a0e7b7f7afcc552d38a68197c23bdba01ef2c78338ee6720046",
                    "6396f80cbe3e0f7275c32416d70b8560a3f245c599d88f16f4dd8b9f29e89383"),
            new Baseline(2, "71617b86d2b30c47d23e9e10fc824130933803b07d3fcd7322ceec103871f39d",
                    "45abaa1d51fa72a49883016f34d1ec66b14632b6fc0bf4dae389f94e4cbecb6b"),
            new Baseline(3, "8f8077540c0ad17c3d65aca6b59c616453f12e35f05dcf5bef49008fd2221bd9",
                    "400df56ffeacbb57a6189c0f062f3cf70d4a67def151ed7d34828b368a4b4020"),
            new Baseline(4, "82939780986a8e5e2ba83e2b2877d66262275e6d9ff90371972d3a4c26bc39dc",
                    "c9d36e1fd06b0089fa715c664d41a410f59eb0314c28361e7c07d440fa287c1e"),
            new Baseline(5, "bbca86dde5bcbc8b371c179334972a435aae5839e157feb90334f9728042920e",
                    "04c405dd35723d65ac181407b86e15e5b382c33225c361eb812de612ac170ff7"),
            new Baseline(42, "40ee0badadb08f22cec721b2bc8fa376dbb135c011d78dd98d34d0dc3fa00fe0",
                    "30acc443bc158a0745d1cd07d818f756df9dbc26c90be5320b716dad60b64f27"));

    @Test
    void everyContestHasAnOpponentWithinContactDistance() {
        Set<EventType> covered = EnumSet.noneOf(EventType.class);
        double limit = contactDistance() + ROUNDING_TOLERANCE_METRES;
        for (Baseline baseline : BASELINES) {
            long seed = baseline.seed();
            MatchScenes match = scenesFor(seed);
            for (int index = 0; index < match.events().size(); index++) {
                MatchEvent event = match.events().get(index);
                EventType type = event.type();
                if (!CONTESTS.contains(type)) {
                    continue;
                }
                PitchScene scene = match.scenes().get(index + 1);
                MatchSide side = contestantSide(event);
                assertThat(hasContestantNearBall(scene, side, limit))
                        .as("seed %d, event %d (%s), contestant from %s", seed, event.order(), type, side)
                        .isTrue();
                covered.add(type);
            }
        }
        assertThat(covered).containsExactlyInAnyOrderElementsOf(CONTESTS);
    }

    @Test
    void theSameInputsProduceTheSameScenesAndOtherEventsMatchTheBaseline() throws NoSuchAlgorithmException {
        for (Baseline baseline : BASELINES) {
            long seed = baseline.seed();
            MatchScenes match = scenesFor(seed);
            List<PitchScene> repeated = choreograph(match.prepared(), match.events());
            assertThat(repeated).as("repeated choreography for seed %d", seed).isEqualTo(match.scenes());
            assertOtherScenesMatchBaseline(match, baseline);
        }
    }

    private static void assertOtherScenesMatchBaseline(MatchScenes match, Baseline baseline)
            throws NoSuchAlgorithmException {
        MessageDigest rebuilt = MessageDigest.getInstance("SHA-256");
        MessageDigest inherited = MessageDigest.getInstance("SHA-256");
        PitchScene initial = match.scenes().getFirst();
        fingerprint(rebuilt, initial, true);
        for (int index = 0; index < match.events().size(); index++) {
            EventType type = match.events().get(index).type();
            if (CONTESTS.contains(type)) {
                continue;
            }
            PitchScene scene = match.scenes().get(index + 1);
            boolean full = REBUILT_SCENES.contains(type);
            MessageDigest target = full ? rebuilt : inherited;
            fingerprint(target, scene, full);
        }
        assertThat(hexFingerprint(rebuilt)).as("rebuilt scenes for seed %d", baseline.seed())
                .isEqualTo(baseline.rebuilt());
        assertThat(hexFingerprint(inherited)).as("ball, holder and players of inherited scenes for seed %d",
                baseline.seed()).isEqualTo(baseline.inherited());
    }

    private static void fingerprint(MessageDigest digest, PitchScene scene, boolean full) {
        var players = scene.players().stream()
                .map(spot -> full ? spot.toString() : spot.player().toString());
        List<String> signatures = full ? players.toList() : players.sorted().toList();
        var value = List.of(scene.ball(), scene.holder(), signatures);
        byte[] line = (value + "\n").getBytes(StandardCharsets.UTF_8);
        digest.update(line);
    }

    private static String hexFingerprint(MessageDigest digest) {
        byte[] bytes = digest.digest();
        return HexFormat.of().formatHex(bytes);
    }

    private static boolean hasContestantNearBall(PitchScene scene, MatchSide side, double limit) {
        PitchPoint ball = scene.ball();
        return scene.players().stream()
                .filter(spot -> spot.player().side() == side)
                .anyMatch(spot -> distance(ball, spot.position()) <= limit);
    }

    private static double distance(PitchPoint first, PitchPoint second) {
        double lateral = PITCH_WIDTH_METRES * (first.x() - second.x());
        double longitudinal = PITCH_LENGTH_METRES * (first.y() - second.y());
        return Math.hypot(lateral, longitudinal);
    }

    private static double contactDistance() {
        ChoreographyConfig.Offset offset = CONFIG.opponentBesideBall();
        double lateral = PITCH_WIDTH_METRES * Math.max(offset.lateral(), CONFIG.sideMargin());
        double longitudinal = PITCH_LENGTH_METRES * offset.ahead();
        return Math.hypot(lateral, longitudinal);
    }

    private static MatchSide contestantSide(MatchEvent event) {
        MatchSide primarySide = event.participants().primarySide().orElseThrow();
        return switch (event.type()) {
            case CLEARANCE, CROSS_DEFLECTED_TO_CORNER -> primarySide;
            default -> primarySide.opposite();
        };
    }

    private static MatchScenes scenesFor(long seed) {
        Path home = ReferenceChronicle.homeTeamFile();
        Path away = ReferenceChronicle.awayTeamFile();
        PreparedMatch prepared = ReferenceChronicle.prepare(home, away);
        List<MatchEvent> events = ReferenceChronicle.play(home, away, seed);
        List<PitchScene> scenes = choreograph(prepared, events);
        return new MatchScenes(prepared, events, scenes);
    }

    private static List<PitchScene> choreograph(PreparedMatch match, List<MatchEvent> events) {
        FieldChoreographer choreographer = new FieldChoreographer(CONFIG);
        return choreographer.scenesOf(match.home(), match.away(), events);
    }

    private record Baseline(long seed, String rebuilt, String inherited) {
    }

    private record MatchScenes(PreparedMatch prepared, List<MatchEvent> events, List<PitchScene> scenes) {
    }
}

package org.tasktelemetry.matchsimulator.engine.event;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

import org.tasktelemetry.matchsimulator.engine.team.Player;

public record MatchFingerprint(String value) {

    private static final String ALGORITHM = "SHA-256";
    private static final String DIGEST_FORMAT = "%064x";
    private static final String FIELD_SEPARATOR = "|";
    private static final String RECEIVER_SEPARATOR = ",";
    private static final String LINE_END = "\n";
    private static final String ABSENT = "-";

    public MatchFingerprint {
        Objects.requireNonNull(value, "fingerprint value must not be null");
    }

    public static MatchFingerprint of(List<MatchEvent> events) {
        Objects.requireNonNull(events, "events must not be null");
        String text = textOf(events);
        byte[] digest = digestOf(text);
        String hexDigest = hexOf(digest);
        return new MatchFingerprint(hexDigest);
    }

    private static String textOf(List<MatchEvent> events) {
        return events.stream()
                .map(MatchFingerprint::lineOf)
                .collect(Collectors.joining());
    }

    private static String lineOf(MatchEvent event) {
        MatchTime time = event.time();
        BallPosition ball = event.ball();
        Participants participants = event.participants();
        String order = Integer.toString(event.order());
        String seconds = Integer.toString(time.seconds());
        String primaryName = participants.primary().map(Player::name).orElse(ABSENT);
        String secondaryName = participants.secondary().map(Player::name).orElse(ABSENT);
        String duration = Integer.toString(event.durationSeconds());
        String detail = detailOf(event.detail());
        String line = String.join(FIELD_SEPARATOR, order, time.period().name(), seconds, event.type().name(),
                event.side().name(), event.zoneRole().name(), ball.possession().name(), ball.zoneRole().name(),
                event.phase().name(), primaryName, secondaryName, duration, detail);
        return line + LINE_END;
    }

    private static String detailOf(EventDetail detail) {
        return switch (detail) {
            case EventDetail.Pass pass -> pass.receiver().name() + RECEIVER_SEPARATOR + pass.receiverSide().name();
            case EventDetail.Shot shot -> expectedGoalsBitsOf(shot.profile());
            case EventDetail.Save save -> expectedGoalsBitsOf(save.profile());
            case EventDetail.Goal goal -> expectedGoalsBitsOf(goal.profile());
            default -> ABSENT;
        };
    }

    private static String expectedGoalsBitsOf(ShotProfile profile) {
        long bits = Double.doubleToLongBits(profile.expectedGoals());
        return Long.toHexString(bits);
    }

    private static byte[] digestOf(String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        try {
            MessageDigest digest = MessageDigest.getInstance(ALGORITHM);
            return digest.digest(bytes);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("the platform does not provide " + ALGORITHM, exception);
        }
    }

    private static String hexOf(byte[] digest) {
        BigInteger number = new BigInteger(1, digest);
        return String.format(Locale.ROOT, DIGEST_FORMAT, number);
    }
}

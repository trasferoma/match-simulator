package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.economy.DemandMotive;
import org.tasktelemetry.matchsimulator.league.economy.DemandReason;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

public final class AttachmentRule {

    private static final int FULL_PERCENT = 100;
    private static final int NO_POINTS = 0;

    private final AttachmentProfile profile;

    private AttachmentRule(AttachmentProfile profile) {
        this.profile = Objects.requireNonNull(profile, "attachment profile must not be null");
    }

    public static AttachmentRule of(AttachmentProfile profile) {
        return new AttachmentRule(profile);
    }

    public List<DemandMotive> motivesFor(AttachmentBook book, PlayerKey key) {
        Optional<Attachment> found = attachmentOf(book, key);
        if (found.isEmpty()) {
            return List.of();
        }
        Attachment attachment = found.get();
        List<DemandMotive> motives = new ArrayList<>();
        addPlayingTimeMotive(motives, attachment);
        addLevelMotive(motives, attachment);
        return motives;
    }

    public int totalPointsFor(AttachmentBook book, PlayerKey key) {
        Optional<Attachment> found = attachmentOf(book, key);
        if (found.isEmpty()) {
            return NO_POINTS;
        }
        Attachment attachment = found.get();
        int playingTimePoints = playingTimePointsOf(attachment);
        int levelPoints = levelPointsOf(attachment);
        return playingTimePoints + levelPoints;
    }

    private Optional<Attachment> attachmentOf(AttachmentBook book, PlayerKey key) {
        Objects.requireNonNull(book, "attachment book must not be null");
        return book.attachmentOf(key);
    }

    private void addPlayingTimeMotive(List<DemandMotive> motives, Attachment attachment) {
        int points = playingTimePointsOf(attachment);
        if (points < NO_POINTS) {
            DemandMotive regularStarter = new DemandMotive(DemandReason.REGULAR_STARTER, points);
            motives.add(regularStarter);
        }
        if (points > NO_POINTS) {
            DemandMotive littlePlayingTime = new DemandMotive(DemandReason.LITTLE_PLAYING_TIME, points);
            motives.add(littlePlayingTime);
        }
    }

    private void addLevelMotive(List<DemandMotive> motives, Attachment attachment) {
        int points = levelPointsOf(attachment);
        if (points < NO_POINTS) {
            DemandMotive comfortable = new DemandMotive(DemandReason.COMFORTABLE_IN_TEAM, points);
            motives.add(comfortable);
        }
        if (points > NO_POINTS) {
            DemandMotive outgrown = new DemandMotive(DemandReason.OUTGROWN_TEAM, points);
            motives.add(outgrown);
        }
    }

    private int playingTimePointsOf(Attachment attachment) {
        int neutral = profile.neutralPlayedPercent();
        int played = attachment.playedPercent();
        boolean playedLessThanNeutral = played < neutral;
        int distanceToNeutral = neutral - played;
        int fullDistance = playedLessThanNeutral ? neutral : FULL_PERCENT - neutral;
        double share = (double) distanceToNeutral / fullDistance;
        double points = share * profile.playedMaxPoints();
        return roundedPoints(points);
    }

    private int levelPointsOf(Attachment attachment) {
        int comfortable = profile.comfortableLevelGapPercent();
        int outgrown = profile.outgrownLevelGapPercent();
        int gap = attachment.levelGapPercent();
        int maxPoints = profile.levelMaxPoints();
        if (gap <= comfortable) {
            return -maxPoints;
        }
        if (gap >= outgrown) {
            return maxPoints;
        }
        double shareOfTheWay = (double) (gap - comfortable) / (outgrown - comfortable);
        double points = -maxPoints + 2 * maxPoints * shareOfTheWay;
        return roundedPoints(points);
    }

    private int roundedPoints(double points) {
        return (int) Math.round(points);
    }
}

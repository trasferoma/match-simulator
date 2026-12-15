package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import java.util.Objects;

public final class PatienceRule {

    private static final int MINIMUM_START_PATIENCE = 1;
    private static final int NO_SHIFT = 0;

    private final PatienceProfile profile;

    private PatienceRule(PatienceProfile profile) {
        this.profile = Objects.requireNonNull(profile, "patience profile must not be null");
    }

    public static PatienceRule of(PatienceProfile profile) {
        return new PatienceRule(profile);
    }

    public int initialFor(int attachmentPoints) {
        int shift = patienceShiftOf(attachmentPoints);
        int shifted = profile.startPatience() + shift;
        return Math.max(MINIMUM_START_PATIENCE, shifted);
    }

    public TalksMood moodOf(int patience) {
        if (patience > profile.impatientAt()) {
            return TalksMood.AVAILABLE;
        }
        if (patience > profile.tiredAt()) {
            return TalksMood.IMPATIENT;
        }
        return TalksMood.TIRED;
    }

    private int patienceShiftOf(int attachmentPoints) {
        int threshold = profile.bonusThresholdPoints();
        if (attachmentPoints <= -threshold) {
            return profile.attachedBonus();
        }
        if (attachmentPoints >= threshold) {
            return -profile.outgrownPenalty();
        }
        return NO_SHIFT;
    }
}

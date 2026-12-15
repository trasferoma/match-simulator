package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import java.util.Objects;

public final class ReopeningRule {

    private final ReopeningProfile profile;

    private ReopeningRule(ReopeningProfile profile) {
        this.profile = Objects.requireNonNull(profile, "reopening profile must not be null");
    }

    public static ReopeningRule of(ReopeningProfile profile) {
        return new ReopeningRule(profile);
    }

    public int reopenAfterRounds(int closedRounds) {
        return closedRounds + profile.waitRounds();
    }

    public boolean canReopenNow(RenewalTalks talks, int closedRounds, int roundCount) {
        boolean waitedEnough = closedRounds >= talks.reopenAfterRounds();
        boolean seasonStillOn = closedRounds < roundCount;
        return isBroken(talks) && waitedEnough && seasonStillOn;
    }

    public boolean canEverReopen(RenewalTalks talks, int roundCount) {
        boolean reopensBeforeTheEnd = talks.reopenAfterRounds() < roundCount;
        return isBroken(talks) && reopensBeforeTheEnd;
    }

    private boolean isBroken(RenewalTalks talks) {
        return talks.phase() == NegotiationPhase.BROKEN;
    }
}

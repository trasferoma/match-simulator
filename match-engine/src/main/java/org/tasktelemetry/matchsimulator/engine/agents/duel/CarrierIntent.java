package org.tasktelemetry.matchsimulator.engine.agents.duel;

import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;

public record CarrierIntent(CarrierIntent.Plan plan, PitchAgents.Agent carrier, PitchAgents.Agent defender,
        int side, int deadline, boolean challenged) {

    public enum Plan {
        TAKE_ON,
        SHIELD,
        RELEASE,
        BREAK_AWAY
    }

    public enum Urge {
        FREE,
        SHOOT_ONLY,
        LOCKED,
        RELEASE
    }

    public Urge urgeAt(int step) {
        return switch (plan) {
            case TAKE_ON -> Urge.LOCKED;
            case BREAK_AWAY -> Urge.SHOOT_ONLY;
            case SHIELD, RELEASE -> isExpiredAt(step) ? Urge.RELEASE : Urge.SHOOT_ONLY;
        };
    }

    public boolean isExpiredAt(int step) {
        return step >= deadline;
    }

    public CarrierIntent breakingAway(int until) {
        return new CarrierIntent(Plan.BREAK_AWAY, carrier, defender, side, until, challenged);
    }

    public CarrierIntent afterTheChallenge() {
        return new CarrierIntent(plan, carrier, defender, side, deadline, true);
    }
}

package org.tasktelemetry.matchsimulator.summary;

final class SideGoalkeeper {

    private static final int KICK_OFF_MINUTE = 0;

    private PlayerAppearance occupant;
    private int sinceMinute;

    private SideGoalkeeper(PlayerAppearance occupant, int sinceMinute) {
        this.occupant = occupant;
        this.sinceMinute = sinceMinute;
    }

    static SideGoalkeeper startingWith(PlayerAppearance starter) {
        return new SideGoalkeeper(starter, KICK_OFF_MINUTE);
    }

    void takeOver(PlayerAppearance newOccupant, int minute) {
        vacate(minute);
        occupant = newOccupant;
        sinceMinute = minute;
    }

    void release(PlayerAppearance leaving, int minute) {
        if (occupant == leaving) {
            vacate(minute);
        }
    }

    void concedeGoal() {
        if (occupant != null) {
            occupant.concedeGoalInGoal();
        }
    }

    void close(int finalMinute) {
        vacate(finalMinute);
    }

    private void vacate(int minute) {
        if (occupant == null) {
            return;
        }
        int minutesInGoal = Math.max(0, minute - sinceMinute);
        occupant.addGoalkeeperMinutes(minutesInGoal);
        occupant = null;
    }
}

package org.tasktelemetry.matchsimulator.summary;

import java.util.EnumMap;
import java.util.Map;

import org.tasktelemetry.matchsimulator.engine.team.Player;

final class PlayerAppearance {

    private static final int NOT_ENTERED = -1;
    private static final int STILL_ON_PITCH = -1;
    private static final int KICK_OFF_MINUTE = 0;

    private final Player player;
    private int entryMinute;
    private int exitMinute = STILL_ON_PITCH;
    private final Map<RatingContribution, Integer> contributions = new EnumMap<>(RatingContribution.class);
    private int goalsScored;
    private int goalkeeperMinutes;
    private int goalsConceded;

    private PlayerAppearance(Player player, int entryMinute) {
        this.player = player;
        this.entryMinute = entryMinute;
    }

    static PlayerAppearance starter(Player player) {
        return new PlayerAppearance(player, KICK_OFF_MINUTE);
    }

    static PlayerAppearance substitute(Player player) {
        return new PlayerAppearance(player, NOT_ENTERED);
    }

    Player player() {
        return player;
    }

    int contributionTenths() {
        return contributions.values().stream()
                .mapToInt(Integer::intValue)
                .sum();
    }

    Map<RatingContribution, Integer> contributions() {
        return Map.copyOf(contributions);
    }

    boolean isOnPitch() {
        return hasEntered() && exitMinute == STILL_ON_PITCH;
    }

    void enter(int minute) {
        if (!hasEntered()) {
            entryMinute = minute;
        }
    }

    void leave(int minute) {
        if (isOnPitch()) {
            exitMinute = minute;
        }
    }

    void credit(RatingContribution contribution, int tenths) {
        contributions.merge(contribution, tenths, Integer::sum);
    }

    void scoreGoal() {
        goalsScored++;
    }

    void concedeGoalInGoal() {
        goalsConceded++;
    }

    void addGoalkeeperMinutes(int minutes) {
        goalkeeperMinutes += minutes;
    }

    int goalsScored() {
        return goalsScored;
    }

    int goalkeeperMinutes() {
        return goalkeeperMinutes;
    }

    int goalsConceded() {
        return goalsConceded;
    }

    int minutesPlayed(int finalMinute) {
        if (!hasEntered()) {
            return 0;
        }
        int leftAt = isOnPitch() ? finalMinute : exitMinute;
        return Math.max(0, leftAt - entryMinute);
    }

    boolean hasEntered() {
        return entryMinute != NOT_ENTERED;
    }
}

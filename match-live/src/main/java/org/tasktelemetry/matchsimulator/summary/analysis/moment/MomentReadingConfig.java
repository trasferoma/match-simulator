package org.tasktelemetry.matchsimulator.summary.analysis.moment;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.summary.analysis.CoachAdvice;

public record MomentReadingConfig(
        int recentWindowMinutes,
        int minimumPlayedMinutes,
        int checkEveryMinutes,
        int maxFindings,
        Map<MomentKind, KindThresholds> thresholds,
        Map<MomentKind, Integer> quietMinutes,
        Map<MomentKind, MomentLever> levers,
        List<MomentKind> priority) {

    private static final int PROVISIONAL_RECENT_WINDOW_MINUTES = 15;
    private static final int PROVISIONAL_MINIMUM_PLAYED_MINUTES = 15;
    private static final int PROVISIONAL_CHECK_EVERY_MINUTES = 5;
    private static final int PROVISIONAL_MAX_FINDINGS = 3;
    private static final int PROVISIONAL_QUIET_MINUTES = 15;
    private static final List<MomentKind> PROVISIONAL_PRIORITY = List.of(MomentKind.MIDFIELD, MomentKind.ATTACK,
            MomentKind.DEFENCE, MomentKind.CHANCES);

    public MomentReadingConfig {
        requireAtLeastOne("recent window minutes", recentWindowMinutes);
        requireAtLeastOne("minimum played minutes", minimumPlayedMinutes);
        requireAtLeastOne("check every minutes", checkEveryMinutes);
        requireAtLeastOne("max findings", maxFindings);
        thresholds = everyKind("thresholds", thresholds);
        quietMinutes = everyKind("quiet minutes", quietMinutes);
        requireQuietMinutesAtLeastOne(quietMinutes);
        levers = copyOfLevers(levers);
        Objects.requireNonNull(priority, "priority must not be null");
        priority = List.copyOf(priority);
        requireEveryKindOnce(priority);
    }

    public static MomentReadingConfig defaults() {
        Map<MomentKind, KindThresholds> thresholds = calibratedThresholds();
        Map<MomentKind, Integer> quietMinutes = provisionalQuietMinutes();
        Map<MomentKind, MomentLever> levers = recommendedLevers();
        return new MomentReadingConfig(PROVISIONAL_RECENT_WINDOW_MINUTES, PROVISIONAL_MINIMUM_PLAYED_MINUTES,
                PROVISIONAL_CHECK_EVERY_MINUTES, PROVISIONAL_MAX_FINDINGS, thresholds, quietMinutes, levers,
                PROVISIONAL_PRIORITY);
    }

    private static Map<MomentKind, KindThresholds> calibratedThresholds() {
        Map<MomentKind, KindThresholds> thresholds = new EnumMap<>(MomentKind.class);
        assign(thresholds, MomentKind.MIDFIELD, 0.118, 0.231, 0.250, 0.584);
        assign(thresholds, MomentKind.ATTACK, 0.270, 0.425, 0.365, 0.976);
        assign(thresholds, MomentKind.DEFENCE, 0.270, 0.425, 0.365, 0.976);
        assign(thresholds, MomentKind.CHANCES, 1.385, 2.292, 0.582, 1.158);
        return thresholds;
    }

    private static void assign(Map<MomentKind, KindThresholds> thresholds, MomentKind kind, double firstHalfNotice,
            double firstHalfCritical, double recentNotice, double recentCritical) {
        MomentThresholds firstHalf = new MomentThresholds(firstHalfNotice, firstHalfCritical);
        MomentThresholds recent = new MomentThresholds(recentNotice, recentCritical);
        KindThresholds kindThresholds = new KindThresholds(firstHalf, recent);
        thresholds.put(kind, kindThresholds);
    }

    private static Map<MomentKind, Integer> provisionalQuietMinutes() {
        Map<MomentKind, Integer> quietMinutes = new EnumMap<>(MomentKind.class);
        for (MomentKind kind : MomentKind.values()) {
            quietMinutes.put(kind, PROVISIONAL_QUIET_MINUTES);
        }
        return quietMinutes;
    }

    private static Map<MomentKind, MomentLever> recommendedLevers() {
        Map<MomentKind, MomentLever> levers = new EnumMap<>(MomentKind.class);
        MomentLever midfieldLever = midfieldNumbersLever();
        MomentLever attackLever = styleLever(PlayStyle.POSSESSION);
        MomentLever defensiveLever = styleLever(PlayStyle.DEFENSIVE);
        levers.put(MomentKind.MIDFIELD, midfieldLever);
        levers.put(MomentKind.ATTACK, attackLever);
        levers.put(MomentKind.DEFENCE, defensiveLever);
        levers.put(MomentKind.CHANCES, defensiveLever);
        return levers;
    }

    private static MomentLever midfieldNumbersLever() {
        Optional<Role> sector = Optional.of(Role.MIDFIELDER);
        Optional<PlayStyle> noStyle = Optional.empty();
        return new MomentLever(CoachAdvice.REINFORCE_SECTOR_NUMBERS, sector, noStyle);
    }

    private static MomentLever styleLever(PlayStyle style) {
        Optional<Role> noSector = Optional.empty();
        Optional<PlayStyle> advisedStyle = Optional.of(style);
        return new MomentLever(CoachAdvice.CHANGE_STYLE, noSector, advisedStyle);
    }

    private static <V> Map<MomentKind, V> everyKind(String name, Map<MomentKind, V> values) {
        Objects.requireNonNull(values, name + " must not be null");
        Map<MomentKind, V> copy = new EnumMap<>(MomentKind.class);
        copy.putAll(values);
        if (copy.containsValue(null)) {
            throw new NullPointerException(name + " must not contain null values");
        }
        Set<MomentKind> allKinds = EnumSet.allOf(MomentKind.class);
        if (!copy.keySet().equals(allKinds)) {
            throw new IllegalArgumentException(name + " must have exactly the keys " + allKinds + ", had "
                    + copy.keySet());
        }
        return Collections.unmodifiableMap(copy);
    }

    private static Map<MomentKind, MomentLever> copyOfLevers(Map<MomentKind, MomentLever> levers) {
        Objects.requireNonNull(levers, "levers must not be null");
        Map<MomentKind, MomentLever> copy = new EnumMap<>(MomentKind.class);
        copy.putAll(levers);
        if (copy.containsValue(null)) {
            throw new NullPointerException("levers must not contain null values");
        }
        return Collections.unmodifiableMap(copy);
    }

    private static void requireAtLeastOne(String name, int value) {
        if (value < 1) {
            throw new IllegalArgumentException(name + " must be at least 1, was " + value);
        }
    }

    private static void requireQuietMinutesAtLeastOne(Map<MomentKind, Integer> quietMinutes) {
        quietMinutes.forEach((kind, minutes) -> requireAtLeastOne("quiet minutes of " + kind, minutes));
    }

    private static void requireEveryKindOnce(List<MomentKind> priority) {
        Set<MomentKind> distinct = EnumSet.noneOf(MomentKind.class);
        distinct.addAll(priority);
        boolean isEveryKindOnce = priority.size() == MomentKind.values().length
                && distinct.size() == MomentKind.values().length;
        if (!isEveryKindOnce) {
            throw new IllegalArgumentException("priority must list every moment kind exactly once, was "
                    + priority);
        }
    }
}

package org.tasktelemetry.matchsimulator.calibration.knockout;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutStage;

public record KnockoutReport(KnockoutBenchConfig config, int pairCount, List<KnockoutMatchRecord> matches) {

    private static final double PERCENT = 100.0;
    private static final String HEADING = "Partite a eliminazione: %d, seme %d, %d coppie di squadre di forza vicina%n";
    private static final String STAGE_LINE = "%-48s %6d  (%5.1f%% delle partite)%n";
    private static final String SHOOTOUT_AFTER_EXTRA_TIME_LINE =
            "%-48s %6d su %d  (%5.1f%% di chi arriva ai supplementari)%n";
    private static final String KICKS_LINE = "%-48s %6d su %d  (%5.1f%%)%n";
    private static final String MEAN_LINE = "%-48s %9.2f%n";
    private static final String EXTRA_TIME_GOALS_LINE = "%-48s %6d in %d partite  (%5.2f per partita)%n";

    public KnockoutReport {
        Objects.requireNonNull(config, "config must not be null");
        Objects.requireNonNull(matches, "matches must not be null");
        matches = List.copyOf(matches);
    }

    public long decidedIn(KnockoutStage stage) {
        return matches.stream()
                .filter(match -> match.decidedIn() == stage)
                .count();
    }

    public long reachedExtraTime() {
        return matches.stream()
                .filter(KnockoutMatchRecord::reachedExtraTime)
                .count();
    }

    public long shootoutKicks() {
        return matches.stream()
                .mapToLong(KnockoutMatchRecord::shootoutKicks)
                .sum();
    }

    public long shootoutKicksScored() {
        return matches.stream()
                .mapToLong(KnockoutMatchRecord::shootoutKicksScored)
                .sum();
    }

    public long extraTimeGoals() {
        return matches.stream()
                .mapToLong(KnockoutMatchRecord::extraTimeGoals)
                .sum();
    }

    public double shootoutKickScoringPercent() {
        long scored = shootoutKicksScored();
        long kicks = shootoutKicks();
        return percent(scored, kicks);
    }

    public String render() {
        long total = matches.size();
        long regular = decidedIn(KnockoutStage.REGULATION_TIME);
        long inExtraTime = decidedIn(KnockoutStage.EXTRA_TIME);
        long shootouts = decidedIn(KnockoutStage.SHOOTOUT);
        long extraTime = reachedExtraTime();
        long kicks = shootoutKicks();
        long scoredKicks = shootoutKicksScored();
        long goals = extraTimeGoals();
        String heading = headingLine(total);
        String regularLine = stageLine("Decise ai tempi regolari", regular, total);
        String extraTimeLine = stageLine("Decise ai supplementari", inExtraTime, total);
        String shootoutLine = stageLine("Decise ai rigori", shootouts, total);
        String reachedLine = stageLine("Pari ai 90 minuti (arrivate ai supplementari)", extraTime, total);
        String afterExtraTimeLine = shootoutAfterExtraTimeLine(shootouts, extraTime);
        String kicksLine = scoredKicksLine(scoredKicks, kicks);
        String perShootoutLine = kicksPerShootoutLine(kicks, shootouts);
        String goalsLine = extraTimeGoalsLine(goals, extraTime);
        return heading + regularLine + extraTimeLine + shootoutLine + reachedLine + afterExtraTimeLine + kicksLine
                + perShootoutLine + goalsLine;
    }

    private String headingLine(long total) {
        return String.format(Locale.ROOT, HEADING, total, config.baseSeed(), pairCount);
    }

    private String shootoutAfterExtraTimeLine(long shootouts, long extraTime) {
        double share = percent(shootouts, extraTime);
        return String.format(Locale.ROOT, SHOOTOUT_AFTER_EXTRA_TIME_LINE, "Rigori dopo i supplementari", shootouts,
                extraTime, share);
    }

    private String scoredKicksLine(long scoredKicks, long kicks) {
        double share = percent(scoredKicks, kicks);
        return String.format(Locale.ROOT, KICKS_LINE, "Tiri segnati nella serie dei rigori", scoredKicks, kicks,
                share);
    }

    private String kicksPerShootoutLine(long kicks, long shootouts) {
        double kicksPerShootout = ratio(kicks, shootouts);
        return String.format(Locale.ROOT, MEAN_LINE, "Tiri per serie dei rigori", kicksPerShootout);
    }

    private String extraTimeGoalsLine(long goals, long extraTime) {
        double goalsPerMatch = ratio(goals, extraTime);
        return String.format(Locale.ROOT, EXTRA_TIME_GOALS_LINE, "Gol nei supplementari", goals, extraTime,
                goalsPerMatch);
    }

    private String stageLine(String label, long count, long total) {
        double share = percent(count, total);
        return String.format(Locale.ROOT, STAGE_LINE, label, count, share);
    }

    private static double percent(long part, long whole) {
        return PERCENT * ratio(part, whole);
    }

    private static double ratio(long part, long whole) {
        if (whole == 0) {
            return 0.0;
        }
        return (double) part / whole;
    }
}

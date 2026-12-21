package org.tasktelemetry.matchsimulator.summary.analysis.moment;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.summary.analysis.AnalysisConfig;
import org.tasktelemetry.matchsimulator.summary.analysis.IndicatorGaps;
import org.tasktelemetry.matchsimulator.summary.analysis.IndicatorGapsCalculator;
import org.tasktelemetry.matchsimulator.summary.analysis.MatchIndicators;
import org.tasktelemetry.matchsimulator.summary.analysis.MatchIndicatorsCalculator;
import org.tasktelemetry.matchsimulator.summary.analysis.SideIndicators;
import org.tasktelemetry.matchsimulator.summary.analysis.StyleAdvantages;

public final class MomentReader {

    private static final int SECONDS_PER_MINUTE = 60;
    private static final double EVEN_POSSESSION_SHARE = 0.5;

    private final Team home;
    private final Team away;
    private final MomentReadingConfig reading;
    private final MatchIndicatorsCalculator indicatorsCalculator;
    private final IndicatorGapsCalculator gapsCalculator;
    private final MomentFindingSelector selector;

    public MomentReader(Team home, Team away, AnalysisConfig analysis, MomentReadingConfig reading) {
        this.home = Objects.requireNonNull(home, "home team must not be null");
        this.away = Objects.requireNonNull(away, "away team must not be null");
        Objects.requireNonNull(analysis, "analysis config must not be null");
        this.reading = Objects.requireNonNull(reading, "moment reading config must not be null");
        StyleAdvantages styleAdvantages = analysis.styleAdvantages();
        Map<Role, Integer> referenceMen = analysis.referenceMen();
        this.indicatorsCalculator = new MatchIndicatorsCalculator(analysis);
        this.gapsCalculator = new IndicatorGapsCalculator(styleAdvantages, referenceMen);
        this.selector = new MomentFindingSelector(reading);
    }

    public MomentReading read(List<MatchEvent> events, MatchSide viewpoint, ReadingScope scope) {
        Objects.requireNonNull(events, "events must not be null");
        Objects.requireNonNull(viewpoint, "viewpoint must not be null");
        Objects.requireNonNull(scope, "scope must not be null");
        int playedSeconds = playedSecondsOf(events);
        int playedMinutes = minutesOf(playedSeconds);
        int coveredMinutes = coveredMinutesOf(scope, events, playedMinutes);
        if (isTooEarly(scope, playedMinutes)) {
            return tooEarlyReading(scope, viewpoint, playedMinutes, coveredMinutes);
        }
        MatchIndicators indicators = measureIndicators(scope, events);
        IndicatorGaps gaps = measureGaps(indicators, viewpoint);
        List<MomentFinding> allFindings = selectFindings(gaps, indicators, scope);
        List<MomentFinding> findingsToShow = leadingFindingsToShow(allFindings);
        MomentBaseFigures baseFigures = baseFiguresSeenBy(viewpoint, indicators);
        return new MomentReading(scope, viewpoint, playedMinutes, coveredMinutes, findingsToShow, allFindings,
                baseFigures, false);
    }

    static int playedSecondsOf(List<MatchEvent> events) {
        return events.stream()
                .filter(event -> !event.type().isShootout())
                .mapToInt(MatchEvent::durationSeconds)
                .sum();
    }

    static int minutesOf(int seconds) {
        return seconds / SECONDS_PER_MINUTE;
    }

    private boolean isTooEarly(ReadingScope scope, int playedMinutes) {
        boolean isRecent = scope == ReadingScope.RECENT;
        boolean isBelowMinimum = playedMinutes < reading.minimumPlayedMinutes();
        return isRecent && isBelowMinimum;
    }

    private MomentReading tooEarlyReading(ReadingScope scope, MatchSide viewpoint, int playedMinutes,
            int coveredMinutes) {
        List<MomentFinding> noFindings = List.of();
        MomentBaseFigures evenFigures = new MomentBaseFigures(EVEN_POSSESSION_SHARE, 0.0, 0.0);
        return new MomentReading(scope, viewpoint, playedMinutes, coveredMinutes, noFindings, noFindings,
                evenFigures, true);
    }

    private int coveredMinutesOf(ReadingScope scope, List<MatchEvent> events, int playedMinutes) {
        return switch (scope) {
            case FIRST_HALF -> minutesOfFirstHalf(events);
            case RECENT -> Math.min(reading.recentWindowMinutes(), playedMinutes);
        };
    }

    private int minutesOfFirstHalf(List<MatchEvent> events) {
        List<MatchEvent> firstHalfEvents = firstHalfOf(events);
        int firstHalfSeconds = playedSecondsOf(firstHalfEvents);
        return minutesOf(firstHalfSeconds);
    }

    private MatchIndicators measureIndicators(ReadingScope scope, List<MatchEvent> events) {
        return switch (scope) {
            case FIRST_HALF -> measureFirstHalf(events);
            case RECENT -> measureRecentWindow(events);
        };
    }

    private MatchIndicators measureFirstHalf(List<MatchEvent> events) {
        List<MatchEvent> firstHalfEvents = firstHalfOf(events);
        return indicatorsCalculator.calculate(firstHalfEvents, home, away);
    }

    private MatchIndicators measureRecentWindow(List<MatchEvent> events) {
        int windowSeconds = reading.recentWindowMinutes() * SECONDS_PER_MINUTE;
        return indicatorsCalculator.calculateRecent(events, home, away, windowSeconds);
    }

    private IndicatorGaps measureGaps(MatchIndicators indicators, MatchSide viewpoint) {
        return gapsCalculator.gapsSeenBy(indicators, viewpoint);
    }

    private List<MomentFinding> selectFindings(IndicatorGaps gaps, MatchIndicators indicators,
            ReadingScope scope) {
        return selector.select(gaps, indicators, scope);
    }

    private List<MatchEvent> firstHalfOf(List<MatchEvent> events) {
        for (int index = 0; index < events.size(); index++) {
            if (events.get(index).type() == EventType.FIRST_HALF_END) {
                return events.subList(0, index + 1);
            }
        }
        return events;
    }

    private List<MomentFinding> leadingFindingsToShow(List<MomentFinding> allFindings) {
        return allFindings.stream()
                .limit(reading.maxFindings())
                .toList();
    }

    private MomentBaseFigures baseFiguresSeenBy(MatchSide viewpoint, MatchIndicators indicators) {
        SideIndicators viewpointIndicators = indicators.of(viewpoint);
        MatchSide opponent = viewpoint.opposite();
        SideIndicators opponentIndicators = indicators.of(opponent);
        return new MomentBaseFigures(viewpointIndicators.overallPossessionShare(),
                viewpointIndicators.expectedGoals(), opponentIndicators.expectedGoals());
    }
}

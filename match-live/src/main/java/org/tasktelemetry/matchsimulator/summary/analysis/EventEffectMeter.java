package org.tasktelemetry.matchsimulator.summary.analysis;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;

final class EventEffectMeter {

    private static final Map<EventType, CauseKind> MEASURED_KINDS = measuredKinds();
    private static final int SECONDS_PER_MINUTE = 60;
    private static final double SECONDS_PER_TEN_MINUTES = 600.0;

    private final int windowSeconds;
    private final int minimumSeconds;

    EventEffectMeter(AnalysisConfig config) {
        this.windowSeconds = config.effectWindowMinutes() * SECONDS_PER_MINUTE;
        this.minimumSeconds = config.effectMinimumMinutes() * SECONDS_PER_MINUTE;
    }

    List<EventEffect> measure(List<MatchEvent> playedEvents) {
        List<Span> spans = spansOf(playedEvents);
        List<Span> shots = shotsAmong(spans);
        int totalSeconds = endOfLast(spans);
        return spans.stream()
                .filter(this::isMeasuredKind)
                .map(span -> measureAround(span, shots, totalSeconds))
                .flatMap(Optional::stream)
                .toList();
    }

    private Optional<EventEffect> measureAround(Span span, List<Span> shots, int totalSeconds) {
        int secondsBefore = Math.min(windowSeconds, span.startSeconds());
        int secondsLeft = totalSeconds - span.endSeconds();
        int secondsAfter = Math.min(windowSeconds, secondsLeft);
        boolean isMeasurable = secondsBefore >= minimumSeconds && secondsAfter >= minimumSeconds;
        if (!isMeasurable) {
            return Optional.empty();
        }
        MatchEvent event = span.event();
        MatchSide affectedSide = event.side();
        CauseKind kind = MEASURED_KINDS.get(event.type());
        List<Span> shotsBefore = shotsBefore(shots, span, secondsBefore);
        List<Span> shotsAfter = shotsAfter(shots, span, secondsAfter);
        double gapBefore = gapPerTenMinutes(shotsBefore, affectedSide, secondsBefore);
        double gapAfter = gapPerTenMinutes(shotsAfter, affectedSide, secondsAfter);
        int minute = event.time().minute();
        int minutesBefore = secondsBefore / SECONDS_PER_MINUTE;
        int minutesAfter = secondsAfter / SECONDS_PER_MINUTE;
        Optional<PlayStyle> previousStyle = previousStyleOf(event);
        Optional<PlayStyle> newStyle = newStyleOf(event);
        EventEffect effect = new EventEffect(kind, affectedSide, minute, gapBefore, gapAfter, minutesBefore,
                minutesAfter, previousStyle, newStyle);
        return Optional.of(effect);
    }

    private Optional<PlayStyle> previousStyleOf(MatchEvent event) {
        if (event.detail() instanceof EventDetail.StyleChange change) {
            return Optional.of(change.from());
        }
        return Optional.empty();
    }

    private Optional<PlayStyle> newStyleOf(MatchEvent event) {
        if (event.detail() instanceof EventDetail.StyleChange change) {
            return Optional.of(change.to());
        }
        return Optional.empty();
    }

    private List<Span> shotsBefore(List<Span> shots, Span span, int secondsBefore) {
        int windowStart = span.startSeconds() - secondsBefore;
        return shots.stream()
                .filter(shot -> shot.index() < span.index() && shot.startSeconds() >= windowStart)
                .toList();
    }

    private List<Span> shotsAfter(List<Span> shots, Span span, int secondsAfter) {
        int windowEnd = span.endSeconds() + secondsAfter;
        return shots.stream()
                .filter(shot -> shot.index() > span.index() && shot.startSeconds() <= windowEnd)
                .toList();
    }

    private double gapPerTenMinutes(List<Span> shots, MatchSide side, int measuredSeconds) {
        double expectedGoalsOfSide = expectedGoalsOf(shots, side);
        MatchSide opponent = side.opposite();
        double expectedGoalsOfOpponent = expectedGoalsOf(shots, opponent);
        double gap = expectedGoalsOfSide - expectedGoalsOfOpponent;
        return gap / measuredSeconds * SECONDS_PER_TEN_MINUTES;
    }

    private double expectedGoalsOf(List<Span> shots, MatchSide side) {
        return shots.stream()
                .filter(shot -> shot.event().side() == side)
                .mapToDouble(shot -> shot.event().expectedGoals())
                .sum();
    }

    private boolean isMeasuredKind(Span span) {
        return MEASURED_KINDS.containsKey(span.event().type());
    }

    private List<Span> shotsAmong(List<Span> spans) {
        return spans.stream()
                .filter(span -> span.event().type().isShot())
                .toList();
    }

    private int endOfLast(List<Span> spans) {
        if (spans.isEmpty()) {
            return 0;
        }
        int lastIndex = spans.size() - 1;
        Span last = spans.get(lastIndex);
        return last.endSeconds();
    }

    private List<Span> spansOf(List<MatchEvent> playedEvents) {
        List<Span> spans = new ArrayList<>();
        int startSeconds = 0;
        for (int index = 0; index < playedEvents.size(); index++) {
            MatchEvent event = playedEvents.get(index);
            int endSeconds = startSeconds + event.durationSeconds();
            Span span = new Span(index, event, startSeconds, endSeconds);
            spans.add(span);
            startSeconds = endSeconds;
        }
        return spans;
    }

    private static Map<EventType, CauseKind> measuredKinds() {
        Map<EventType, CauseKind> kinds = new EnumMap<>(EventType.class);
        kinds.put(EventType.RED_CARD, CauseKind.DISMISSAL);
        kinds.put(EventType.SECOND_YELLOW_CARD, CauseKind.DISMISSAL);
        kinds.put(EventType.INJURY, CauseKind.INJURY);
        kinds.put(EventType.STYLE_CHANGED, CauseKind.STYLE_CHANGE);
        return Collections.unmodifiableMap(kinds);
    }

    private record Span(int index, MatchEvent event, int startSeconds, int endSeconds) {
    }
}

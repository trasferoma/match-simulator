package org.tasktelemetry.matchsimulator.narration.highlights;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.ShotProfile;
import org.tasktelemetry.matchsimulator.narration.NarratedEventFilter;

public final class HighlightsSelector {

    private static final int DISTANCE_OF_A_FOLLOW_UP_PAIR = 1;
    private static final int NOTHING_DECIDED = -1;
    private static final int NOTHING_ABSORBED = -1;

    private final HighlightsConfig config;
    private final NarratedEventFilter filter;
    private final ReplayMode replayMode;

    public HighlightsSelector(HighlightsConfig config, NarratedEventFilter filter) {
        this(config, filter, ReplayMode.WITHOUT_REPLAYS);
    }

    private HighlightsSelector(HighlightsConfig config, NarratedEventFilter filter, ReplayMode replayMode) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.filter = Objects.requireNonNull(filter, "filter must not be null");
        this.replayMode = replayMode;
    }

    public static HighlightsSelector withReplays(HighlightsConfig config, NarratedEventFilter filter) {
        return new HighlightsSelector(config, filter, ReplayMode.WITH_REPLAYS);
    }

    public int lookAhead() {
        int farthestChanceReach = Math.max(config.maxPreparationLines(), config.consequenceWindow());
        return Math.max(farthestChanceReach, DISTANCE_OF_A_FOLLOW_UP_PAIR);
    }

    public int findLastDecidedPosition(List<MatchEvent> events) {
        int eventsToWaitFor = lookAhead();
        return filter.indicesBeforeIgnoringPlayerState(events, events.size())
                .skip(eventsToWaitFor)
                .map(position -> position - 1)
                .findFirst()
                .orElse(NOTHING_DECIDED);
    }

    public List<HighlightSegment> select(List<MatchEvent> events) {
        Objects.requireNonNull(events, "events must not be null");
        ToldEvents told = findToldEvents(events);
        List<HighlightSegment> segments = groupIntoSegments(events, told.indices());
        return switch (replayMode) {
            case WITHOUT_REPLAYS -> segments;
            case WITH_REPLAYS -> fuseIntoReplays(segments, events, told);
        };
    }

    private ToldEvents findToldEvents(List<MatchEvent> events) {
        Set<Integer> toldIndices = new TreeSet<>();
        List<IndexRange> chanceWindows = new ArrayList<>();
        for (int index = 0; index < events.size(); index++) {
            Set<Integer> indicesToTell = findIndicesToTell(events, index, toldIndices);
            toldIndices.addAll(indicesToTell);
            if (isChance(events.get(index))) {
                int recoveryIndex = Collections.min(indicesToTell);
                IndexRange window = new IndexRange(recoveryIndex, index);
                chanceWindows.add(window);
            }
        }
        return new ToldEvents(toldIndices, chanceWindows);
    }

    private Set<Integer> findIndicesToTell(List<MatchEvent> events, int index, Set<Integer> toldIndices) {
        MatchEvent event = events.get(index);
        HighlightTreatment treatment = config.treatmentOf(event.type());
        return switch (treatment) {
            case CHANCE -> findIndicesOfChance(events, index, toldIndices);
            case ONE_LINE -> findIndicesOfOneLineEvent(events, index);
            case ONE_LINE_IF_LINKED_TO_CHANCE -> findIndicesOfLinkedEvent(events, index);
            case ONE_LINE_IF_EXHAUSTED -> findIndicesOfExhaustionEvent(event, index);
            case ANIMATION_ONLY -> Set.of();
        };
    }

    private Set<Integer> findIndicesOfExhaustionEvent(MatchEvent event, int index) {
        if (filter.isEvidentFatigue(event)) {
            return Set.of(index);
        }
        return Set.of();
    }

    private Set<Integer> findIndicesOfChance(List<MatchEvent> events, int shotIndex, Set<Integer> toldIndices) {
        List<Integer> preparingIndices = findPreparingIndices(events, shotIndex, toldIndices);
        Set<Integer> indices = new TreeSet<>(preparingIndices);
        indices.add(shotIndex);
        return indices;
    }

    private List<Integer> findPreparingIndices(List<MatchEvent> events, int shotIndex, Set<Integer> toldIndices) {
        MatchEvent shot = events.get(shotIndex);
        if (isPenaltyKick(shot)) {
            OptionalInt foulIndex = findPenaltyFoulBefore(events, shotIndex);
            if (foulIndex.isPresent()) {
                return findPenaltyPreparingIndices(events, foulIndex.getAsInt(), shotIndex);
            }
        }
        return findOpenPlayPreparingIndices(events, shotIndex, toldIndices);
    }

    private List<Integer> findOpenPlayPreparingIndices(List<MatchEvent> events, int shotIndex,
            Set<Integer> toldIndices) {
        int maxLines = config.maxPreparationLines();
        List<Integer> candidates = filter.findEventsPreparing(events, shotIndex, maxLines);
        return candidates.stream()
                .takeWhile(index -> !toldIndices.contains(index))
                .toList();
    }

    private List<Integer> findPenaltyPreparingIndices(List<MatchEvent> events, int foulIndex, int shotIndex) {
        int firstIndex = filter.indicesBeforeIgnoringPlayerState(events, shotIndex)
                .limit(config.maxPreparationLines())
                .takeWhile(index -> index >= foulIndex)
                .min()
                .orElse(shotIndex);
        return IntStream.range(firstIndex, shotIndex).boxed().toList();
    }

    private OptionalInt findPenaltyFoulBefore(List<MatchEvent> events, int shotIndex) {
        return IntStream.iterate(shotIndex - 1, index -> index >= 0, index -> index - 1)
                .filter(index -> filter.awardsPenalty(events.get(index)))
                .findFirst();
    }

    private boolean isPenaltyKick(MatchEvent shot) {
        return switch (shot.detail()) {
            case EventDetail.Shot detail -> isPenalty(detail.profile());
            case EventDetail.Save detail -> isPenalty(detail.profile());
            case EventDetail.Goal detail -> isPenalty(detail.profile());
            default -> false;
        };
    }

    private boolean isPenalty(ShotProfile profile) {
        return profile.penalty();
    }

    private Set<Integer> findIndicesOfOneLineEvent(List<MatchEvent> events, int index) {
        OptionalInt previousIndex = filter.findPreviousIndexIgnoringPlayerState(events, index);
        if (previousIndex.isPresent() && completesPair(events, previousIndex.getAsInt(), index)) {
            return indicesBetween(previousIndex.getAsInt(), index);
        }
        return Set.of(index);
    }

    private boolean completesPair(List<MatchEvent> events, int previousIndex, int index) {
        return completesFoulAndCard(events, previousIndex, index)
                || completesInjuryAndSubstitution(events, previousIndex, index);
    }

    private boolean completesFoulAndCard(List<MatchEvent> events, int foulIndex, int cardIndex) {
        MatchEvent card = events.get(cardIndex);
        MatchEvent foul = events.get(foulIndex);
        boolean isCard = card.type().isCard();
        boolean isFoul = foul.type() == EventType.FOUL;
        return isCard && isFoul && filter.isFollowedByCardForTheSamePlayer(events, foulIndex);
    }

    private boolean completesInjuryAndSubstitution(List<MatchEvent> events, int injuryIndex, int substitutionIndex) {
        MatchEvent substitution = events.get(substitutionIndex);
        MatchEvent injury = events.get(injuryIndex);
        boolean isSubstitution = substitution.type() == EventType.SUBSTITUTION;
        boolean isInjury = injury.type() == EventType.INJURY;
        boolean isTheInjuredLeaving = injury.participants().primary().equals(substitution.participants().primary());
        return isSubstitution && isInjury && isTheInjuredLeaving && haveTheSamePrimarySide(injury, substitution);
    }

    private boolean haveTheSamePrimarySide(MatchEvent first, MatchEvent second) {
        return first.participants().primarySide().equals(second.participants().primarySide());
    }

    private Set<Integer> findIndicesOfLinkedEvent(List<MatchEvent> events, int index) {
        OptionalInt chanceIndex = findChanceLinkedTo(events, index);
        if (chanceIndex.isPresent()) {
            int firstIndexAfterTheShot = chanceIndex.getAsInt() + 1;
            return indicesBetween(firstIndexAfterTheShot, index);
        }
        if (isInAStoppingZone(events.get(index))) {
            return Set.of(index);
        }
        return Set.of();
    }

    private OptionalInt findChanceLinkedTo(List<MatchEvent> events, int consequenceIndex) {
        MatchEvent consequence = events.get(consequenceIndex);
        return filter.indicesBeforeIgnoringPlayerState(events, consequenceIndex)
                .limit(config.consequenceWindow())
                .takeWhile(index -> isPartOfTheSameAttack(events.get(index), consequence))
                .filter(index -> isChance(events.get(index)))
                .findFirst();
    }

    private boolean isPartOfTheSameAttack(MatchEvent candidate, MatchEvent consequence) {
        return candidate.side() == consequence.side() && !filter.isKickOff(candidate);
    }

    private boolean isChance(MatchEvent event) {
        return config.treatmentOf(event.type()) == HighlightTreatment.CHANCE;
    }

    private boolean isInAStoppingZone(MatchEvent event) {
        return config.alsoStopsInZones(event.type()).contains(event.zoneRole());
    }

    private Set<Integer> indicesBetween(int firstIndex, int lastIndex) {
        Set<Integer> indices = new TreeSet<>();
        IntStream.rangeClosed(firstIndex, lastIndex).forEach(indices::add);
        return indices;
    }

    private List<HighlightSegment> groupIntoSegments(List<MatchEvent> events, Set<Integer> toldIndices) {
        List<HighlightSegment> segments = new ArrayList<>();
        int index = 0;
        while (index < events.size()) {
            HighlightSegment segment = findSegmentStartingAt(events, index, toldIndices);
            segments.add(segment);
            index += segment.events().size();
        }
        return List.copyOf(segments);
    }

    private HighlightSegment findSegmentStartingAt(List<MatchEvent> events, int index, Set<Integer> toldIndices) {
        if (!toldIndices.contains(index)) {
            MatchEvent frameEvent = events.get(index);
            return new HighlightSegment.Frame(frameEvent);
        }
        long toldRunLength = IntStream.range(index, events.size()).takeWhile(toldIndices::contains).count();
        int endIndex = index + (int) toldRunLength;
        List<MatchEvent> stopEvents = events.subList(index, endIndex);
        boolean containsChance = stopEvents.stream().anyMatch(this::isChance);
        return new HighlightSegment.Stop(stopEvents, containsChance);
    }

    private List<HighlightSegment> fuseIntoReplays(List<HighlightSegment> segments, List<MatchEvent> events,
            ToldEvents told) {
        List<IndexRange> segmentRanges = findRangesOf(segments);
        List<ReplayArea> areas = findReplayAreas(told.chanceWindows(), segmentRanges);
        Map<Integer, ReplayArea> areaByFirstIndex = indexByFirstIndex(areas);
        List<HighlightSegment> fused = new ArrayList<>();
        int lastAbsorbedIndex = NOTHING_ABSORBED;
        for (int segmentIndex = 0; segmentIndex < segments.size(); segmentIndex++) {
            IndexRange range = segmentRanges.get(segmentIndex);
            ReplayArea area = areaByFirstIndex.get(range.first());
            boolean isAbsorbed = range.first() <= lastAbsorbedIndex;
            if (area != null) {
                List<HighlightSegment> replaced = findSegmentsWithin(area.segments(), segments, segmentRanges);
                HighlightSegment replayStop = buildReplayStop(area, events, told.indices(), replaced);
                fused.add(replayStop);
                lastAbsorbedIndex = area.segments().last();
            } else if (!isAbsorbed) {
                HighlightSegment keptSegment = segments.get(segmentIndex);
                fused.add(keptSegment);
            }
        }
        return List.copyOf(fused);
    }

    private List<IndexRange> findRangesOf(List<HighlightSegment> segments) {
        List<IndexRange> ranges = new ArrayList<>();
        int firstIndex = 0;
        for (HighlightSegment segment : segments) {
            int lastIndex = firstIndex + segment.events().size() - 1;
            IndexRange range = new IndexRange(firstIndex, lastIndex);
            ranges.add(range);
            firstIndex = lastIndex + 1;
        }
        return ranges;
    }

    private List<ReplayArea> findReplayAreas(List<IndexRange> chanceWindows, List<IndexRange> segmentRanges) {
        List<ReplayArea> areas = new ArrayList<>();
        for (IndexRange window : chanceWindows) {
            ReplayArea area = findAreaCovering(window, segmentRanges);
            if (sharesSegmentsWithThePrevious(area, areas)) {
                int lastAreaIndex = areas.size() - 1;
                ReplayArea merged = areas.get(lastAreaIndex).mergedWith(area);
                areas.set(lastAreaIndex, merged);
            } else {
                areas.add(area);
            }
        }
        return areas;
    }

    private boolean sharesSegmentsWithThePrevious(ReplayArea area, List<ReplayArea> areas) {
        if (areas.isEmpty()) {
            return false;
        }
        int lastAreaIndex = areas.size() - 1;
        ReplayArea previous = areas.get(lastAreaIndex);
        return area.segments().overlaps(previous.segments());
    }

    private ReplayArea findAreaCovering(IndexRange window, List<IndexRange> segmentRanges) {
        IndexRange firstSegment = findRangeContaining(window.first(), segmentRanges);
        IndexRange lastSegment = findRangeContaining(window.last(), segmentRanges);
        IndexRange coveredSegments = new IndexRange(firstSegment.first(), lastSegment.last());
        return new ReplayArea(coveredSegments, window);
    }

    private IndexRange findRangeContaining(int index, List<IndexRange> ranges) {
        return ranges.stream()
                .filter(range -> range.contains(index))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("no segment contains the told event " + index));
    }

    private Map<Integer, ReplayArea> indexByFirstIndex(List<ReplayArea> areas) {
        Map<Integer, ReplayArea> areaByFirstIndex = new HashMap<>();
        for (ReplayArea area : areas) {
            areaByFirstIndex.put(area.segments().first(), area);
        }
        return areaByFirstIndex;
    }

    private List<HighlightSegment> findSegmentsWithin(IndexRange covered, List<HighlightSegment> segments,
            List<IndexRange> segmentRanges) {
        return IntStream.range(0, segments.size())
                .filter(segmentIndex -> covered.encloses(segmentRanges.get(segmentIndex)))
                .mapToObj(segments::get)
                .toList();
    }

    private HighlightSegment buildReplayStop(ReplayArea area, List<MatchEvent> events, Set<Integer> toldIndices,
            List<HighlightSegment> replaced) {
        IndexRange covered = area.segments();
        IndexRange window = area.window();
        List<MatchEvent> stopEvents = events.subList(covered.first(), covered.last() + 1);
        List<MatchEvent> silentEvents = findUntoldEvents(events, covered, toldIndices);
        int replayStart = window.first() - covered.first();
        int replayEnd = window.last() - covered.first();
        return new HighlightSegment.ReplayStop(stopEvents, silentEvents, replayStart, replayEnd, replaced);
    }

    private List<MatchEvent> findUntoldEvents(List<MatchEvent> events, IndexRange covered, Set<Integer> toldIndices) {
        return IntStream.rangeClosed(covered.first(), covered.last())
                .filter(index -> !toldIndices.contains(index))
                .mapToObj(events::get)
                .toList();
    }

    private enum ReplayMode {
        WITHOUT_REPLAYS,
        WITH_REPLAYS
    }

    private record ToldEvents(Set<Integer> indices, List<IndexRange> chanceWindows) {
    }

    private record IndexRange(int first, int last) {

        boolean contains(int index) {
            return first <= index && index <= last;
        }

        boolean encloses(IndexRange other) {
            return first <= other.first && other.last <= last;
        }

        boolean overlaps(IndexRange other) {
            return first <= other.last && other.first <= last;
        }

        IndexRange spanningWith(IndexRange other) {
            int spanFirst = Math.min(first, other.first);
            int spanLast = Math.max(last, other.last);
            return new IndexRange(spanFirst, spanLast);
        }
    }

    private record ReplayArea(IndexRange segments, IndexRange window) {

        ReplayArea mergedWith(ReplayArea other) {
            IndexRange mergedSegments = segments.spanningWith(other.segments);
            IndexRange mergedWindow = window.spanningWith(other.window);
            return new ReplayArea(mergedSegments, mergedWindow);
        }
    }
}

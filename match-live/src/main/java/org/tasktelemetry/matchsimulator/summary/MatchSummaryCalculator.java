package org.tasktelemetry.matchsimulator.summary;

import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutResult;
import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutResultReader;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.summary.analysis.MatchAnalysis;
import org.tasktelemetry.matchsimulator.summary.analysis.MatchAnalysisCalculator;

public final class MatchSummaryCalculator {

    private static final Set<EventType> CROSS_TYPES = EnumSet.of(EventType.CROSS_COMPLETED, EventType.CROSS_FAILED,
            EventType.CROSS_DEFLECTED_TO_CORNER);
    private static final Set<EventType> SHOT_ON_TARGET_TYPES = EnumSet.of(EventType.GOAL, EventType.SHOT_SAVED);
    private static final Set<EventType> YELLOW_TYPES = EnumSet.of(EventType.YELLOW_CARD,
            EventType.SECOND_YELLOW_CARD);
    private static final Set<EventType> RED_TYPES = EnumSet.of(EventType.RED_CARD, EventType.SECOND_YELLOW_CARD);
    private static final Set<EventType> DIRECT_RED_TYPES = EnumSet.of(EventType.RED_CARD);
    private static final Set<EventType> SECOND_YELLOW_TYPES = EnumSet.of(EventType.SECOND_YELLOW_CARD);
    private static final Set<EventType> DEFLECTED_CROSS_TYPES = EnumSet.of(EventType.CROSS_DEFLECTED_TO_CORNER);
    private static final Set<EventType> FOUL_TYPES = EnumSet.of(EventType.FOUL);
    private static final Set<EventType> CORNER_TYPES = EnumSet.of(EventType.CORNER_KICK);
    private static final Set<EventType> SUBSTITUTION_TYPES = EnumSet.of(EventType.SUBSTITUTION);
    private static final Set<EventType> OFFSIDE_TYPES = EnumSet.of(EventType.OFFSIDE);
    private static final Set<EventType> INJURY_TYPES = EnumSet.of(EventType.INJURY);

    private static final MatchAnalysisCalculator WITHOUT_ANALYSIS = null;

    private final KnockoutResultReader knockoutResultReader = new KnockoutResultReader();
    private final MatchTallyCalculator tallyCalculator = new MatchTallyCalculator();
    private final MatchRatingCalculator ratingCalculator;
    private final MatchAnalysisCalculator analysisCalculator;

    public MatchSummaryCalculator() {
        this(MatchRatingCalculator.standard());
    }

    public MatchSummaryCalculator(MatchRatingCalculator ratingCalculator) {
        this(ratingCalculator, WITHOUT_ANALYSIS);
    }

    private MatchSummaryCalculator(MatchRatingCalculator ratingCalculator, MatchAnalysisCalculator analysisCalculator) {
        this.ratingCalculator = Objects.requireNonNull(ratingCalculator, "rating calculator must not be null");
        this.analysisCalculator = analysisCalculator;
    }

    public static MatchSummaryCalculator withAnalysis() {
        MatchRatingCalculator ratingCalculator = MatchRatingCalculator.standard();
        MatchAnalysisCalculator analysisCalculator = MatchAnalysisCalculator.standard();
        return new MatchSummaryCalculator(ratingCalculator, analysisCalculator);
    }

    public MatchSummary summarizeKnockout(List<MatchEvent> events, Team home, Team away) {
        MatchSummary summary = summarizeKnockout(events);
        return withRatingsAndTallies(summary, events, home, away);
    }

    public MatchSummary summarize(List<MatchEvent> events, Team home, Team away) {
        MatchSummary summary = summarize(events);
        return withRatingsAndTallies(summary, events, home, away);
    }

    public MatchSummary summarizeKnockout(List<MatchEvent> events) {
        MatchSummary summary = summarize(events);
        KnockoutResult result = knockoutResultReader.read(events);
        return summary.withKnockoutResult(result);
    }

    public MatchSummary summarize(List<MatchEvent> events) {
        Objects.requireNonNull(events, "events must not be null");
        List<ScoredGoal> goals = listScoredGoals(events);
        TeamStatistics home = calculateStatistics(events, MatchSide.HOME);
        TeamStatistics away = calculateStatistics(events, MatchSide.AWAY);
        Suspension suspension = findSuspension(events);
        List<TimedOccurrence> occurrences = listOccurrences(events);
        List<MatchIncident> incidents = listIncidents(occurrences);
        return new MatchSummary(goals, home, away, suspension, incidents, occurrences);
    }

    private MatchSummary withRatingsAndTallies(MatchSummary summary, List<MatchEvent> events, Team home, Team away) {
        MatchRatings ratings = ratingCalculator.calculate(events, home, away);
        MatchTallies tallies = tallyCalculator.calculate(events, home, away);
        MatchSummary withRatingsAndTallies = summary.withRatings(ratings).withTallies(tallies);
        if (analysisCalculator == WITHOUT_ANALYSIS) {
            return withRatingsAndTallies;
        }
        MatchAnalysis analysis = analysisCalculator.analyze(withRatingsAndTallies, events, home, away);
        return withRatingsAndTallies.withAnalysis(analysis);
    }

    private List<TimedOccurrence> listOccurrences(List<MatchEvent> events) {
        return events.stream()
                .filter(this::isTimedOccurrence)
                .map(this::toTimedOccurrence)
                .toList();
    }

    private boolean isTimedOccurrence(MatchEvent event) {
        EventType type = event.type();
        return type.isCard() || INJURY_TYPES.contains(type) || SUBSTITUTION_TYPES.contains(type);
    }

    private TimedOccurrence toTimedOccurrence(MatchEvent event) {
        Player player = event.participants().primary()
                .orElseThrow(() -> new IllegalStateException("an occurrence event must name its player: " + event));
        return switch (event.type()) {
            case YELLOW_CARD -> new TimedOccurrence.YellowCard(event.side(), event.time(), player);
            case RED_CARD -> new TimedOccurrence.Dismissal(event.side(), event.time(), player, false);
            case SECOND_YELLOW_CARD -> new TimedOccurrence.Dismissal(event.side(), event.time(), player, true);
            case INJURY -> toInjury(event, player);
            case SUBSTITUTION -> toSubstitution(event, player);
            default -> throw new IllegalStateException("event is not a timed occurrence: " + event);
        };
    }

    private TimedOccurrence toInjury(MatchEvent injury, Player player) {
        if (injury.detail() instanceof EventDetail.PlayerInjured detail) {
            return new TimedOccurrence.Injury(injury.side(), injury.time(), player, detail.severity());
        }
        throw new IllegalStateException("an injury event must carry the injury detail: " + injury);
    }

    private TimedOccurrence toSubstitution(MatchEvent substitution, Player leaving) {
        Player entering = substitution.participants().secondary()
                .orElseThrow(() -> new IllegalStateException(
                        "a substitution event must name the entering player: " + substitution));
        return new TimedOccurrence.Substitution(substitution.side(), substitution.time(), leaving, entering);
    }

    private List<MatchIncident> listIncidents(List<TimedOccurrence> occurrences) {
        return occurrences.stream()
                .filter(this::isIncident)
                .map(this::toIncident)
                .toList();
    }

    private boolean isIncident(TimedOccurrence occurrence) {
        return occurrence instanceof TimedOccurrence.Dismissal || occurrence instanceof TimedOccurrence.Injury;
    }

    private MatchIncident toIncident(TimedOccurrence occurrence) {
        return switch (occurrence) {
            case TimedOccurrence.Dismissal dismissal -> new MatchIncident.SentOff(dismissal.side(), dismissal.player());
            case TimedOccurrence.Injury injury ->
                    new MatchIncident.Injured(injury.side(), injury.player(), injury.severity());
            default -> throw new IllegalStateException("occurrence is not an incident: " + occurrence);
        };
    }

    private Suspension findSuspension(List<MatchEvent> events) {
        return events.stream()
                .filter(event -> event.type() == EventType.MATCH_SUSPENDED)
                .findFirst()
                .map(this::toSuspension)
                .orElse(null);
    }

    private Suspension toSuspension(MatchEvent suspended) {
        if (suspended.detail() instanceof EventDetail.Suspension detail) {
            return new Suspension(detail.responsibleSide(), detail.officialScore(), suspended.time());
        }
        throw new IllegalStateException("a suspension event must carry the suspension detail: " + suspended);
    }

    private List<ScoredGoal> listScoredGoals(List<MatchEvent> events) {
        return events.stream()
                .filter(event -> event.type() == EventType.GOAL)
                .map(this::toScoredGoal)
                .toList();
    }

    private ScoredGoal toScoredGoal(MatchEvent goal) {
        Player scorer = goal.participants().primary()
                .orElseThrow(() -> new IllegalStateException("a goal event must name its scorer: " + goal));
        boolean penalty = isPenalty(goal);
        return new ScoredGoal(goal.side(), scorer, goal.time(), penalty);
    }

    private boolean isPenalty(MatchEvent goal) {
        return goal.detail() instanceof EventDetail.Goal detail && detail.profile().penalty();
    }

    private TeamStatistics calculateStatistics(List<MatchEvent> events, MatchSide side) {
        List<MatchEvent> sideEvents = selectEventsOf(events, side);
        int shots = countShots(sideEvents);
        int shotsOnTarget = countShotsOnTarget(sideEvents);
        double expectedGoals = sumExpectedGoals(sideEvents);
        int possessionSeconds = sumPossessionSeconds(sideEvents);
        ContourCounters contour = calculateContour(events, side);
        return new TeamStatistics(shots, shotsOnTarget, expectedGoals, possessionSeconds, contour);
    }

    private ContourCounters calculateContour(List<MatchEvent> events, MatchSide side) {
        List<MatchEvent> sideEvents = selectEventsOf(events, side);
        List<MatchEvent> fouledSideEvents = selectEventsOf(events, side.opposite());
        int corners = countOfTypes(sideEvents, CORNER_TYPES);
        int crosses = countOpenPlayCrosses(sideEvents);
        int fouls = countOfTypes(fouledSideEvents, FOUL_TYPES);
        int yellowCards = countOfTypes(sideEvents, YELLOW_TYPES);
        int redCards = countOfTypes(sideEvents, RED_TYPES);
        int substitutions = countOfTypes(sideEvents, SUBSTITUTION_TYPES);
        int offsides = countOfTypes(sideEvents, OFFSIDE_TYPES);
        int penalties = countPenaltiesAwarded(sideEvents);
        int injuries = countOfTypes(sideEvents, INJURY_TYPES);
        int directRedCards = countOfTypes(sideEvents, DIRECT_RED_TYPES);
        int secondYellowCards = countOfTypes(sideEvents, SECOND_YELLOW_TYPES);
        int deflectedCrosses = countOfTypes(sideEvents, DEFLECTED_CROSS_TYPES);
        return new ContourCounters(corners, crosses, fouls, yellowCards, redCards, offsides, substitutions, penalties,
                injuries, directRedCards, secondYellowCards, deflectedCrosses);
    }

    private List<MatchEvent> selectEventsOf(List<MatchEvent> events, MatchSide side) {
        return events.stream().filter(event -> event.side() == side).toList();
    }

    private int countShots(List<MatchEvent> sideEvents) {
        return (int) sideEvents.stream().filter(event -> event.type().isShot()).count();
    }

    private int countShotsOnTarget(List<MatchEvent> sideEvents) {
        return countOfTypes(sideEvents, SHOT_ON_TARGET_TYPES);
    }

    private int countOpenPlayCrosses(List<MatchEvent> sideEvents) {
        return (int) sideEvents.stream()
                .filter(event -> CROSS_TYPES.contains(event.type()))
                .filter(event -> event.phase() != PlayPhase.SET_PIECE)
                .count();
    }

    private int countPenaltiesAwarded(List<MatchEvent> sideEvents) {
        return (int) sideEvents.stream()
                .filter(event -> event.detail() instanceof EventDetail.Foul foul && foul.penalty())
                .count();
    }

    private int countOfTypes(List<MatchEvent> events, Set<EventType> types) {
        return (int) events.stream().filter(event -> types.contains(event.type())).count();
    }

    private double sumExpectedGoals(List<MatchEvent> sideEvents) {
        return sideEvents.stream()
                .filter(event -> event.type().isShot())
                .mapToDouble(MatchEvent::expectedGoals)
                .sum();
    }

    private int sumPossessionSeconds(List<MatchEvent> sideEvents) {
        return sideEvents.stream()
                .filter(event -> event.type().countsForPossession())
                .mapToInt(MatchEvent::durationSeconds)
                .sum();
    }
}

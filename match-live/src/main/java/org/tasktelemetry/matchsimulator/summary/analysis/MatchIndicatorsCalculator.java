package org.tasktelemetry.matchsimulator.summary.analysis;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

import org.tasktelemetry.matchsimulator.coach.config.StylePrudenceScale;
import org.tasktelemetry.matchsimulator.coach.reading.LineupReader;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.ShotKind;
import org.tasktelemetry.matchsimulator.engine.event.ShotProfile;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

public final class MatchIndicatorsCalculator {

    private static final double EVEN_SHARE = 0.5;

    private final LineupReader lineupReader;
    private final EventEffectMeter effectMeter;

    public MatchIndicatorsCalculator(AnalysisConfig config) {
        Objects.requireNonNull(config, "config must not be null");
        StylePrudenceScale styleScale = StylePrudenceScale.defaults();
        this.lineupReader = new LineupReader(styleScale);
        this.effectMeter = new EventEffectMeter(config);
    }

    public MatchIndicators calculate(List<MatchEvent> events, Team home, Team away) {
        Objects.requireNonNull(events, "events must not be null");
        Objects.requireNonNull(home, "home team must not be null");
        Objects.requireNonNull(away, "away team must not be null");
        List<MatchEvent> playedEvents = PlayedEvents.of(events);
        List<EventEffect> effects = effectMeter.measure(playedEvents);
        SideIndicators homeIndicators = indicatorsOf(MatchSide.HOME, home, playedEvents, 0, effects);
        SideIndicators awayIndicators = indicatorsOf(MatchSide.AWAY, away, playedEvents, 0, effects);
        return new MatchIndicators(homeIndicators, awayIndicators);
    }

    public MatchIndicators calculateRecent(List<MatchEvent> events, Team home, Team away, int windowSeconds) {
        Objects.requireNonNull(events, "events must not be null");
        Objects.requireNonNull(home, "home team must not be null");
        Objects.requireNonNull(away, "away team must not be null");
        if (windowSeconds < 1) {
            throw new IllegalArgumentException("windowSeconds must be at least 1, but was " + windowSeconds);
        }
        List<MatchEvent> playedEvents = PlayedEvents.of(events);
        int firstIncludedIndex = firstEventStartingInsideWindow(playedEvents, windowSeconds);
        List<EventEffect> noEffects = List.of();
        SideIndicators homeIndicators = indicatorsOf(MatchSide.HOME, home, playedEvents, firstIncludedIndex,
                noEffects);
        SideIndicators awayIndicators = indicatorsOf(MatchSide.AWAY, away, playedEvents, firstIncludedIndex,
                noEffects);
        return new MatchIndicators(homeIndicators, awayIndicators);
    }

    private int firstEventStartingInsideWindow(List<MatchEvent> playedEvents, int windowSeconds) {
        int totalSeconds = totalSecondsOf(playedEvents);
        int windowStartSecond = totalSeconds - windowSeconds;
        int eventStartSecond = 0;
        for (int index = 0; index < playedEvents.size(); index++) {
            if (eventStartSecond >= windowStartSecond) {
                return index;
            }
            eventStartSecond += playedEvents.get(index).durationSeconds();
        }
        return playedEvents.size();
    }

    private int totalSecondsOf(List<MatchEvent> playedEvents) {
        return playedEvents.stream()
                .mapToInt(MatchEvent::durationSeconds)
                .sum();
    }

    private SideIndicators indicatorsOf(MatchSide side, Team team, List<MatchEvent> allPlayedEvents,
            int firstIncludedIndex, List<EventEffect> effects) {
        SectorTimeline timeline = readSectorTimeline(side, team, allPlayedEvents, firstIncludedIndex);
        List<MatchEvent> playedEvents = allPlayedEvents.subList(firstIncludedIndex, allPlayedEvents.size());
        Map<Role, Double> averageMen = averageMenBySector(timeline);
        Map<Role, Double> averageQuality = averageQualityBySector(timeline);
        Map<Role, Double> duelsWonShare = calculateDuelsWonShare(side, playedEvents);
        Map<Role, Double> possessionShare = calculatePossessionShare(side, playedEvents);
        double overallPossessionShare = calculateOverallPossessionShare(side, playedEvents);
        Map<ChanceOrigin, Double> expectedGoalsByOrigin = calculateExpectedGoalsByOrigin(side, playedEvents);
        Map<ChanceOrigin, Integer> goalsByOrigin = calculateGoalsByOrigin(side, playedEvents);
        double expectedGoals = sumExpectedGoals(expectedGoalsByOrigin);
        int goals = countGoals(goalsByOrigin);
        PlayStyle dominantStyle = dominantStyleOf(timeline);
        List<EventEffect> sideEffects = selectEffectsAffecting(side, effects);
        return new SideIndicators(averageMen, averageQuality, duelsWonShare, possessionShare,
                overallPossessionShare, expectedGoals, goals, expectedGoalsByOrigin, goalsByOrigin, dominantStyle,
                sideEffects);
    }

    private SectorTimeline readSectorTimeline(MatchSide side, Team team, List<MatchEvent> playedEvents,
            int firstIncludedIndex) {
        return SectorTimeline.read(lineupReader, side, team, playedEvents, firstIncludedIndex);
    }

    private Map<Role, Double> averageMenBySector(SectorTimeline timeline) {
        return bySector(timeline::averageMen);
    }

    private Map<Role, Double> averageQualityBySector(SectorTimeline timeline) {
        return bySector(timeline::averageQuality);
    }

    private PlayStyle dominantStyleOf(SectorTimeline timeline) {
        return timeline.dominantStyle();
    }

    private Map<Role, Double> bySector(ToDoubleFunction<Role> valueOf) {
        Map<Role, Double> values = new EnumMap<>(Role.class);
        for (Role sector : SectorTimeline.SECTORS) {
            double value = valueOf.applyAsDouble(sector);
            values.put(sector, value);
        }
        return values;
    }

    private Map<Role, Double> calculateDuelsWonShare(MatchSide side, List<MatchEvent> playedEvents) {
        List<MatchEvent> duels = playedEvents.stream()
                .filter(this::isDuel)
                .toList();
        Map<Role, Double> shares = new EnumMap<>(Role.class);
        for (Role sector : SectorTimeline.SECTORS) {
            Predicate<MatchEvent> isInSector = isSeenInSector(side, sector);
            List<MatchEvent> duelsInSector = duels.stream()
                    .filter(isInSector)
                    .toList();
            long won = duelsInSector.stream()
                    .filter(duel -> winnerOf(duel) == side)
                    .count();
            double share = shareOrEven(won, duelsInSector.size());
            shares.put(sector, share);
        }
        return shares;
    }

    private Map<Role, Double> calculatePossessionShare(MatchSide side, List<MatchEvent> playedEvents) {
        List<MatchEvent> eventsWithPossession = playedEvents.stream()
                .filter(event -> event.type().countsForPossession())
                .toList();
        Map<Role, Double> shares = new EnumMap<>(Role.class);
        for (Role sector : SectorTimeline.SECTORS) {
            Predicate<MatchEvent> isInSector = isSeenInSector(side, sector);
            List<MatchEvent> eventsInSector = eventsWithPossession.stream()
                    .filter(isInSector)
                    .toList();
            List<MatchEvent> eventsOfSide = eventsInSector.stream()
                    .filter(event -> event.side() == side)
                    .toList();
            double secondsInSector = secondsOf(eventsInSector);
            double secondsOfSide = secondsOf(eventsOfSide);
            double share = shareOrEven(secondsOfSide, secondsInSector);
            shares.put(sector, share);
        }
        return shares;
    }

    private double calculateOverallPossessionShare(MatchSide side, List<MatchEvent> playedEvents) {
        List<MatchEvent> eventsWithPossession = playedEvents.stream()
                .filter(event -> event.type().countsForPossession())
                .toList();
        List<MatchEvent> eventsOfSide = eventsWithPossession.stream()
                .filter(event -> event.side() == side)
                .toList();
        double secondsOfMatch = secondsOf(eventsWithPossession);
        double secondsOfSide = secondsOf(eventsOfSide);
        return shareOrEven(secondsOfSide, secondsOfMatch);
    }

    private Map<ChanceOrigin, Double> calculateExpectedGoalsByOrigin(MatchSide side, List<MatchEvent> playedEvents) {
        Map<ChanceOrigin, Double> totals = new EnumMap<>(ChanceOrigin.class);
        for (ChanceOrigin origin : ChanceOrigin.values()) {
            totals.put(origin, 0.0);
        }
        for (MatchEvent shot : shotsBy(side, playedEvents)) {
            ChanceOrigin origin = originOf(shot);
            double expectedGoals = shot.expectedGoals();
            totals.merge(origin, expectedGoals, Double::sum);
        }
        return totals;
    }

    private Map<ChanceOrigin, Integer> calculateGoalsByOrigin(MatchSide side, List<MatchEvent> playedEvents) {
        Map<ChanceOrigin, Integer> totals = new EnumMap<>(ChanceOrigin.class);
        for (ChanceOrigin origin : ChanceOrigin.values()) {
            totals.put(origin, 0);
        }
        for (MatchEvent shot : shotsBy(side, playedEvents)) {
            ChanceOrigin origin = originOf(shot);
            int goal = shot.type() == EventType.GOAL ? 1 : 0;
            totals.merge(origin, goal, Integer::sum);
        }
        return totals;
    }

    private List<MatchEvent> shotsBy(MatchSide side, List<MatchEvent> playedEvents) {
        return playedEvents.stream()
                .filter(event -> event.type().isShot() && event.side() == side)
                .toList();
    }

    private ChanceOrigin originOf(MatchEvent shot) {
        ShotProfile profile = profileOf(shot);
        boolean isSetPiece = shot.phase() == PlayPhase.SET_PIECE || profile.penalty();
        if (isSetPiece) {
            return ChanceOrigin.SET_PIECE;
        }
        if (shot.phase() == PlayPhase.COUNTER_ATTACK) {
            return ChanceOrigin.COUNTER_ATTACK;
        }
        if (profile.kind() == ShotKind.HEADER) {
            return ChanceOrigin.HEADER_FROM_PLAY;
        }
        return ChanceOrigin.OTHER;
    }

    private ShotProfile profileOf(MatchEvent shot) {
        return switch (shot.detail()) {
            case EventDetail.Shot detail -> detail.profile();
            case EventDetail.Save detail -> detail.profile();
            case EventDetail.Goal detail -> detail.profile();
            default -> throw new IllegalStateException("a shot event must carry a shot profile, but its detail is "
                    + shot.detail());
        };
    }

    private List<EventEffect> selectEffectsAffecting(MatchSide side, List<EventEffect> effects) {
        return effects.stream()
                .filter(effect -> effect.affectedSide() == side)
                .toList();
    }

    private boolean isDuel(MatchEvent event) {
        EventType type = event.type();
        return isWonByTheAttacker(type) || type.isBallRecovery();
    }

    private boolean isWonByTheAttacker(EventType type) {
        return type == EventType.PASS_COMPLETED || type == EventType.DRIBBLE_COMPLETED;
    }

    private MatchSide winnerOf(MatchEvent duel) {
        if (isWonByTheAttacker(duel.type())) {
            return duel.side();
        }
        return duel.side().opposite();
    }

    private Predicate<MatchEvent> isSeenInSector(MatchSide side, Role sector) {
        return event -> isSeenInSector(event, side, sector);
    }

    private boolean isSeenInSector(MatchEvent event, MatchSide side, Role sector) {
        ZoneRole zone = zoneSeenBy(event, side);
        return sectorOf(zone) == sector;
    }

    private ZoneRole zoneSeenBy(MatchEvent event, MatchSide side) {
        if (event.side() == side) {
            return event.zoneRole();
        }
        return mirrorOf(event.zoneRole());
    }

    private ZoneRole mirrorOf(ZoneRole zone) {
        return switch (zone) {
            case OWN_BOX -> ZoneRole.OPPONENT_BOX;
            case DEFENCE -> ZoneRole.ATTACKING_THIRD;
            case MIDFIELD -> ZoneRole.MIDFIELD;
            case ATTACKING_THIRD -> ZoneRole.DEFENCE;
            case OPPONENT_BOX -> ZoneRole.OWN_BOX;
        };
    }

    private Role sectorOf(ZoneRole zone) {
        return switch (zone) {
            case OWN_BOX, DEFENCE -> Role.DEFENDER;
            case MIDFIELD -> Role.MIDFIELDER;
            case ATTACKING_THIRD, OPPONENT_BOX -> Role.FORWARD;
        };
    }

    private double secondsOf(List<MatchEvent> events) {
        return events.stream()
                .mapToInt(MatchEvent::durationSeconds)
                .sum();
    }

    private double shareOrEven(double part, double total) {
        if (total == 0.0) {
            return EVEN_SHARE;
        }
        return part / total;
    }

    private double sumExpectedGoals(Map<ChanceOrigin, Double> values) {
        return values.values().stream()
                .mapToDouble(Double::doubleValue)
                .sum();
    }

    private int countGoals(Map<ChanceOrigin, Integer> values) {
        return values.values().stream()
                .mapToInt(Integer::intValue)
                .sum();
    }
}

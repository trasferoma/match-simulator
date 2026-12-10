package org.tasktelemetry.matchsimulator.narration;

import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.AWAY_DEFENDER;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.AWAY_FORWARD;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.AWAY_GOALKEEPER;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.HOME_BENCH;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.HOME_FORWARD;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.HOME_MIDFIELDER;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.FatigueBand;
import org.tasktelemetry.matchsimulator.engine.event.FoulSeverity;
import org.tasktelemetry.matchsimulator.engine.event.GoalContext;
import org.tasktelemetry.matchsimulator.engine.event.InjurySeverity;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.event.SaveQuality;
import org.tasktelemetry.matchsimulator.engine.event.ShotKind;
import org.tasktelemetry.matchsimulator.engine.event.ShotProfile;
import org.tasktelemetry.matchsimulator.engine.event.ShotQuality;
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason;
import org.tasktelemetry.matchsimulator.engine.knockout.ShootoutKickOutcome;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;

final class ProducibleEvents {

    private static final Deployment DEPLOYMENT_BEFORE = new Deployment(4, 4, 2);
    private static final Deployment DEPLOYMENT_AFTER = new Deployment(4, 3, 3);

    private static final Set<EventType> WITHOUT_PLAYERS = EnumSet.of(EventType.KICK_OFF, EventType.SECOND_HALF_START,
            EventType.FIRST_HALF_END, EventType.MATCH_END, EventType.KICK_OFF_AFTER_GOAL,
            EventType.REGULATION_TIME_END, EventType.EXTRA_TIME_START, EventType.EXTRA_TIME_FIRST_HALF_END,
            EventType.EXTRA_TIME_SECOND_HALF_START, EventType.EXTRA_TIME_END, EventType.SHOOTOUT_START);
    private static final Set<EventType> WITH_BOTH_PLAYERS = EnumSet.of(EventType.CLEARANCE, EventType.OFFSIDE,
            EventType.CROSS_DEFLECTED_TO_CORNER);
    private static final Set<EventType> WITH_SPECIFIC_DETAIL = EnumSet.of(EventType.STOPPAGE_ANNOUNCED,
            EventType.MATCH_SUSPENDED, EventType.FOUL, EventType.GOAL, EventType.SHOT_SAVED,
            EventType.SHOT_OFF_TARGET, EventType.SHOT_BLOCKED, EventType.STYLE_CHANGED, EventType.SUBSTITUTION,
            EventType.PLAYER_MOVED, EventType.PLAYER_TIRED, EventType.PLAYER_RECOVERED, EventType.PASS_COMPLETED,
            EventType.SHOOTOUT_KICK, EventType.INJURY);

    private final NarrationEvents fixture = new NarrationEvents();

    static List<MatchEvent> all() {
        return new ProducibleEvents().build();
    }

    private List<MatchEvent> build() {
        Stream<MatchEvent> flow = Stream.concat(withoutPlayers(), withPrimaryOnly());
        Stream<MatchEvent> pairs = Stream.concat(withBothPlayers(), specificDetails());
        Stream<MatchEvent> interventions = Stream.concat(interventions(), fatigueEvents());
        Stream<MatchEvent> commonEvents = Stream.concat(flow, pairs);
        Stream<MatchEvent> injuryEvents = injuries();
        Stream<MatchEvent> changesAndInjuries = Stream.concat(interventions, injuryEvents);
        return Stream.concat(commonEvents, changesAndInjuries).toList();
    }

    private Stream<MatchEvent> injuries() {
        InjurySeverity[] severities = InjurySeverity.values();
        return Stream.of(severities)
                .map(severity -> fixture.addInjury(MatchSide.HOME, HOME_MIDFIELDER, severity));
    }

    private Stream<MatchEvent> withoutPlayers() {
        Stream<MatchEvent> flow = WITHOUT_PLAYERS.stream().map(this::eventWithoutPlayers);
        MatchEvent stoppage = eventWithDetail(EventType.STOPPAGE_ANNOUNCED, Participants.nobody(),
                EventDetail.stoppageAnnounced(3));
        Score fieldScore = new Score(1, 4);
        Score officialScore = new Score(1, 4);
        EventDetail suspension = EventDetail.suspension(MatchSide.HOME, fieldScore, officialScore);
        MatchEvent suspended = eventWithDetail(EventType.MATCH_SUSPENDED, Participants.nobody(), suspension);
        return Stream.concat(flow, Stream.of(stoppage, suspended));
    }

    private Stream<MatchEvent> interventions() {
        return InterventionReasons.types().stream()
                .flatMap(type -> InterventionReasons.validFor(type).stream()
                        .map(reason -> intervention(type, reason)));
    }

    private Stream<MatchEvent> fatigueEvents() {
        Stream<MatchEvent> tired = Stream.of(FatigueBand.TIRED, FatigueBand.EXHAUSTED)
                .map(band -> fatigue(EventType.PLAYER_TIRED, band));
        Stream<MatchEvent> recovered = Stream.of(FatigueBand.FRESH, FatigueBand.TIRED)
                .map(band -> fatigue(EventType.PLAYER_RECOVERED, band));
        return Stream.concat(tired, recovered);
    }

    private MatchEvent fatigue(EventType type, FatigueBand band) {
        Participants participants = NarrationEvents.participantsOf(HOME_MIDFIELDER);
        return eventWithDetail(type, participants, EventDetail.fatigue(band));
    }

    private MatchEvent intervention(EventType type, ChangeReason reason) {
        return switch (type) {
            case STYLE_CHANGED -> styleChange(reason);
            case SUBSTITUTION -> substitution(reason);
            case PLAYER_MOVED -> playerMoved(reason);
            default -> throw new IllegalArgumentException(type + " is not an intervention");
        };
    }

    private MatchEvent styleChange(ChangeReason reason) {
        EventDetail detail = EventDetail.styleChange(PlayStyle.BALANCED, PlayStyle.ATTACKING, reason);
        return eventWithDetail(EventType.STYLE_CHANGED, Participants.nobody(), detail);
    }

    private MatchEvent substitution(ChangeReason reason) {
        Participants participants = NarrationEvents.participantsOf(HOME_MIDFIELDER, HOME_BENCH);
        EventDetail detail = EventDetail.lineupChange(InterventionReasons.sectorOf(reason), reason, DEPLOYMENT_BEFORE, DEPLOYMENT_AFTER);
        return eventWithDetail(EventType.SUBSTITUTION, participants, detail);
    }

    private MatchEvent playerMoved(ChangeReason reason) {
        Participants participants = NarrationEvents.participantsOf(HOME_MIDFIELDER);
        EventDetail detail = EventDetail.lineupChange(InterventionReasons.sectorOf(reason), reason, DEPLOYMENT_BEFORE, DEPLOYMENT_AFTER);
        return eventWithDetail(EventType.PLAYER_MOVED, participants, detail);
    }

    private Stream<MatchEvent> withPrimaryOnly() {
        return Stream.of(EventType.values())
                .filter(type -> !WITHOUT_PLAYERS.contains(type))
                .filter(type -> !WITH_BOTH_PLAYERS.contains(type))
                .filter(type -> !WITH_SPECIFIC_DETAIL.contains(type))
                .map(this::eventWithPrimary);
    }

    private Stream<MatchEvent> withBothPlayers() {
        return WITH_BOTH_PLAYERS.stream().map(this::eventWithBothPlayers);
    }

    private Stream<MatchEvent> specificDetails() {
        Stream<MatchEvent> fouls = fouls();
        Stream<MatchEvent> goals = goals();
        Stream<MatchEvent> saves = saves();
        Stream<MatchEvent> misses = misses(EventType.SHOT_OFF_TARGET);
        Stream<MatchEvent> blocks = misses(EventType.SHOT_BLOCKED);
        Stream<MatchEvent> penaltyMiss = Stream.of(penaltyMiss());
        Stream<MatchEvent> passes = Stream.of(completedPass());
        Stream<MatchEvent> firstGroup = Stream.concat(fouls, goals);
        Stream<MatchEvent> secondGroup = Stream.concat(saves, Stream.concat(misses, blocks));
        Stream<MatchEvent> thirdGroup = Stream.concat(Stream.concat(penaltyMiss, passes), shootoutKicks());
        return Stream.concat(Stream.concat(firstGroup, secondGroup), thirdGroup);
    }

    private MatchEvent completedPass() {
        Participants passer = NarrationEvents.participantsOf(HOME_MIDFIELDER);
        EventDetail detail = EventDetail.pass(HOME_FORWARD, MatchSide.HOME);
        return eventWithDetail(EventType.PASS_COMPLETED, passer, detail);
    }

    private Stream<MatchEvent> fouls() {
        Participants participants = NarrationEvents.participantsOf(AWAY_DEFENDER, HOME_MIDFIELDER);
        return Stream.of(FoulSeverity.values())
                .flatMap(severity -> Stream.of(false, true).map(penalty -> {
                    EventDetail detail = EventDetail.foul(severity, penalty);
                    return eventWithDetail(EventType.FOUL, participants, detail);
                }));
    }

    private Stream<MatchEvent> goals() {
        Participants alone = NarrationEvents.participantsOf(HOME_FORWARD);
        Participants withCrosser = NarrationEvents.participantsOf(HOME_FORWARD, HOME_MIDFIELDER);
        MatchEvent foot = goalOf(ShotProfile.ofShot(0.2, ShotKind.FOOT, ShotQuality.BIG_CHANCE), alone);
        MatchEvent assistedFoot = goalOf(ShotProfile.ofShot(0.2, ShotKind.FOOT, ShotQuality.BIG_CHANCE),
                withCrosser);
        MatchEvent freeKick = goalOf(ShotProfile.ofShot(0.1, ShotKind.DIRECT_FREE_KICK, ShotQuality.HALF_CHANCE),
                alone);
        MatchEvent header = goalOf(ShotProfile.ofShot(0.3, ShotKind.HEADER, ShotQuality.BIG_CHANCE), withCrosser);
        MatchEvent penalty = goalOf(ShotProfile.ofPenalty(0.79, ShotQuality.BIG_CHANCE), alone);
        return Stream.of(foot, assistedFoot, freeKick, header, penalty);
    }

    private MatchEvent goalOf(ShotProfile profile, Participants participants) {
        EventDetail detail = EventDetail.goal(profile, GoalContext.TAKES_THE_LEAD);
        return eventWithDetail(EventType.GOAL, participants, detail);
    }

    private Stream<MatchEvent> saves() {
        Participants participants = NarrationEvents.participantsOf(HOME_FORWARD, AWAY_GOALKEEPER);
        Stream<MatchEvent> byQuality = Stream.of(SaveQuality.values()).map(quality -> {
            ShotProfile profile = ShotProfile.ofShot(0.2, ShotKind.FOOT, ShotQuality.HALF_CHANCE);
            return eventWithDetail(EventType.SHOT_SAVED, participants, EventDetail.save(profile, quality));
        });
        ShotProfile penaltyProfile = ShotProfile.ofPenalty(0.79, ShotQuality.BIG_CHANCE);
        EventDetail penaltySave = EventDetail.save(penaltyProfile, SaveQuality.ROUTINE);
        MatchEvent penalty = eventWithDetail(EventType.SHOT_SAVED, participants, penaltySave);
        return Stream.concat(byQuality, Stream.of(penalty));
    }

    private Stream<MatchEvent> misses(EventType type) {
        Participants alone = NarrationEvents.participantsOf(HOME_FORWARD);
        Participants withCrosser = NarrationEvents.participantsOf(HOME_FORWARD, HOME_MIDFIELDER);
        return Stream.of(ShotQuality.values())
                .flatMap(quality -> Stream.of(alone, withCrosser).map(participants -> {
                    ShotProfile profile = ShotProfile.ofShot(0.1, ShotKind.FOOT, quality);
                    return eventWithDetail(type, participants, EventDetail.shot(profile));
                }));
    }

    private Stream<MatchEvent> shootoutKicks() {
        Participants participants = NarrationEvents.participantsOf(HOME_FORWARD, AWAY_GOALKEEPER);
        return Stream.of(ShootoutKickOutcome.values()).map(outcome -> {
            EventDetail detail = EventDetail.shootoutKick(outcome, 1, 0, 1);
            return eventWithDetail(EventType.SHOOTOUT_KICK, participants, detail);
        });
    }

    private MatchEvent penaltyMiss() {
        ShotProfile profile = ShotProfile.ofPenalty(0.79, ShotQuality.BIG_CHANCE);
        return eventWithDetail(EventType.SHOT_OFF_TARGET, NarrationEvents.participantsOf(AWAY_FORWARD), EventDetail.shot(profile));
    }

    private MatchEvent eventWithoutPlayers(EventType type) {
        return eventWithDetail(type, Participants.nobody(), EventDetail.none());
    }

    private MatchEvent eventWithPrimary(EventType type) {
        return eventWithDetail(type, NarrationEvents.participantsOf(HOME_BENCH), EventDetail.none());
    }

    private MatchEvent eventWithBothPlayers(EventType type) {
        Participants participants = NarrationEvents.participantsOf(AWAY_DEFENDER, HOME_FORWARD);
        return eventWithDetail(type, participants, EventDetail.none());
    }

    private MatchEvent eventWithDetail(EventType type, Participants participants, EventDetail detail) {
        return fixture.add(type, MatchSide.HOME, ZoneRole.MIDFIELD, participants, detail);
    }
}

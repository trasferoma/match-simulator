package org.tasktelemetry.matchsimulator.engine.agents.event;

import java.util.ArrayList;
import java.util.List;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.ball.BallInPlay;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.event.BallPosition;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.GoalContext;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.event.SaveQuality;
import org.tasktelemetry.matchsimulator.engine.event.ShotProfile;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.resolution.fatigue.FatigueUpdate;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.MinimumPlayersRule;
import org.tasktelemetry.matchsimulator.engine.state.MatchClock;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;
import org.tasktelemetry.matchsimulator.engine.state.Score;

public final class AgentEventRecorder {

    public record Origin(MatchSide side, ZoneRole zoneRole, PlayPhase phase) {
    }

    private final ZoneLocator locator;
    private final BallInPlay ball;
    private final PhaseTracker phases;
    private final DurationLedger ledger;
    private final MotionBroadcaster broadcaster;
    private final List<MatchEvent> events = new ArrayList<>();
    private MatchClock clock = MatchClock.beforeKickOff();
    private Score score = Score.goalless();

    public AgentEventRecorder(ZoneLocator locator, BallInPlay ball, PhaseTracker phases, DurationLedger ledger,
            MotionBroadcaster broadcaster) {
        this.locator = locator;
        this.ball = ball;
        this.phases = phases;
        this.ledger = ledger;
        this.broadcaster = broadcaster;
    }

    public List<MatchEvent> events() {
        return List.copyOf(events);
    }

    public int eventCount() {
        return events.size();
    }

    public MatchPeriod period() {
        return clock.period();
    }

    public Score score() {
        return score;
    }

    public void recordOffTheBall(EventType type, MatchSide side, Participants participants, EventDetail detail) {
        Origin origin = originOf(side);
        record(type, origin, participants, detail);
    }

    public void injured(MatchSide side, Participants participants, EventDetail detail, int stoppageSeconds) {
        stopPlayFor(stoppageSeconds);
        Origin origin = originOf(side);
        record(EventType.INJURY, origin, participants, detail);
        resumePlay();
    }

    public void startShootout() {
        broadcaster.startPeriod(MatchPeriod.SHOOTOUT);
        recordNow(EventType.SHOOTOUT_START);
    }

    public void fatigueShifted(EventType type, MatchSide side, List<FatigueUpdate.BandShift> shifts) {
        for (FatigueUpdate.BandShift shift : shifts) {
            Participants participants = Participants.of(shift.player(), side);
            EventDetail detail = EventDetail.fatigue(shift.band());
            recordOffTheBall(type, side, participants, detail);
        }
    }

    public void tick() {
        ledger.tick();
        broadcaster.tick();
    }

    public void publishIfDue() {
        broadcaster.publishIfDue();
    }

    public int playedSecondsWithoutEvents() {
        return ledger.pendingPlayedSeconds();
    }

    public boolean isStoppageDue() {
        return clock.period().isPlayed() && !clock.isStoppageAnnounced() && clockNow().reachedRegulationTime();
    }

    public void announceStoppage(int minutes) {
        clock = clock.withAnnouncedStoppage(minutes);
        MatchSide side = ball.possession();
        Origin origin = originOf(side);
        Participants nobody = Participants.nobody();
        EventDetail detail = EventDetail.stoppageAnnounced(minutes);
        record(EventType.STOPPAGE_ANNOUNCED, origin, nobody, detail);
    }

    public boolean isTimeUp() {
        return clock.period().isPlayed() && clockNow().hasExpired();
    }

    public void fouled(Origin origin, PitchAgents.Agent offender, PitchAgents.Agent victim, EventDetail detail) {
        Participants participants = by(offender, victim);
        record(EventType.FOUL, origin, participants, detail);
    }

    public void booked(EventType card, Origin origin, PitchAgents.Agent offender, EventDetail detail) {
        Participants participants = by(offender);
        record(card, origin, participants, detail);
    }

    public void suspend(MatchSide responsible, MinimumPlayersRule rule) {
        Score official = rule.officialResult(responsible, score);
        EventDetail detail = EventDetail.suspension(responsible, score, official);
        Origin origin = originOf(responsible);
        Participants nobody = Participants.nobody();
        record(EventType.MATCH_SUSPENDED, origin, nobody, detail);
        clock = clock.inPeriod(MatchPeriod.SUSPENDED);
    }

    public Origin originOf(MatchSide side) {
        ZoneRole zoneRole = locator.roleOf(ball.x(), ball.y(), side);
        PlayPhase phase = phases.phaseOf(side);
        return new Origin(side, zoneRole, phase);
    }

    public void startPeriod(MatchPeriod period, EventType opening) {
        clock = clock.inPeriod(period);
        ledger.reset();
        broadcaster.startPeriod(period);
        recordNow(opening);
    }

    public void endPeriod(EventType closing, MatchPeriod next) {
        recordNow(closing);
        clock = clock.inPeriod(next);
    }

    public void restartTaken(EventType type, PitchAgents.Agent taker) {
        Origin origin = originOf(taker.side());
        Participants participants = by(taker);
        record(type, origin, participants);
    }

    public void kickOffAfterGoal(MatchSide side) {
        Origin origin = originOf(side);
        Participants nobody = Participants.nobody();
        record(EventType.KICK_OFF_AFTER_GOAL, origin, nobody);
    }

    public void passCompleted(Origin origin, PitchAgents.Agent passer, PitchAgents.Agent receiver) {
        Participants participants = by(passer);
        EventDetail detail = EventDetail.pass(receiver.player(), receiver.side());
        record(EventType.PASS_COMPLETED, origin, participants, detail);
    }

    public void intercepted(Origin origin, PitchAgents.Agent interceptor, PitchAgents.Agent passer) {
        Participants participants = by(interceptor, passer);
        record(EventType.INTERCEPTION, origin, participants);
    }

    public void passOutOfPlay(Origin origin, PitchAgents.Agent passer) {
        Participants participants = by(passer);
        record(EventType.PASS_OUT_OF_PLAY, origin, participants);
    }

    public void offside(Origin origin, PitchAgents.Agent offender, PitchAgents.Agent passer) {
        Participants participants = by(offender, passer);
        record(EventType.OFFSIDE, origin, participants);
    }

    public void crossCompleted(Origin origin, PitchAgents.Agent crosser) {
        Participants participants = by(crosser);
        record(EventType.CROSS_COMPLETED, origin, participants);
    }

    public void crossFailed(Origin origin, PitchAgents.Agent crosser) {
        Participants participants = by(crosser);
        record(EventType.CROSS_FAILED, origin, participants);
    }

    public void crossDeflectedToCorner(Origin origin, PitchAgents.Agent defender, PitchAgents.Agent crosser) {
        Participants participants = by(defender, crosser);
        record(EventType.CROSS_DEFLECTED_TO_CORNER, origin, participants);
    }

    public void cleared(Origin origin, PitchAgents.Agent defender, PitchAgents.Agent crosser) {
        Participants participants = by(defender, crosser);
        record(EventType.CLEARANCE, origin, participants);
    }

    public void goal(Origin origin, PitchAgents.Agent scorer, PitchAgents.Agent assistant, ShotProfile profile) {
        GoalContext context = GoalContext.of(origin.side(), score);
        score = score.withGoalBy(origin.side());
        Participants participants = withAssistant(scorer, assistant);
        EventDetail detail = EventDetail.goal(profile, context);
        record(EventType.GOAL, origin, participants, detail);
    }

    public void shotSaved(Origin origin, PitchAgents.Agent shooter, PitchAgents.Agent keeper, ShotProfile profile,
            SaveQuality quality) {
        Participants participants = by(shooter, keeper);
        EventDetail detail = EventDetail.save(profile, quality);
        record(EventType.SHOT_SAVED, origin, participants, detail);
    }

    public void shotMissed(EventType miss, Origin origin, PitchAgents.Agent shooter, PitchAgents.Agent crosser,
            ShotProfile profile) {
        Participants participants = withAssistant(shooter, crosser);
        EventDetail detail = EventDetail.shot(profile);
        record(miss, origin, participants, detail);
    }

    public void tackled(PitchAgents.Agent tackler, Origin origin) {
        Participants participants = by(tackler);
        record(EventType.TACKLE, origin, participants);
    }

    public void dribbled(PitchAgents.Agent dribbler) {
        Origin origin = originOf(dribbler.side());
        Participants participants = by(dribbler);
        record(EventType.DRIBBLE_COMPLETED, origin, participants);
    }

    public void circulated(PitchAgents.Agent holder) {
        Origin origin = originOf(holder.side());
        Participants participants = by(holder);
        record(EventType.BALL_CIRCULATED, origin, participants);
    }

    private void stopPlayFor(int seconds) {
        broadcaster.holdPlay();
        int end = ledger.pendingSeconds() + seconds;
        while (ledger.pendingSeconds() < end) {
            tick();
            phases.timePasses();
            publishIfDue();
        }
    }

    private void resumePlay() {
        broadcaster.resumePlay();
    }

    private MatchClock clockNow() {
        return clock.advancedBy(ledger.pendingSeconds());
    }

    private void recordNow(EventType type) {
        MatchSide side = ball.possession();
        Origin origin = originOf(side);
        Participants nobody = Participants.nobody();
        record(type, origin, nobody);
    }

    private Participants by(PitchAgents.Agent primary) {
        return Participants.of(primary.player(), primary.side());
    }

    private Participants by(PitchAgents.Agent primary, PitchAgents.Agent secondary) {
        return Participants.of(primary.player(), primary.side(), secondary.player(), secondary.side());
    }

    private Participants withAssistant(PitchAgents.Agent shooter, PitchAgents.Agent assistant) {
        if (assistant == null || assistant == shooter) {
            return by(shooter);
        }
        return by(shooter, assistant);
    }

    private void record(EventType type, Origin origin, Participants participants) {
        EventDetail detail = EventDetail.none();
        record(type, origin, participants, detail);
    }

    private void record(EventType type, Origin origin, Participants participants, EventDetail detail) {
        int duration = ledger.takeWholeSeconds();
        MatchTime time = timeAfter(duration);
        int order = events.size() + 1;
        MatchSide possession = ball.possession();
        ZoneRole ballZone = locator.roleOf(ball.x(), ball.y(), possession);
        BallPosition ballAfter = new BallPosition(possession, ballZone);
        MatchEvent event = new MatchEvent(order, time, type, origin.side(), origin.zoneRole(), ballAfter,
                origin.phase(), participants, duration, detail);
        events.add(event);
        broadcaster.publish();
    }

    private MatchTime timeAfter(int duration) {
        MatchPeriod period = clock.period();
        if (period.isBreak()) {
            MatchPeriod halfAfterTheBreak = period.halfAfterBreak();
            return new MatchTime(halfAfterTheBreak, 0);
        }
        if (period == MatchPeriod.SHOOTOUT) {
            return events.getLast().time();
        }
        clock = clock.advancedBy(duration);
        return new MatchTime(clock.period(), clock.seconds());
    }
}

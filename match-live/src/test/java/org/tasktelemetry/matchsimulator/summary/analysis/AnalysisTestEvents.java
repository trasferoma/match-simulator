package org.tasktelemetry.matchsimulator.summary.analysis;

import java.util.ArrayList;
import java.util.List;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.BallPosition;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.FatigueBand;
import org.tasktelemetry.matchsimulator.engine.event.GoalContext;
import org.tasktelemetry.matchsimulator.engine.event.InjuryOrigin;
import org.tasktelemetry.matchsimulator.engine.event.InjurySeverity;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.event.SaveQuality;
import org.tasktelemetry.matchsimulator.engine.event.ShotKind;
import org.tasktelemetry.matchsimulator.engine.event.ShotProfile;
import org.tasktelemetry.matchsimulator.engine.event.ShotQuality;
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason;
import org.tasktelemetry.matchsimulator.engine.knockout.ShootoutKickOutcome;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

public final class AnalysisTestEvents {

    static final int STARTER_QUALITY = 50;
    static final int BENCH_QUALITY = 80;

    private static final Deployment ANY_DEPLOYMENT = new Deployment(4, 4, 2);
    private static final int SHOOTOUT_KICK_SECONDS = 30;

    private final List<MatchEvent> events = new ArrayList<>();
    private MatchPeriod period = MatchPeriod.FIRST_HALF;
    private int secondsIntoPeriod;

    public static Team team(String prefix, PlayStyle style) {
        List<Player> starters = new ArrayList<>();
        starters.add(player(prefix + "-GK", Role.GOALKEEPER, STARTER_QUALITY));
        addPlayers(starters, prefix + "-D", Role.DEFENDER, 4, STARTER_QUALITY);
        addPlayers(starters, prefix + "-M", Role.MIDFIELDER, 4, STARTER_QUALITY);
        addPlayers(starters, prefix + "-F", Role.FORWARD, 2, STARTER_QUALITY);
        List<Player> bench = new ArrayList<>();
        addPlayers(bench, prefix + "-BD", Role.DEFENDER, 1, BENCH_QUALITY);
        addPlayers(bench, prefix + "-BM", Role.MIDFIELDER, 1, BENCH_QUALITY);
        addPlayers(bench, prefix + "-BF", Role.FORWARD, 1, BENCH_QUALITY);
        return new Team(prefix, style, starters, bench);
    }

    public static Player starter(Team team, Role role, int position) {
        return team.starters().stream()
                .filter(player -> player.role() == role)
                .toList()
                .get(position);
    }

    public static Player benchPlayer(Team team, Role role) {
        return team.bench().stream()
                .filter(player -> player.role() == role)
                .findFirst()
                .orElseThrow();
    }

    public List<MatchEvent> list() {
        return List.copyOf(events);
    }

    public AnalysisTestEvents during(MatchPeriod newPeriod) {
        period = newPeriod;
        secondsIntoPeriod = 0;
        return this;
    }

    public AnalysisTestEvents elapse(int seconds) {
        EventDetail detail = EventDetail.fatigue(FatigueBand.TIRED);
        return add(EventType.PLAYER_TIRED, MatchSide.HOME, ZoneRole.MIDFIELD, PlayPhase.BUILD_UP,
                Participants.nobody(), seconds, detail);
    }

    public AnalysisTestEvents duel(EventType type, MatchSide attacker, ZoneRole zoneSeenByAttacker, int seconds) {
        return add(type, attacker, zoneSeenByAttacker, PlayPhase.BUILD_UP, Participants.nobody(), seconds,
                EventDetail.none());
    }

    public AnalysisTestEvents possession(MatchSide side, ZoneRole zoneSeenBySide, int seconds) {
        return duel(EventType.BALL_CIRCULATED, side, zoneSeenBySide, seconds);
    }

    public AnalysisTestEvents shot(MatchSide side, double expectedGoals) {
        ShotProfile profile = ShotProfile.ofShot(expectedGoals, ShotKind.FOOT, ShotQuality.HALF_CHANCE);
        return shot(EventType.SHOT_OFF_TARGET, side, profile, PlayPhase.BUILD_UP);
    }

    public AnalysisTestEvents shot(EventType type, MatchSide side, ShotProfile profile, PlayPhase phase) {
        EventDetail detail = shotDetail(type, profile);
        return add(type, side, ZoneRole.OPPONENT_BOX, phase, Participants.nobody(), 0, detail);
    }

    public AnalysisTestEvents shootoutKick(MatchSide side) {
        EventDetail detail = EventDetail.shootoutKick(ShootoutKickOutcome.SCORED, 1, 0, 1);
        return add(EventType.SHOOTOUT_KICK, side, ZoneRole.OPPONENT_BOX, PlayPhase.SET_PIECE, Participants.nobody(),
                SHOOTOUT_KICK_SECONDS, detail);
    }

    public AnalysisTestEvents incident(EventType type, MatchSide side, Player player) {
        EventDetail detail = incidentDetail(type);
        Participants participants = Participants.of(player, side);
        return add(type, side, ZoneRole.MIDFIELD, PlayPhase.BUILD_UP, participants, 0, detail);
    }

    public AnalysisTestEvents substitution(MatchSide side, Player leaving, Player entering, Role enteringSector) {
        EventDetail detail = EventDetail.lineupChange(enteringSector, ChangeReason.MANAGER_DECISION,
                ANY_DEPLOYMENT, ANY_DEPLOYMENT);
        Participants participants = Participants.of(leaving, side, entering, side);
        return add(EventType.SUBSTITUTION, side, ZoneRole.MIDFIELD, PlayPhase.BUILD_UP, participants, 0, detail);
    }

    public AnalysisTestEvents styleChange(MatchSide side, PlayStyle from, PlayStyle to) {
        EventDetail detail = EventDetail.styleChange(from, to, ChangeReason.MANAGER_DECISION);
        return add(EventType.STYLE_CHANGED, side, ZoneRole.MIDFIELD, PlayPhase.BUILD_UP, Participants.nobody(), 0,
                detail);
    }

    private AnalysisTestEvents add(EventType type, MatchSide side, ZoneRole zone, PlayPhase phase,
            Participants participants, int seconds, EventDetail detail) {
        MatchTime time = new MatchTime(period, secondsIntoPeriod);
        BallPosition ball = new BallPosition(side, zone);
        int order = events.size() + 1;
        MatchEvent event = new MatchEvent(order, time, type, side, zone, ball, phase, participants, seconds,
                detail);
        events.add(event);
        secondsIntoPeriod += seconds;
        return this;
    }

    private static EventDetail shotDetail(EventType type, ShotProfile profile) {
        return switch (type) {
            case GOAL -> EventDetail.goal(profile, GoalContext.TAKES_THE_LEAD);
            case SHOT_SAVED -> EventDetail.save(profile, SaveQuality.ROUTINE);
            default -> EventDetail.shot(profile);
        };
    }

    private static EventDetail incidentDetail(EventType type) {
        return switch (type) {
            case INJURY -> EventDetail.injury(InjurySeverity.LIGHT, InjuryOrigin.CHANCE, ANY_DEPLOYMENT);
            case RED_CARD, SECOND_YELLOW_CARD -> EventDetail.playerRemoved(ANY_DEPLOYMENT);
            default -> throw new IllegalArgumentException("not an incident that removes a player: " + type);
        };
    }

    private static void addPlayers(List<Player> players, String namePrefix, Role role, int count, int quality) {
        for (int number = 1; number <= count; number++) {
            Player player = player(namePrefix + number, role, quality);
            players.add(player);
        }
    }

    private static Player player(String name, Role role, int quality) {
        PlayerAttributes attributes = new PlayerAttributes(quality, quality, quality, quality, quality, quality,
                quality, quality, quality);
        return new Player(name, role, Player.DEFAULT_AGE, attributes);
    }
}

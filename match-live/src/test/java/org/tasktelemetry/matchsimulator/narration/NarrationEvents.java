package org.tasktelemetry.matchsimulator.narration;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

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
import org.tasktelemetry.matchsimulator.engine.event.ShotKind;
import org.tasktelemetry.matchsimulator.engine.event.ShotProfile;
import org.tasktelemetry.matchsimulator.engine.event.ShotQuality;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public final class NarrationEvents {

    public static final Player HOME_FORWARD = player("Rossi", Role.FORWARD);
    public static final Player HOME_MIDFIELDER = player("Bianchi", Role.MIDFIELDER);
    public static final Player HOME_DEFENDER = player("Russo", Role.DEFENDER);
    public static final Player HOME_BENCH = player("Esposito", Role.MIDFIELDER);
    public static final Player AWAY_FORWARD = player("Verdi", Role.FORWARD);
    public static final Player AWAY_DEFENDER = player("Neri", Role.DEFENDER);
    public static final Player AWAY_GOALKEEPER = player("Gialli", Role.GOALKEEPER);

    private static final Set<Player> AWAY_PLAYERS = Set.of(AWAY_FORWARD, AWAY_DEFENDER, AWAY_GOALKEEPER);

    public static final TeamNames TEAM_NAMES = new TeamNames("Aquile", "Lupi", "Marini", "Fabbri");
    public static final MatchSetups OPENING_SETUPS = new MatchSetups(
            new TeamSetup(new Deployment(4, 4, 2), PlayStyle.BALANCED),
            new TeamSetup(new Deployment(4, 4, 2), PlayStyle.BALANCED));

    private static final int SECONDS_BETWEEN_EVENTS = 20;

    private final List<MatchEvent> events = new ArrayList<>();

    public static Player player(String name, Role role) {
        PlayerAttributes attributes = new PlayerAttributes(50, 50, 50, 50, 50, 50, 50, 50, 50);
        return new Player(name, role, Player.DEFAULT_AGE, attributes);
    }

    public static Participants participantsOf(Player primary) {
        return Participants.of(primary, sideOf(primary));
    }

    public static Participants participantsOf(Player primary, Player secondary) {
        return Participants.of(primary, sideOf(primary), secondary, sideOf(secondary));
    }

    public static MatchSide sideOf(Player player) {
        return AWAY_PLAYERS.contains(player) ? MatchSide.AWAY : MatchSide.HOME;
    }

    public static MatchTime firstHalf(int seconds) {
        return new MatchTime(MatchPeriod.FIRST_HALF, seconds);
    }

    public static MatchTime secondHalf(int seconds) {
        return new MatchTime(MatchPeriod.SECOND_HALF, seconds);
    }

    public static ShotProfile shotProfile(ShotKind kind, ShotQuality quality) {
        return ShotProfile.ofShot(0.2, kind, quality);
    }

    public static EventDetail goalDetail(GoalContext context) {
        ShotProfile profile = shotProfile(ShotKind.FOOT, ShotQuality.HALF_CHANCE);
        return EventDetail.goal(profile, context);
    }

    public List<MatchEvent> list() {
        return List.copyOf(events);
    }

    public MatchEvent add(EventType type, MatchSide side, Player primary) {
        if (type == EventType.INJURY) {
            return addInjury(side, primary, InjurySeverity.LIGHT);
        }
        Participants participants = participantsOf(primary);
        return add(type, side, ZoneRole.MIDFIELD, participants, EventDetail.none());
    }

    public MatchEvent addInjury(MatchSide side, Player player, InjurySeverity severity) {
        Participants participants = Participants.of(player, side);
        TeamSetup setup = OPENING_SETUPS.of(side);
        Deployment deployment = setup.deployment();
        EventDetail detail = EventDetail.injury(severity, InjuryOrigin.CHANCE, deployment);
        return add(EventType.INJURY, side, ZoneRole.MIDFIELD, participants, detail);
    }

    public MatchEvent add(EventType type, MatchSide side, ZoneRole zoneRole, Participants participants,
            EventDetail detail) {
        MatchTime time = firstHalf(SECONDS_BETWEEN_EVENTS * (events.size() + 1));
        return add(time, type, side, zoneRole, participants, detail);
    }

    public MatchEvent add(MatchTime time, EventType type, MatchSide side, ZoneRole zoneRole, Participants participants,
            EventDetail detail) {
        int order = events.size() + 1;
        BallPosition ball = new BallPosition(side, zoneRole);
        MatchEvent event = new MatchEvent(order, time, type, side, zoneRole, ball, PlayPhase.BUILD_UP,
                participants, SECONDS_BETWEEN_EVENTS, detail);
        events.add(event);
        return event;
    }

    public MatchEvent addTired(MatchSide side, Player player, FatigueBand band) {
        Participants participants = participantsOf(player);
        EventDetail detail = EventDetail.fatigue(band);
        return add(EventType.PLAYER_TIRED, side, ZoneRole.MIDFIELD, participants, detail);
    }

    public MatchEvent addRecovered(MatchSide side, Player player, FatigueBand band) {
        Participants participants = participantsOf(player);
        EventDetail detail = EventDetail.fatigue(band);
        return add(EventType.PLAYER_RECOVERED, side, ZoneRole.MIDFIELD, participants, detail);
    }

    public MatchEvent addGoal(MatchTime time, MatchSide side, Player scorer, GoalContext context) {
        Participants participants = participantsOf(scorer);
        EventDetail detail = goalDetail(context);
        return add(time, EventType.GOAL, side, ZoneRole.OPPONENT_BOX, participants, detail);
    }
}

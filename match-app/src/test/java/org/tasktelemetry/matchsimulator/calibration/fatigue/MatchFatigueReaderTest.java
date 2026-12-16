package org.tasktelemetry.matchsimulator.calibration.fatigue;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.config.StylePrudenceScale;
import org.tasktelemetry.matchsimulator.coach.reading.MatchReader;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.BallPosition;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.FatigueBand;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class MatchFatigueReaderTest {

    private static final MatchSide HOME = MatchSide.HOME;
    private static final Deployment DEPLOYMENT = new Deployment(4, 4, 2);
    private static final int OUTFIELD_STARTERS = 10;

    private final FatigueMeterConfig config = new FatigueMeterConfig(List.of(30, 45, 60, 80), 60, 75, 75);
    private final MatchFatigueReader reader = new MatchFatigueReader(
            new MatchReader(StylePrudenceScale.defaults()), config);
    private final Team home = team("Home");
    private final Team away = team("Away");
    private final Player tiredTwice = home.starters().get(5);
    private final Player substituted = home.starters().get(6);
    private final Player substitute = home.bench().get(1);
    private int nextOrder;
    private MatchFatigue fatigue;

    @BeforeEach
    void readScenario() {
        nextOrder = 1;
        List<MatchEvent> events = new ArrayList<>();
        events.add(tired(tiredTwice, FatigueBand.TIRED, 40));
        events.add(recovered(tiredTwice, FatigueBand.FRESH, 45));
        events.add(tired(home.starters().get(0), FatigueBand.EXHAUSTED, 50));
        events.add(tired(substituted, FatigueBand.TIRED, 55));
        events.add(substitution(substituted, substitute, 65));
        events.add(tired(tiredTwice, FatigueBand.TIRED, 70));
        events.add(tired(substitute, FatigueBand.TIRED, 79));
        events.add(tired(tiredTwice, FatigueBand.EXHAUSTED, 85));
        fatigue = reader.read(home, away, events);
    }

    @Test
    void bandsAtEachCheckpointFollowRecoveryAndSubstitutions() {
        Map<Integer, BandCounts> counts = fatigue.home().countsAtCheckpoints();

        assertThat(counts).containsEntry(30, new BandCounts(OUTFIELD_STARTERS, 0, 0));
        assertThat(counts).containsEntry(45, new BandCounts(9, 1, 0));
        assertThat(counts).containsEntry(60, new BandCounts(9, 1, 0));
        assertThat(counts).containsEntry(80, new BandCounts(8, 2, 0));
        assertThat(fatigue.home().exhaustedPlayersAtEnd()).isEqualTo(1);
        assertThat(fatigue.away().countsAtCheckpoints().get(80)).isEqualTo(new BandCounts(OUTFIELD_STARTERS, 0, 0));
    }

    @Test
    void onlyTheFirstTimeAPlayerGetsTiredCountsAndOnlyForThoseWhoPlayTheWholeMatch() {
        TeamFatigue homeFatigue = fatigue.home();

        assertThat(homeFatigue.firstTiredMinutes().minutes()).containsExactlyInAnyOrder(40.0, 55.0, 79.0);
        assertThat(homeFatigue.fullMatchFirstTiredMinutes().minutes()).containsExactly(40.0);
        assertThat(homeFatigue.fullMatchPlayersNeverTired()).isEqualTo(OUTFIELD_STARTERS - 2);
        assertThat(homeFatigue.firstExhaustedMinutes().minutes()).containsExactly(85.0);
        assertThat(homeFatigue.substitutions()).isEqualTo(1);
    }

    @Test
    void everTiredAndEverExhaustedCoverSubstitutesAndSubstitutedPlayersButNotTheGoalkeeper() {
        List<PlayerFatigueHistory> histories = fatigue.home().playedHistories();

        FatigueExposure exposure = FatigueExposure.of(histories);

        assertThat(exposure).isEqualTo(new FatigueExposure(OUTFIELD_STARTERS + 1, 3, 1));
        assertThat(histories).contains(new PlayerFatigueHistory(Role.MIDFIELDER, 60, true, true));
    }

    private Team team(String prefix) {
        List<Player> starters = new ArrayList<>();
        starters.add(player(prefix + " GK", Role.GOALKEEPER));
        starters.addAll(players(prefix + " D", Role.DEFENDER, 4));
        starters.addAll(players(prefix + " M", Role.MIDFIELDER, 4));
        starters.addAll(players(prefix + " F", Role.FORWARD, 2));
        List<Player> bench = new ArrayList<>();
        bench.addAll(players(prefix + " BD", Role.DEFENDER, 1));
        bench.addAll(players(prefix + " BM", Role.MIDFIELDER, 1));
        return new Team(prefix, PlayStyle.BALANCED, starters, bench);
    }

    private List<Player> players(String prefix, Role role, int count) {
        List<Player> players = new ArrayList<>();
        for (int index = 1; index <= count; index++) {
            players.add(player(prefix + index, role));
        }
        return players;
    }

    private Player player(String name, Role role) {
        PlayerAttributes attributes = new PlayerAttributes(60, 60, 60, 60, 60, 60, 60, 60, 60);
        return new Player(name, role, Player.DEFAULT_AGE, attributes);
    }

    private MatchEvent tired(Player player, FatigueBand band, int minute) {
        return withPlayer(EventType.PLAYER_TIRED, player, minute, EventDetail.fatigue(band));
    }

    private MatchEvent recovered(Player player, FatigueBand band, int minute) {
        return withPlayer(EventType.PLAYER_RECOVERED, player, minute, EventDetail.fatigue(band));
    }

    private MatchEvent substitution(Player leaving, Player entering, int minute) {
        EventDetail detail = EventDetail.lineupChange(Role.MIDFIELDER, ChangeReason.CHASE_GAME, DEPLOYMENT,
                DEPLOYMENT);
        Participants participants = Participants.of(leaving, HOME, entering, HOME);
        return build(EventType.SUBSTITUTION, participants, minute, detail);
    }

    private MatchEvent withPlayer(EventType type, Player player, int minute, EventDetail detail) {
        Participants participants = Participants.of(player, HOME);
        return build(type, participants, minute, detail);
    }

    private MatchEvent build(EventType type, Participants participants, int minute, EventDetail detail) {
        MatchTime time = timeAt(minute);
        BallPosition ball = new BallPosition(HOME, ZoneRole.MIDFIELD);
        MatchEvent event = new MatchEvent(nextOrder, time, type, HOME, ZoneRole.MIDFIELD, ball, PlayPhase.BUILD_UP,
                participants, 0, detail);
        nextOrder++;
        return event;
    }

    private MatchTime timeAt(int minute) {
        if (minute < MatchPeriod.MINUTES_PER_HALF) {
            return new MatchTime(MatchPeriod.FIRST_HALF, minute * MatchPeriod.SECONDS_PER_MINUTE);
        }
        int minutesIntoSecondHalf = minute - MatchPeriod.MINUTES_PER_HALF;
        return new MatchTime(MatchPeriod.SECOND_HALF, minutesIntoSecondHalf * MatchPeriod.SECONDS_PER_MINUTE);
    }
}

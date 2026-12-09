package org.tasktelemetry.matchsimulator.league.cup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.Match;
import org.tasktelemetry.matchsimulator.engine.MatchEngine;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.BallPosition;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutResult;
import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutResultReader;
import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutStage;
import org.tasktelemetry.matchsimulator.engine.knockout.ShootoutKickOutcome;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.league.model.CupDecision;
import org.tasktelemetry.matchsimulator.league.model.CupTie;

class CupTieReaderTest {

    private static final String HOME = "Lions";
    private static final String AWAY = "Tigers";
    private static final int SEEDS = 300;
    private static final int RATING = 60;
    private static final int NEUTRAL_RATING = 50;

    private final CupTieReader reader = CupTieReader.standard();
    private final KnockoutResultReader resultReader = new KnockoutResultReader();

    @Test
    void aMatchDecidedInRegulationTimeIsATieDecidedInFullTimeWonByTheTeamWithMoreGoals() {
        List<MatchEvent> events = playedKnockoutDecidedIn(KnockoutStage.REGULATION_TIME);

        CupTie tie = reader.read(HOME, AWAY, events);

        assertThat(tie.decision()).isEqualTo(CupDecision.FULL_TIME);
        assertThat(tie.homeGoals()).isEqualTo(goalsOf(events, MatchSide.HOME));
        assertThat(tie.awayGoals()).isEqualTo(goalsOf(events, MatchSide.AWAY));
        assertThat(tie.homeShootoutGoals()).isZero();
        assertThat(tie.awayShootoutGoals()).isZero();
        assertThat(tie.winner()).isEqualTo(nameOfTheSideWithMore(tie.homeGoals(), tie.awayGoals()));
    }

    @Test
    void aMatchDecidedInExtraTimeIsATieDecidedInExtraTimeWithTheGoalsOfTheWholeMatch() {
        List<MatchEvent> events = playedKnockoutDecidedIn(KnockoutStage.EXTRA_TIME);

        CupTie tie = reader.read(HOME, AWAY, events);

        assertThat(tie.decision()).isEqualTo(CupDecision.EXTRA_TIME);
        assertThat(tie.homeGoals()).isEqualTo(goalsOf(events, MatchSide.HOME));
        assertThat(tie.awayGoals()).isEqualTo(goalsOf(events, MatchSide.AWAY));
        assertThat(tie.winner()).isEqualTo(nameOfTheSideWithMore(tie.homeGoals(), tie.awayGoals()));
    }

    @Test
    void aMatchDecidedByTheShootoutIsATieDecidedByPenaltiesWonByTheTeamThatScoresMoreInTheSeries() {
        List<MatchEvent> events = playedKnockoutDecidedIn(KnockoutStage.SHOOTOUT);

        CupTie tie = reader.read(HOME, AWAY, events);

        assertThat(tie.decision()).isEqualTo(CupDecision.PENALTIES);
        assertThat(tie.homeGoals()).isEqualTo(tie.awayGoals());
        assertThat(tie.homeShootoutGoals()).isEqualTo(scoredKicksOf(events, MatchSide.HOME));
        assertThat(tie.awayShootoutGoals()).isEqualTo(scoredKicksOf(events, MatchSide.AWAY));
        assertThat(tie.winner()).isEqualTo(nameOfTheSideWithMore(tie.homeShootoutGoals(), tie.awayShootoutGoals()));
    }

    @Test
    void theWinnerIsReportedByNameWhateverTheSide() {
        List<MatchEvent> awayWins = List.of(
                event(EventType.GOAL, MatchSide.AWAY),
                event(EventType.MATCH_END, MatchSide.AWAY));
        List<MatchEvent> homeWins = List.of(
                event(EventType.GOAL, MatchSide.HOME),
                event(EventType.MATCH_END, MatchSide.HOME));

        assertThat(reader.read(HOME, AWAY, awayWins).winner()).isEqualTo(AWAY);
        assertThat(reader.read(HOME, AWAY, homeWins).winner()).isEqualTo(HOME);
    }

    @Test
    void aRegularMatchThatEndsLevelIsRejected() {
        List<MatchEvent> events = List.of(
                event(EventType.GOAL, MatchSide.HOME),
                event(EventType.GOAL, MatchSide.AWAY),
                event(EventType.MATCH_END, MatchSide.AWAY));

        assertThatThrownBy(() -> reader.read(HOME, AWAY, events))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot end level");
    }

    @Test
    void eventsOfAMatchThatIsNotConcludedAreRejected() {
        List<MatchEvent> events = List.of(
                event(EventType.KICK_OFF, MatchSide.HOME),
                event(EventType.GOAL, MatchSide.HOME));

        assertThatThrownBy(() -> reader.read(HOME, AWAY, events)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aSuspendedMatchIsATieFromTheOfficialScoreDecidedInFullTimeAndTheResponsibleTeamLoses() {
        Score fieldScore = new Score(1, 0);
        Score officialScore = new Score(0, 3);
        List<MatchEvent> events = List.of(
                event(EventType.GOAL, MatchSide.HOME),
                suspension(MatchSide.HOME, fieldScore, officialScore));

        CupTie tie = reader.read(HOME, AWAY, events);

        CupTie expected = new CupTie(HOME, AWAY, 0, 3, 0, 0, AWAY, CupDecision.FULL_TIME);
        assertThat(tie).isEqualTo(expected);
        assertThat(tie.loser()).isEqualTo(HOME);
    }

    @Test
    void aSuspendedMatchCausedByTheAwayTeamIsWonByTheHomeTeam() {
        Score fieldScore = new Score(0, 1);
        Score officialScore = new Score(3, 0);
        List<MatchEvent> events = List.of(suspension(MatchSide.AWAY, fieldScore, officialScore));

        CupTie tie = reader.read(HOME, AWAY, events);

        CupTie expected = new CupTie(HOME, AWAY, 3, 0, 0, 0, HOME, CupDecision.FULL_TIME);
        assertThat(tie).isEqualTo(expected);
    }

    @Test
    void aReadyKnockoutResultDecidedInRegulationTimeIsAFullTimeTie() {
        KnockoutResult result = new KnockoutResult(MatchSide.HOME, 2, 1, KnockoutStage.REGULATION_TIME, 0, 0);

        CupTie tie = reader.from(HOME, AWAY, result);

        CupTie expected = new CupTie(HOME, AWAY, 2, 1, 0, 0, HOME, CupDecision.FULL_TIME);
        assertThat(tie).isEqualTo(expected);
    }

    @Test
    void aReadyKnockoutResultDecidedInExtraTimeIsAnExtraTimeTie() {
        KnockoutResult result = new KnockoutResult(MatchSide.AWAY, 1, 2, KnockoutStage.EXTRA_TIME, 0, 0);

        CupTie tie = reader.from(HOME, AWAY, result);

        CupTie expected = new CupTie(HOME, AWAY, 1, 2, 0, 0, AWAY, CupDecision.EXTRA_TIME);
        assertThat(tie).isEqualTo(expected);
    }

    @Test
    void aReadyKnockoutResultDecidedByTheShootoutIsAPenaltiesTieWithTheSeriesGoals() {
        KnockoutResult result = new KnockoutResult(MatchSide.AWAY, 1, 1, KnockoutStage.SHOOTOUT, 3, 4);

        CupTie tie = reader.from(HOME, AWAY, result);

        CupTie expected = new CupTie(HOME, AWAY, 1, 1, 3, 4, AWAY, CupDecision.PENALTIES);
        assertThat(tie).isEqualTo(expected);
    }

    @Test
    void aNullKnockoutResultIsRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> reader.from(HOME, AWAY, null))
                .withMessageContaining("knockout result");
    }

    @Test
    void aNullResultReaderIsRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> new CupTieReader(null))
                .withMessageContaining("result reader");
    }

    private List<MatchEvent> playedKnockoutDecidedIn(KnockoutStage stage) {
        Team home = team(HOME);
        Team away = team(AWAY);
        MatchEngine engine = new MatchEngine(EngineConfig.defaults());
        for (long seed = 0; seed < SEEDS; seed++) {
            Match match = engine.startKnockout(home, away, seed);
            List<MatchEvent> events = playToTheEnd(match);
            if (resultReader.read(events).decidedIn() == stage) {
                return events;
            }
        }
        throw new AssertionError("no knockout match decided in " + stage + " within " + SEEDS + " seeds");
    }

    private List<MatchEvent> playToTheEnd(Match match) {
        while (!match.isFinished()) {
            match.step();
        }
        return match.events();
    }

    private String nameOfTheSideWithMore(int homeValue, int awayValue) {
        return homeValue > awayValue ? HOME : AWAY;
    }

    private int goalsOf(List<MatchEvent> events, MatchSide side) {
        return (int) events.stream()
                .filter(event -> event.type() == EventType.GOAL)
                .filter(event -> event.side() == side)
                .count();
    }

    private int scoredKicksOf(List<MatchEvent> events, MatchSide side) {
        return (int) events.stream()
                .filter(event -> event.type() == EventType.SHOOTOUT_KICK)
                .filter(event -> event.side() == side)
                .filter(this::isScored)
                .count();
    }

    private boolean isScored(MatchEvent kick) {
        return kick.detail() instanceof EventDetail.ShootoutKick detail
                && detail.outcome() == ShootoutKickOutcome.SCORED;
    }

    private Team team(String name) {
        PlayerAttributes attributes = new PlayerAttributes(RATING, RATING, RATING, RATING, RATING, RATING, RATING,
                RATING, NEUTRAL_RATING);
        List<Player> starters = players(name, "S", attributes, 1, 4, 4, 2);
        List<Player> bench = players(name, "B", attributes, 1, 2, 2, 2);
        return new Team(name, PlayStyle.BALANCED, starters, bench);
    }

    private List<Player> players(String teamName, String group, PlayerAttributes attributes, int goalkeepers,
            int defenders, int midfielders, int forwards) {
        List<Player> players = new ArrayList<>();
        players.addAll(playersOf(teamName, group, Role.GOALKEEPER, goalkeepers, attributes));
        players.addAll(playersOf(teamName, group, Role.DEFENDER, defenders, attributes));
        players.addAll(playersOf(teamName, group, Role.MIDFIELDER, midfielders, attributes));
        players.addAll(playersOf(teamName, group, Role.FORWARD, forwards, attributes));
        return players;
    }

    private List<Player> playersOf(String teamName, String group, Role role, int count,
            PlayerAttributes attributes) {
        return IntStream.rangeClosed(1, count)
                .mapToObj(number -> new Player(teamName + "-" + group + "-" + role + "-" + number, role,
                        Player.DEFAULT_AGE, attributes))
                .toList();
    }

    private MatchEvent suspension(MatchSide responsibleSide, Score fieldScore, Score officialScore) {
        EventDetail detail = EventDetail.suspension(responsibleSide, fieldScore, officialScore);
        return event(EventType.MATCH_SUSPENDED, responsibleSide, detail);
    }

    private MatchEvent event(EventType type, MatchSide side) {
        EventDetail detail = EventDetail.none();
        return event(type, side, detail);
    }

    private MatchEvent event(EventType type, MatchSide side, EventDetail detail) {
        MatchTime time = new MatchTime(MatchPeriod.SECOND_HALF, 0);
        BallPosition ball = new BallPosition(side, ZoneRole.MIDFIELD);
        return new MatchEvent(1, time, type, side, ZoneRole.MIDFIELD, ball, PlayPhase.BUILD_UP,
                Participants.nobody(), 0, detail);
    }
}

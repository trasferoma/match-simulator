package org.tasktelemetry.matchsimulator.engine.knockout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.Match;
import org.tasktelemetry.matchsimulator.engine.MatchEngine;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.TestTeams;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.BallPosition;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class KnockoutResultReaderTest {

    private static final int SEEDS = 150;

    private final KnockoutResultReader reader = new KnockoutResultReader();

    @Test
    void aMatchDecidedInRegulationTimeIsWonByTheSideWithMoreGoals() {
        List<MatchEvent> events = List.of(
                event(EventType.KICK_OFF, MatchSide.HOME),
                event(EventType.GOAL, MatchSide.AWAY),
                event(EventType.GOAL, MatchSide.HOME),
                event(EventType.GOAL, MatchSide.AWAY),
                event(EventType.MATCH_END, MatchSide.AWAY));

        KnockoutResult result = reader.read(events);

        assertThat(result).isEqualTo(new KnockoutResult(MatchSide.AWAY, 1, 2, KnockoutStage.REGULATION_TIME, 0, 0));
    }

    @Test
    void aMatchDecidedInExtraTimeIsWonByTheSideWithMoreGoalsOfTheWholeMatch() {
        List<MatchEvent> events = List.of(
                event(EventType.GOAL, MatchSide.HOME),
                event(EventType.GOAL, MatchSide.AWAY),
                event(EventType.REGULATION_TIME_END, MatchSide.AWAY),
                event(EventType.EXTRA_TIME_START, MatchSide.HOME),
                event(EventType.GOAL, MatchSide.HOME),
                event(EventType.MATCH_END, MatchSide.HOME));

        KnockoutResult result = reader.read(events);

        assertThat(result).isEqualTo(new KnockoutResult(MatchSide.HOME, 2, 1, KnockoutStage.EXTRA_TIME, 0, 0));
    }

    @Test
    void aMatchDecidedByTheShootoutIsWonByTheSideThatScoresMoreInTheSeriesAndTheSeriesIsNotPartOfTheGoals() {
        List<MatchEvent> events = new ArrayList<>(List.of(
                event(EventType.GOAL, MatchSide.HOME),
                event(EventType.GOAL, MatchSide.AWAY),
                event(EventType.EXTRA_TIME_END, MatchSide.AWAY),
                event(EventType.SHOOTOUT_START, MatchSide.AWAY)));
        events.add(kick(MatchSide.HOME, ShootoutKickOutcome.SCORED, 1, 0, 1));
        events.add(kick(MatchSide.AWAY, ShootoutKickOutcome.SAVED, 1, 0, 1));
        events.add(kick(MatchSide.HOME, ShootoutKickOutcome.OFF_TARGET, 1, 0, 2));
        events.add(kick(MatchSide.AWAY, ShootoutKickOutcome.SCORED, 1, 1, 2));
        events.add(kick(MatchSide.HOME, ShootoutKickOutcome.SAVED, 1, 1, 3));
        events.add(kick(MatchSide.AWAY, ShootoutKickOutcome.SCORED, 1, 2, 3));
        events.add(event(EventType.MATCH_END, MatchSide.AWAY));

        KnockoutResult result = reader.read(events);

        assertThat(result).isEqualTo(new KnockoutResult(MatchSide.AWAY, 1, 1, KnockoutStage.SHOOTOUT, 1, 2));
    }

    @Test
    void aRegularMatchThatEndsLevelIsRejected() {
        List<MatchEvent> events = List.of(
                event(EventType.GOAL, MatchSide.HOME),
                event(EventType.GOAL, MatchSide.AWAY),
                event(EventType.MATCH_END, MatchSide.AWAY));

        assertThatThrownBy(() -> reader.read(events))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot end level");
    }

    @Test
    void eventsThatEndWithNeitherTheEndNorASuspensionAreRejected() {
        List<MatchEvent> unfinished = List.of(
                event(EventType.KICK_OFF, MatchSide.HOME),
                event(EventType.GOAL, MatchSide.HOME));
        List<MatchEvent> nothing = List.of();

        assertThatThrownBy(() -> reader.read(unfinished))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("MATCH_END");
        assertThatThrownBy(() -> reader.read(nothing)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aSuspendedMatchIsWonByTheSideNotResponsibleWithTheOfficialScoreAndIsDecidedInRegulationTime() {
        Score fieldScore = new Score(1, 0);
        Score officialScore = new Score(0, 3);
        List<MatchEvent> events = List.of(
                event(EventType.GOAL, MatchSide.HOME),
                suspension(MatchSide.HOME, fieldScore, officialScore));

        KnockoutResult result = reader.read(events);

        assertThat(result).isEqualTo(new KnockoutResult(MatchSide.AWAY, 0, 3, KnockoutStage.REGULATION_TIME, 0, 0));
    }

    @Test
    void aSuspensionWhoseOfficialScoreDoesNotFavourTheSideNotResponsibleIsRejected() {
        Score fieldScore = new Score(0, 0);
        Score officialScore = new Score(2, 2);
        List<MatchEvent> events = List.of(suspension(MatchSide.HOME, fieldScore, officialScore));

        assertThatThrownBy(() -> reader.read(events))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("must favour");
    }

    @Test
    void theResultOfAMatchPlayedByTheEngineAgreesWithItsEvents() {
        Team home = TestTeams.team("Home", PlayStyle.BALANCED, 60);
        Team away = TestTeams.team("Away", PlayStyle.BALANCED, 60);
        MatchEngine engine = new MatchEngine(EngineConfig.defaults());
        List<KnockoutStage> stages = new ArrayList<>();

        for (long seed = 0; seed < SEEDS; seed++) {
            List<MatchEvent> events = playToTheEnd(engine.startKnockout(home, away, seed));
            KnockoutResult result = reader.read(events);
            stages.add(result.decidedIn());

            assertThat(result.homeGoals()).isEqualTo(count(events, EventType.GOAL, MatchSide.HOME));
            assertThat(result.awayGoals()).isEqualTo(count(events, EventType.GOAL, MatchSide.AWAY));
            assertThat(result.hasShootout()).isEqualTo(events.stream()
                    .anyMatch(event -> event.type() == EventType.SHOOTOUT_START));
            assertThat(result.goalsOf(result.winner())).isGreaterThanOrEqualTo(result.goalsOf(result.winner()
                    .opposite()));
        }
        assertThat(stages).contains(KnockoutStage.REGULATION_TIME, KnockoutStage.EXTRA_TIME,
                KnockoutStage.SHOOTOUT);
    }

    private List<MatchEvent> playToTheEnd(Match match) {
        while (!match.isFinished()) {
            match.step();
        }
        return match.events();
    }

    private int count(List<MatchEvent> events, EventType type, MatchSide side) {
        return (int) events.stream()
                .filter(event -> event.type() == type)
                .filter(event -> event.side() == side)
                .count();
    }

    private MatchEvent kick(MatchSide side, ShootoutKickOutcome outcome, int homeScore, int awayScore,
            int kickNumber) {
        EventDetail detail = EventDetail.shootoutKick(outcome, homeScore, awayScore, kickNumber);
        return event(EventType.SHOOTOUT_KICK, side, detail);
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

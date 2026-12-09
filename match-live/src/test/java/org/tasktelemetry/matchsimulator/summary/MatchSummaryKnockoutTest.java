package org.tasktelemetry.matchsimulator.summary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.AWAY_FORWARD;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.AWAY_GOALKEEPER;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.HOME_FORWARD;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.GoalContext;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutResult;
import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutStage;
import org.tasktelemetry.matchsimulator.engine.knockout.ShootoutKickOutcome;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.narration.NarrationEvents;

class MatchSummaryKnockoutTest {

    private static final MatchTime FIRST_HALF_GOAL_TIME = new MatchTime(MatchPeriod.FIRST_HALF, 600);
    private static final MatchTime EXTRA_TIME_GOAL_TIME = new MatchTime(MatchPeriod.EXTRA_TIME_FIRST_HALF, 300);
    private static final MatchTime SHOOTOUT_TIME = new MatchTime(MatchPeriod.EXTRA_TIME_SECOND_HALF, 900);

    private final MatchSummaryCalculator calculator = new MatchSummaryCalculator();
    private final NarrationEvents fixture = new NarrationEvents();

    @Test
    void aShootoutMatchHasTheFieldScoreFromTheGoalsAndTheSeriesScoreSeparately() {
        goal(MatchSide.HOME, HOME_FORWARD, FIRST_HALF_GOAL_TIME);
        goal(MatchSide.AWAY, AWAY_FORWARD, EXTRA_TIME_GOAL_TIME);
        noPlayers(EventType.SHOOTOUT_START);
        kick(HOME_FORWARD, MatchSide.HOME, ShootoutKickOutcome.SCORED, 1, 0, 1);
        kick(AWAY_FORWARD, MatchSide.AWAY, ShootoutKickOutcome.SAVED, 1, 0, 1);
        noPlayers(EventType.MATCH_END);

        MatchSummary summary = calculator.summarizeKnockout(fixture.list());

        assertThat(summary.fieldScore()).isEqualTo(new Score(1, 1));
        assertThat(summary.shootoutScore()).contains(new Score(1, 0));
        assertThat(summary.goals()).hasSize(2);
        KnockoutResult result = summary.knockoutResult().orElseThrow();
        assertThat(result.winner()).isEqualTo(MatchSide.HOME);
        assertThat(result.decidedIn()).isEqualTo(KnockoutStage.SHOOTOUT);
    }

    @Test
    void theShootoutKicksAreNotGoalsAndDoNotChangeTheStatistics() {
        goal(MatchSide.HOME, HOME_FORWARD, FIRST_HALF_GOAL_TIME);
        noPlayers(EventType.MATCH_END);
        MatchSummary withoutShootout = calculator.summarize(fixture.list());
        NarrationEvents withKicks = new NarrationEvents();
        withKicks.addGoal(FIRST_HALF_GOAL_TIME, MatchSide.HOME, HOME_FORWARD, GoalContext.TAKES_THE_LEAD);
        withKicks.add(SHOOTOUT_TIME, EventType.SHOOTOUT_START, MatchSide.HOME, ZoneRole.MIDFIELD,
                Participants.nobody(), EventDetail.none());
        withKicks.add(SHOOTOUT_TIME, EventType.SHOOTOUT_KICK, MatchSide.HOME, ZoneRole.OPPONENT_BOX,
                kickers(HOME_FORWARD, MatchSide.HOME), EventDetail.shootoutKick(ShootoutKickOutcome.SCORED, 1, 0, 1));
        MatchSummary withKicksSummary = calculator.summarize(withKicks.list());

        assertThat(withKicksSummary.goals()).hasSameSizeAs(withoutShootout.goals());
        assertThat(withKicksSummary.home().shots()).isEqualTo(withoutShootout.home().shots());
        assertThat(withKicksSummary.fieldScore()).isEqualTo(new Score(1, 0));
    }

    @Test
    void aMatchDecidedInRegulationTimeHasNoSeriesScore() {
        goal(MatchSide.HOME, HOME_FORWARD, FIRST_HALF_GOAL_TIME);
        noPlayers(EventType.MATCH_END);

        MatchSummary summary = calculator.summarizeKnockout(fixture.list());

        assertThat(summary.shootoutScore()).isEmpty();
        assertThat(summary.knockoutResult().orElseThrow().decidedIn()).isEqualTo(KnockoutStage.REGULATION_TIME);
    }

    @Test
    void aMatchDecidedInExtraTimeIsReportedAsSuch() {
        noPlayers(EventType.REGULATION_TIME_END);
        noPlayers(EventType.EXTRA_TIME_START);
        goal(MatchSide.AWAY, AWAY_FORWARD, EXTRA_TIME_GOAL_TIME);
        noPlayers(EventType.MATCH_END);

        MatchSummary summary = calculator.summarizeKnockout(fixture.list());

        assertThat(summary.knockoutResult().orElseThrow().decidedIn()).isEqualTo(KnockoutStage.EXTRA_TIME);
        assertThat(summary.knockoutResult().orElseThrow().winner()).isEqualTo(MatchSide.AWAY);
    }

    @Test
    void theOrdinarySummaryHasNoKnockoutResult() {
        goal(MatchSide.HOME, HOME_FORWARD, FIRST_HALF_GOAL_TIME);
        noPlayers(EventType.MATCH_END);

        MatchSummary summary = calculator.summarize(fixture.list());

        assertThat(summary.knockoutResult()).isEmpty();
        assertThat(summary.shootoutScore()).isEmpty();
    }

    @Test
    void theOlderConstructorsStillBuildASummaryWithoutAKnockoutResult() {
        goal(MatchSide.HOME, HOME_FORWARD, FIRST_HALF_GOAL_TIME);
        MatchSummary summary = calculator.summarize(fixture.list());

        MatchSummary rebuilt = new MatchSummary(summary.goals(), summary.home(), summary.away());

        assertThat(rebuilt.knockoutResult()).isEmpty();
    }

    private void goal(MatchSide side, Player scorer, MatchTime time) {
        fixture.addGoal(time, side, scorer, GoalContext.TAKES_THE_LEAD);
    }

    private void noPlayers(EventType type) {
        fixture.add(SHOOTOUT_TIME, type, MatchSide.HOME, ZoneRole.MIDFIELD, Participants.nobody(),
                EventDetail.none());
    }

    private void kick(Player taker, MatchSide side, ShootoutKickOutcome outcome, int homeScore, int awayScore,
            int kickNumber) {
        EventDetail detail = EventDetail.shootoutKick(outcome, homeScore, awayScore, kickNumber);
        fixture.add(SHOOTOUT_TIME, EventType.SHOOTOUT_KICK, side, ZoneRole.OPPONENT_BOX, kickers(taker, side),
                detail);
    }

    private Participants kickers(Player taker, MatchSide side) {
        return Participants.of(taker, side, AWAY_GOALKEEPER, side.opposite());
    }

}

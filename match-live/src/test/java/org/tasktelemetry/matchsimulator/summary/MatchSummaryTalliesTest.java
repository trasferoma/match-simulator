package org.tasktelemetry.matchsimulator.summary;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.BallPosition;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.GoalContext;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.event.ShotKind;
import org.tasktelemetry.matchsimulator.engine.event.ShotProfile;
import org.tasktelemetry.matchsimulator.engine.event.ShotQuality;
import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutResult;
import org.tasktelemetry.matchsimulator.engine.knockout.ShootoutKickOutcome;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class MatchSummaryTalliesTest {

    private final MatchSummaryCalculator calculator = new MatchSummaryCalculator();
    private final MatchTallyCalculator tallyCalculator = new MatchTallyCalculator();
    private final Team home = RatedTeams.team("Casa", "H");
    private final Team away = RatedTeams.team("Ospite", "A");
    private final List<MatchEvent> events = new ArrayList<>();

    @Test
    void theSummaryWithTheTeamsCarriesTheTalliesOfTheEvents() {
        addGoalAndMatchEnd();

        MatchSummary summary = calculator.summarize(events, home, away);

        MatchTallies expected = tallyCalculator.calculate(events, home, away);
        assertThat(summary.tallies()).isEqualTo(expected);
        assertThat(summary.tallies().home()).isNotEmpty();
        assertThat(summary.tallies().away()).isNotEmpty();
    }

    @Test
    void theSummaryOfTheEventsAloneHasNoTallies() {
        addGoalAndMatchEnd();

        MatchSummary summary = calculator.summarize(events);

        assertThat(summary.tallies()).isEqualTo(MatchTallies.none());
    }

    @Test
    void theOlderConstructorsGiveEmptyTallies() {
        addGoalAndMatchEnd();
        MatchSummary summary = calculator.summarize(events, home, away);

        MatchSummary rebuilt = new MatchSummary(summary.goals(), summary.home(), summary.away());
        MatchSummary rebuiltWithRatings = new MatchSummary(summary.goals(), summary.home(), summary.away(),
                summary.suspension(), summary.incidents(), summary.occurrences(), summary.knockoutOutcome(),
                summary.ratings());

        assertThat(rebuilt.tallies()).isEqualTo(MatchTallies.none());
        assertThat(rebuiltWithRatings.tallies()).isEqualTo(MatchTallies.none());
        assertThat(rebuiltWithRatings.ratings()).isEqualTo(summary.ratings());
    }

    @Test
    void withTalliesReplacesTheTalliesAndKeepsEverythingElse() {
        addKnockoutDecidedOnPenalties();
        MatchSummary summary = calculator.summarizeKnockout(events, home, away);
        PlayerTally chosen = new PlayerTally("Casa", "H-F1", 90, 3, 0, 0);
        MatchTallies replacement = new MatchTallies(List.of(chosen), List.of());

        MatchSummary replaced = summary.withTallies(replacement);

        assertThat(replaced.tallies()).isEqualTo(replacement);
        assertThat(replaced.withTallies(summary.tallies())).isEqualTo(summary);
    }

    @Test
    void addingTheRatingsOrTheKnockoutResultKeepsTheTallies() {
        addKnockoutDecidedOnPenalties();
        MatchSummary summary = calculator.summarize(events, home, away);
        KnockoutResult result = calculator.summarizeKnockout(events).knockoutResult().orElseThrow();

        MatchSummary withResult = summary.withKnockoutResult(result);
        MatchSummary withRatings = summary.withRatings(summary.ratings());

        assertThat(withResult.tallies()).isEqualTo(summary.tallies());
        assertThat(withRatings.tallies()).isEqualTo(summary.tallies());
    }

    @Test
    void theKnockoutSummaryCarriesTheSameTalliesAsTheOrdinaryOneForThePlayedPart() {
        addKnockoutDecidedOnPenalties();

        MatchSummary knockout = calculator.summarizeKnockout(events, home, away);
        MatchSummary ordinary = calculator.summarize(events, home, away);

        assertThat(knockout.tallies()).isEqualTo(ordinary.tallies());
        assertThat(knockout.knockoutResult()).isPresent();
        PlayerTally homeForward = knockout.tallies().home().get(RatedTeams.FIRST_FORWARD);
        assertThat(homeForward.goals()).isEqualTo(1);
        assertThat(homeForward.minutes()).isEqualTo(120);
    }

    private void addGoalAndMatchEnd() {
        Player scorer = home.starters().get(RatedTeams.FIRST_FORWARD);
        add(EventType.GOAL, MatchSide.HOME, firstHalf(30), Participants.of(scorer, MatchSide.HOME), goalDetail());
        add(EventType.MATCH_END, MatchSide.HOME, secondHalf(45), Participants.nobody(), EventDetail.none());
    }

    private void addKnockoutDecidedOnPenalties() {
        Player homeScorer = home.starters().get(RatedTeams.FIRST_FORWARD);
        Player awayScorer = away.starters().get(RatedTeams.FIRST_FORWARD);
        Player homeKeeper = home.starters().get(RatedTeams.GOALKEEPER);
        Player awayKeeper = away.starters().get(RatedTeams.GOALKEEPER);
        MatchTime extraTimeGoal = new MatchTime(MatchPeriod.EXTRA_TIME_FIRST_HALF, 300);
        MatchTime endOfExtraTime = new MatchTime(MatchPeriod.EXTRA_TIME_SECOND_HALF, MatchPeriod.EXTRA_TIME_SECONDS);
        add(EventType.GOAL, MatchSide.HOME, firstHalf(10), Participants.of(homeScorer, MatchSide.HOME), goalDetail());
        add(EventType.GOAL, MatchSide.AWAY, extraTimeGoal, Participants.of(awayScorer, MatchSide.AWAY), goalDetail());
        add(EventType.SHOOTOUT_START, MatchSide.HOME, endOfExtraTime, Participants.nobody(), EventDetail.none());
        EventDetail scored = EventDetail.shootoutKick(ShootoutKickOutcome.SCORED, 1, 0, 1);
        Participants homeKick = Participants.of(homeScorer, MatchSide.HOME, awayKeeper, MatchSide.AWAY);
        add(EventType.SHOOTOUT_KICK, MatchSide.HOME, endOfExtraTime, homeKick, scored);
        EventDetail saved = EventDetail.shootoutKick(ShootoutKickOutcome.SAVED, 1, 0, 1);
        Participants awayKick = Participants.of(awayScorer, MatchSide.AWAY, homeKeeper, MatchSide.HOME);
        add(EventType.SHOOTOUT_KICK, MatchSide.AWAY, endOfExtraTime, awayKick, saved);
        add(EventType.MATCH_END, MatchSide.HOME, endOfExtraTime, Participants.nobody(), EventDetail.none());
    }

    private void add(EventType type, MatchSide side, MatchTime time, Participants participants,
            EventDetail detail) {
        BallPosition ball = new BallPosition(side, ZoneRole.MIDFIELD);
        int order = events.size() + 1;
        events.add(new MatchEvent(order, time, type, side, ZoneRole.MIDFIELD, ball, PlayPhase.BUILD_UP, participants,
                0, detail));
    }

    private EventDetail goalDetail() {
        ShotProfile profile = ShotProfile.ofShot(0.2, ShotKind.FOOT, ShotQuality.HALF_CHANCE);
        return EventDetail.goal(profile, GoalContext.TAKES_THE_LEAD);
    }

    private MatchTime firstHalf(int minute) {
        return new MatchTime(MatchPeriod.FIRST_HALF, minute * MatchPeriod.SECONDS_PER_MINUTE);
    }

    private MatchTime secondHalf(int minuteIntoTheHalf) {
        return new MatchTime(MatchPeriod.SECOND_HALF, minuteIntoTheHalf * MatchPeriod.SECONDS_PER_MINUTE);
    }
}

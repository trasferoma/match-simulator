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

class MatchSummaryRatingsTest {

    private final MatchSummaryCalculator calculator = new MatchSummaryCalculator();
    private final MatchRatingCalculator ratingCalculator = MatchRatingCalculator.standard();
    private final Team home = RatedTeams.team("Casa", "H");
    private final Team away = RatedTeams.team("Ospite", "A");
    private final List<MatchEvent> events = new ArrayList<>();

    @Test
    void theSummaryOfTheEventsAloneHasNoRatings() {
        addGoalAndMatchEnd();

        MatchSummary summary = calculator.summarize(events);

        assertThat(summary.ratings().home()).isEmpty();
        assertThat(summary.ratings().away()).isEmpty();
    }

    @Test
    void theSummaryWithTheTeamsCarriesTheRatingsOfTheEvents() {
        addGoalAndMatchEnd();

        MatchSummary summary = calculator.summarize(events, home, away);

        MatchRatings expected = ratingCalculator.calculate(events, home, away);
        assertThat(summary.ratings()).isEqualTo(expected);
        assertThat(summary.ratings().home()).isNotEmpty();
        assertThat(summary.goals()).isEqualTo(calculator.summarize(events).goals());
    }

    @Test
    void theKnockoutSummaryWithTheTeamsCarriesTheRatingsAndTheKnockoutResult() {
        addKnockoutDecidedOnPenalties();

        MatchSummary summary = calculator.summarizeKnockout(events, home, away);

        MatchRatings expected = ratingCalculator.calculate(events, home, away);
        assertThat(summary.ratings()).isEqualTo(expected);
        assertThat(summary.knockoutResult()).isPresent();
        assertThat(summary.ratings().home().get(0).minutes()).isEqualTo(120);
    }

    @Test
    void theOlderConstructorsAndTheKnockoutSummaryOfTheEventsAloneGiveEmptyRatings() {
        addKnockoutDecidedOnPenalties();
        MatchSummary summary = calculator.summarizeKnockout(events);

        MatchSummary rebuilt = new MatchSummary(summary.goals(), summary.home(), summary.away());
        MatchSummary rebuiltWithResult = new MatchSummary(summary.goals(), summary.home(), summary.away(),
                summary.suspension(), summary.incidents(), summary.occurrences(), summary.knockoutOutcome());

        assertThat(summary.ratings().home()).isEmpty();
        assertThat(rebuilt.ratings().away()).isEmpty();
        assertThat(rebuiltWithResult.ratings().home()).isEmpty();
        assertThat(rebuiltWithResult.knockoutResult()).isPresent();
    }

    @Test
    void addingTheRatingsKeepsTheKnockoutResultAndAddingTheResultKeepsTheRatings() {
        addKnockoutDecidedOnPenalties();
        MatchSummary withRatings = calculator.summarize(events, home, away);
        KnockoutResult result = calculator.summarizeKnockout(events).knockoutResult().orElseThrow();

        MatchSummary withBoth = withRatings.withKnockoutResult(result);
        MatchSummary ratingsAddedLast = calculator.summarizeKnockout(events)
                .withRatings(withRatings.ratings())
                .withTallies(withRatings.tallies());

        assertThat(withBoth.ratings()).isEqualTo(withRatings.ratings());
        assertThat(withBoth.knockoutResult()).contains(result);
        assertThat(ratingsAddedLast).isEqualTo(withBoth);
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

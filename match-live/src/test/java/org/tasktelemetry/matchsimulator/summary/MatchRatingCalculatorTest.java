package org.tasktelemetry.matchsimulator.summary;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.BallPosition;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.FoulSeverity;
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
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class MatchRatingCalculatorTest {

    private static final Deployment DEPLOYMENT = new Deployment(4, 4, 2);

    private final MatchRatingCalculator calculator = MatchRatingCalculator.standard();
    private final Team home = RatedTeams.team("Casa", "H");
    private final Team away = RatedTeams.team("Ospite", "A");
    private final List<MatchEvent> events = new ArrayList<>();

    @Test
    void aMatchWithoutEventsHasNoRatings() {
        MatchRatings ratings = calculator.calculate(events, home, away);

        assertThat(ratings.home()).isEmpty();
        assertThat(ratings.away()).isEmpty();
    }

    @Test
    void theScorerAndTheCleanSheetOfTheWinnersAndTheConcededGoalOfTheLosersGiveTheExpectedRatings() {
        events.add(goal(MatchSide.HOME, homePlayer(RatedTeams.FIRST_FORWARD), minute(30)));
        events.add(matchEnd());

        MatchRatings ratings = calculator.calculate(events, home, away);

        assertThat(ratingOf(ratings.home(), "H-F1")).isEqualTo(72);
        assertThat(ratingOf(ratings.home(), "H-F2")).isEqualTo(62);
        assertThat(ratingOf(ratings.home(), "H-GK")).isEqualTo(67);
        assertThat(ratingOf(ratings.home(), "H-D1")).isEqualTo(67);
        assertThat(ratingOf(ratings.home(), "H-M1")).isEqualTo(62);
        assertThat(ratingOf(ratings.away(), "A-GK")).isEqualTo(55);
        assertThat(ratingOf(ratings.away(), "A-D1")).isEqualTo(55);
        assertThat(ratingOf(ratings.away(), "A-M1")).isEqualTo(58);
        assertThat(ratingOf(ratings.away(), "A-F1")).isEqualTo(58);
    }

    @Test
    void theRatingsListTheStartersInFormationOrderWithTheirRoleAndMinutes() {
        events.add(matchEnd());

        MatchRatings ratings = calculator.calculate(events, home, away);

        assertThat(ratings.home()).hasSize(11);
        assertThat(ratings.home().get(0)).isEqualTo(new PlayerRating("Casa", "H-GK", Role.GOALKEEPER, 90, 65));
        assertThat(ratings.home().get(10).playerName()).isEqualTo("H-F2");
        assertThat(ratings.home().get(10).role()).isEqualTo(Role.FORWARD);
        assertThat(ratings.away().get(0).teamName()).isEqualTo("Ospite");
    }

    @Test
    void anAssistantGetsTheAssistBonusAndTheGoalkeeperTheSaveBonus() {
        Player scorer = homePlayer(RatedTeams.FIRST_FORWARD);
        Player assistant = homePlayer(RatedTeams.FIRST_MIDFIELDER);
        events.add(goalAssistedBy(scorer, assistant, minute(20)));
        events.add(save(awayPlayer(RatedTeams.SECOND_FORWARD), homePlayer(RatedTeams.GOALKEEPER)));
        events.add(matchEnd());

        MatchRatings ratings = calculator.calculate(events, home, away);

        assertThat(ratingOf(ratings.home(), "H-M1")).isEqualTo(67);
        assertThat(ratingOf(ratings.home(), "H-GK")).isEqualTo(68);
    }

    @Test
    void theGoalkeeperWithSavesAndACleanSheetOfADrawGetsTheSaveAndTheCleanSheetBonuses() {
        Player shooter = awayPlayer(RatedTeams.FIRST_FORWARD);
        Player goalkeeper = homePlayer(RatedTeams.GOALKEEPER);
        events.add(save(shooter, goalkeeper));
        events.add(save(shooter, goalkeeper));
        events.add(save(shooter, goalkeeper));
        events.add(matchEnd());

        MatchRatings ratings = calculator.calculate(events, home, away);

        assertThat(ratingOf(ratings.home(), "H-GK")).isEqualTo(68);
        assertThat(ratingOf(ratings.home(), "H-D2")).isEqualTo(65);
        assertThat(ratingOf(ratings.away(), "A-F1")).isEqualTo(60);
        assertThat(ratingOf(ratings.away(), "A-GK")).isEqualTo(65);
    }

    @Test
    void aBookedDefenderWhoConcedesAGoalAndLosesAddsAllThePenalties() {
        events.add(plain(EventType.YELLOW_CARD, MatchSide.AWAY, awayPlayer(RatedTeams.FIRST_DEFENDER), minute(20)));
        events.add(goal(MatchSide.HOME, homePlayer(RatedTeams.FIRST_FORWARD), minute(30)));
        events.add(matchEnd());

        MatchRatings ratings = calculator.calculate(events, home, away);

        assertThat(ratingOf(ratings.away(), "A-D1")).isEqualTo(51);
    }

    @Test
    void aMidfielderPlayingInDefenceTakesNeitherThePenaltyOfTheConcededGoalNorTheCleanSheetBonus() {
        Team homeWithMidfielderInDefence = RatedTeams.teamWithLastMidfielderInDefence("Casa", "H");
        events.add(goal(MatchSide.AWAY, awayPlayer(RatedTeams.FIRST_FORWARD), minute(30)));
        events.add(matchEnd());

        MatchRatings withConcededGoal = calculator.calculate(events, homeWithMidfielderInDefence, away);

        assertThat(ratingOf(withConcededGoal.home(), "H-M4")).isEqualTo(58);
        assertThat(ratingOf(withConcededGoal.home(), "H-D1")).isEqualTo(55);

        events.clear();
        events.add(matchEnd());

        MatchRatings withCleanSheet = calculator.calculate(events, homeWithMidfielderInDefence, away);

        assertThat(ratingOf(withCleanSheet.home(), "H-M4")).isEqualTo(60);
        assertThat(ratingOf(withCleanSheet.home(), "H-D1")).isEqualTo(65);
    }

    @Test
    void aStarterSubstitutedAtTheSixtiethMinuteHasSixtyMinutesAndTheSubstituteTheRest() {
        Player leaving = homePlayer(RatedTeams.FIRST_MIDFIELDER);
        Player entering = homeBenchPlayer(RatedTeams.BENCH_MIDFIELDER);
        events.add(substitution(MatchSide.HOME, leaving, entering, minute(60)));
        events.add(matchEnd());

        MatchRatings ratings = calculator.calculate(events, home, away);

        assertThat(minutesOf(ratings.home(), "H-M1")).isEqualTo(60);
        assertThat(minutesOf(ratings.home(), "H-SubM")).isEqualTo(30);
    }

    @Test
    void aSubstituteEnteredAtTheSeventiethMinuteIsRatedWhileOneEnteredAtTheEightyFifthIsNot() {
        events.add(substitution(MatchSide.HOME, homePlayer(RatedTeams.FIRST_MIDFIELDER),
                homeBenchPlayer(RatedTeams.BENCH_MIDFIELDER), minute(70)));
        events.add(substitution(MatchSide.HOME, homePlayer(RatedTeams.FIRST_FORWARD),
                homeBenchPlayer(RatedTeams.BENCH_FORWARD), minute(85)));
        events.add(matchEnd());

        MatchRatings ratings = calculator.calculate(events, home, away);

        assertThat(minutesOf(ratings.home(), "H-SubM")).isEqualTo(20);
        assertThat(namesOf(ratings.home())).doesNotContain("H-SubF", "H-SubGK", "H-SubD");
        assertThat(minutesOf(ratings.home(), "H-F1")).isEqualTo(85);
    }

    @Test
    void aSubstituteComesAfterTheStartersInTheList() {
        events.add(substitution(MatchSide.HOME, homePlayer(RatedTeams.FIRST_MIDFIELDER),
                homeBenchPlayer(RatedTeams.BENCH_MIDFIELDER), minute(60)));
        events.add(matchEnd());

        MatchRatings ratings = calculator.calculate(events, home, away);

        assertThat(namesOf(ratings.home())).hasSize(12);
        assertThat(ratings.home().get(11).playerName()).isEqualTo("H-SubM");
    }

    @Test
    void aPlayerSentOffAtTheThirtiethMinuteKeepsTheRatingWithThePenalty() {
        events.add(plain(EventType.RED_CARD, MatchSide.HOME, homePlayer(RatedTeams.FIRST_DEFENDER), minute(30)));
        events.add(matchEnd());

        MatchRatings ratings = calculator.calculate(events, home, away);

        assertThat(minutesOf(ratings.home(), "H-D1")).isEqualTo(30);
        assertThat(ratingOf(ratings.home(), "H-D1")).isEqualTo(45);
    }

    @Test
    void aSecondYellowCardCostsTheSamePenaltyAsADirectRed() {
        events.add(plain(EventType.SECOND_YELLOW_CARD, MatchSide.HOME, homePlayer(RatedTeams.FIRST_MIDFIELDER),
                minute(40)));
        events.add(matchEnd());

        MatchRatings ratings = calculator.calculate(events, home, away);

        assertThat(minutesOf(ratings.home(), "H-M1")).isEqualTo(40);
        assertThat(ratingOf(ratings.home(), "H-M1")).isEqualTo(45);
    }

    @Test
    void aPlayerSentOffOrInjuredBeforeTheTwentiethMinuteHasNoRating() {
        events.add(plain(EventType.RED_CARD, MatchSide.HOME, homePlayer(RatedTeams.FIRST_DEFENDER), minute(15)));
        events.add(injury(MatchSide.AWAY, awayPlayer(RatedTeams.FIRST_MIDFIELDER), minute(15)));
        events.add(matchEnd());

        MatchRatings ratings = calculator.calculate(events, home, away);

        assertThat(namesOf(ratings.home())).doesNotContain("H-D1");
        assertThat(namesOf(ratings.away())).doesNotContain("A-M1");
        assertThat(ratings.home()).hasSize(10);
        assertThat(ratings.away()).hasSize(10);
    }

    @Test
    void anInjuredPlayerAtTheThirtiethMinuteKeepsTheRatingWithoutPenaltyAndTheReplacementDoesNotCountHimTwice() {
        Player injured = homePlayer(RatedTeams.FIRST_MIDFIELDER);
        events.add(injury(MatchSide.HOME, injured, minute(30)));
        events.add(substitution(MatchSide.HOME, injured, homeBenchPlayer(RatedTeams.BENCH_MIDFIELDER), minute(31)));
        events.add(matchEnd());

        MatchRatings ratings = calculator.calculate(events, home, away);

        assertThat(minutesOf(ratings.home(), "H-M1")).isEqualTo(30);
        assertThat(ratingOf(ratings.home(), "H-M1")).isEqualTo(60);
        assertThat(minutesOf(ratings.home(), "H-SubM")).isEqualTo(59);
    }

    @Test
    void aGoalConcededAfterTheDefenderLeftDoesNotCostHim() {
        Player defender = homePlayer(RatedTeams.FIRST_DEFENDER);
        events.add(substitution(MatchSide.HOME, defender, homeBenchPlayer(RatedTeams.BENCH_DEFENDER), minute(40)));
        events.add(goal(MatchSide.AWAY, awayPlayer(RatedTeams.FIRST_FORWARD), minute(50)));
        events.add(matchEnd());

        MatchRatings ratings = calculator.calculate(events, home, away);

        assertThat(ratingOf(ratings.home(), "H-D1")).isEqualTo(58);
        assertThat(ratingOf(ratings.home(), "H-SubD")).isEqualTo(55);
        assertThat(ratingOf(ratings.home(), "H-D2")).isEqualTo(55);
    }

    @Test
    void aSuspendedMatchIsRatedOnTheEventsPlayedWithTheResultOnTheFieldScore() {
        events.add(goal(MatchSide.HOME, homePlayer(RatedTeams.FIRST_FORWARD), minute(20)));
        events.add(suspension(minute(50)));

        MatchRatings ratings = calculator.calculate(events, home, away);

        assertThat(minutesOf(ratings.home(), "H-F1")).isEqualTo(50);
        assertThat(ratingOf(ratings.home(), "H-F1")).isEqualTo(72);
        assertThat(ratingOf(ratings.home(), "H-GK")).isEqualTo(62);
        assertThat(ratingOf(ratings.away(), "A-F1")).isEqualTo(58);
    }

    @Test
    void aKnockoutMatchDecidedOnPenaltiesRunsToTheEndOfExtraTimeWithoutResultBonusNorShootoutVotes() {
        Player homeScorer = homePlayer(RatedTeams.FIRST_FORWARD);
        Player awayScorer = awayPlayer(RatedTeams.FIRST_FORWARD);
        Player homeKeeper = homePlayer(RatedTeams.GOALKEEPER);
        Player awayKeeper = awayPlayer(RatedTeams.GOALKEEPER);
        events.add(goal(MatchSide.HOME, homeScorer, minute(30)));
        events.add(goal(MatchSide.AWAY, awayScorer, extraTime(100)));
        events.add(shootoutEvent(EventType.SHOOTOUT_START, MatchSide.HOME, Participants.nobody(),
                EventDetail.none()));
        events.add(shootoutKick(MatchSide.HOME, homeScorer, awayKeeper, ShootoutKickOutcome.SAVED));
        events.add(shootoutKick(MatchSide.AWAY, awayScorer, homeKeeper, ShootoutKickOutcome.SCORED));
        events.add(shootoutEvent(EventType.MATCH_END, MatchSide.HOME, Participants.nobody(), EventDetail.none()));

        MatchRatings ratings = calculator.calculate(events, home, away);

        assertThat(minutesOf(ratings.home(), "H-F1")).isEqualTo(120);
        assertThat(ratingOf(ratings.home(), "H-F1")).isEqualTo(70);
        assertThat(ratingOf(ratings.away(), "A-F1")).isEqualTo(70);
        assertThat(ratingOf(ratings.home(), "H-GK")).isEqualTo(57);
        assertThat(ratingOf(ratings.away(), "A-GK")).isEqualTo(57);
        assertThat(ratingOf(ratings.home(), "H-M1")).isEqualTo(60);
    }

    @Test
    void aKnockoutMatchWonInExtraTimeGivesTheResultBonusAndTheMinutesUpToTheEndOfExtraTime() {
        events.add(goal(MatchSide.HOME, homePlayer(RatedTeams.FIRST_FORWARD), extraTime(100)));
        events.add(shootoutEvent(EventType.MATCH_END, MatchSide.HOME, Participants.nobody(), EventDetail.none()));

        MatchRatings ratings = calculator.calculate(events, home, away);

        assertThat(minutesOf(ratings.home(), "H-GK")).isEqualTo(120);
        assertThat(ratingOf(ratings.home(), "H-GK")).isEqualTo(67);
        assertThat(ratingOf(ratings.away(), "A-M1")).isEqualTo(58);
    }

    @Test
    void theOtherContributionsOfAnEventAreAddedToTheirPlayer() {
        events.add(plain(EventType.TACKLE, MatchSide.AWAY, homePlayer(RatedTeams.FIRST_DEFENDER), minute(10)));
        events.add(plain(EventType.INTERCEPTION, MatchSide.AWAY, homePlayer(RatedTeams.FIRST_DEFENDER), minute(11)));
        events.add(plain(EventType.CLEARANCE, MatchSide.AWAY, homePlayer(RatedTeams.FIRST_DEFENDER), minute(12)));
        events.add(plain(EventType.DRIBBLE_COMPLETED, MatchSide.HOME, homePlayer(RatedTeams.FIRST_MIDFIELDER),
                minute(13)));
        events.add(plain(EventType.OFFSIDE, MatchSide.HOME, homePlayer(RatedTeams.FIRST_FORWARD), minute(14)));
        events.add(foul(homePlayer(RatedTeams.LAST_MIDFIELDER), FoulSeverity.LIGHT));
        events.add(foul(awayPlayer(RatedTeams.LAST_MIDFIELDER), FoulSeverity.HARD));
        events.add(foul(awayPlayer(RatedTeams.FIRST_FORWARD), FoulSeverity.RECKLESS));
        events.add(matchEnd());

        MatchRatings ratings = calculator.calculate(events, home, away);

        assertThat(ratingOf(ratings.home(), "H-D1")).isEqualTo(68);
        assertThat(ratingOf(ratings.home(), "H-M1")).isEqualTo(60);
        assertThat(ratingOf(ratings.home(), "H-F1")).isEqualTo(58);
        assertThat(ratingOf(ratings.home(), "H-M4")).isEqualTo(57);
        assertThat(ratingOf(ratings.away(), "A-M4")).isEqualTo(56);
        assertThat(ratingOf(ratings.away(), "A-F1")).isEqualTo(54);
    }

    @Test
    void everyRatedPlayerIsReportedToTheObserverWithTheContributionsThatMakeHisRating() {
        List<RatingBreakdown> breakdowns = new ArrayList<>();
        MatchRatingCalculator observedCalculator = MatchRatingCalculator.standardObservedBy(breakdowns::add);
        events.add(goal(MatchSide.HOME, homePlayer(RatedTeams.FIRST_FORWARD), minute(30)));
        events.add(matchEnd());

        MatchRatings ratings = observedCalculator.calculate(events, home, away);

        assertThat(breakdowns).hasSize(ratings.home().size() + ratings.away().size());
        RatingBreakdown scorer = breakdowns.get(RatedTeams.FIRST_FORWARD);
        assertThat(scorer.role()).isEqualTo(Role.FORWARD);
        assertThat(scorer.tenthsOf(RatingContribution.GOAL)).isEqualTo(10);
        assertThat(scorer.tenthsOf(RatingContribution.TEAM_RESULT)).isEqualTo(2);
        RatingBreakdown conceding = breakdowns.get(11);
        assertThat(conceding.role()).isEqualTo(Role.GOALKEEPER);
        assertThat(conceding.tenthsOf(RatingContribution.GOAL_CONCEDED)).isEqualTo(-3);
        assertThat(conceding.tenthsOf(RatingContribution.TEAM_RESULT)).isEqualTo(-2);
    }

    @Test
    void theRatingStaysInsideTheScale() {
        Player scorer = homePlayer(RatedTeams.FIRST_FORWARD);
        Player reckless = awayPlayer(RatedTeams.FIRST_FORWARD);
        for (int goalNumber = 1; goalNumber <= 6; goalNumber++) {
            events.add(goal(MatchSide.HOME, scorer, minute(goalNumber)));
        }
        for (int foulNumber = 1; foulNumber <= 8; foulNumber++) {
            events.add(foul(reckless, FoulSeverity.RECKLESS));
        }
        events.add(matchEnd());

        MatchRatings ratings = calculator.calculate(events, home, away);

        assertThat(ratingOf(ratings.home(), "H-F1")).isEqualTo(PlayerRating.MAX_RATING_TENTHS);
        assertThat(ratingOf(ratings.away(), "A-F1")).isEqualTo(PlayerRating.MIN_RATING_TENTHS);
    }

    @Test
    void thePassingVolumeDoesNotChangeTheRatings() {
        events.add(goal(MatchSide.HOME, homePlayer(RatedTeams.FIRST_FORWARD), minute(30)));
        events.add(matchEnd());
        MatchRatings withoutPasses = calculator.calculate(events, home, away);
        events.clear();
        events.add(goal(MatchSide.HOME, homePlayer(RatedTeams.FIRST_FORWARD), minute(30)));
        for (int pass = 0; pass < 50; pass++) {
            events.add(plain(EventType.PASS_COMPLETED, MatchSide.HOME, homePlayer(RatedTeams.FIRST_MIDFIELDER),
                    minute(31)));
            events.add(plain(EventType.BALL_CIRCULATED, MatchSide.AWAY, awayPlayer(RatedTeams.FIRST_MIDFIELDER),
                    minute(32)));
        }
        events.add(matchEnd());

        MatchRatings withPasses = calculator.calculate(events, home, away);

        assertThat(withPasses).isEqualTo(withoutPasses);
    }

    @Test
    void theSameEventsGiveTheSameRatingsAndTheEventsAreNotModified() {
        events.add(goal(MatchSide.HOME, homePlayer(RatedTeams.FIRST_FORWARD), minute(30)));
        events.add(plain(EventType.YELLOW_CARD, MatchSide.AWAY, awayPlayer(RatedTeams.FIRST_DEFENDER), minute(40)));
        events.add(matchEnd());
        List<MatchEvent> eventsBefore = List.copyOf(events);

        MatchRatings first = calculator.calculate(events, home, away);
        MatchRatings second = calculator.calculate(events, home, away);

        assertThat(second).isEqualTo(first);
        assertThat(events).isEqualTo(eventsBefore);
    }

    private Player homePlayer(int starterIndex) {
        return home.starters().get(starterIndex);
    }

    private Player awayPlayer(int starterIndex) {
        return away.starters().get(starterIndex);
    }

    private Player homeBenchPlayer(int benchIndex) {
        return home.bench().get(benchIndex);
    }

    private int ratingOf(List<PlayerRating> ratings, String playerName) {
        return findRating(ratings, playerName).ratingTenths();
    }

    private int minutesOf(List<PlayerRating> ratings, String playerName) {
        return findRating(ratings, playerName).minutes();
    }

    private PlayerRating findRating(List<PlayerRating> ratings, String playerName) {
        return ratings.stream()
                .filter(rating -> rating.playerName().equals(playerName))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no rating for " + playerName + " in " + ratings));
    }

    private List<String> namesOf(List<PlayerRating> ratings) {
        return ratings.stream()
                .map(PlayerRating::playerName)
                .toList();
    }

    private MatchEvent goal(MatchSide side, Player scorer, MatchTime time) {
        ShotProfile profile = ShotProfile.ofShot(0.2, ShotKind.FOOT, ShotQuality.HALF_CHANCE);
        EventDetail detail = EventDetail.goal(profile, GoalContext.TAKES_THE_LEAD);
        return event(EventType.GOAL, side, time, Participants.of(scorer, side), detail);
    }

    private MatchEvent goalAssistedBy(Player scorer, Player assistant, MatchTime time) {
        ShotProfile profile = ShotProfile.ofShot(0.2, ShotKind.FOOT, ShotQuality.HALF_CHANCE);
        EventDetail detail = EventDetail.goal(profile, GoalContext.TAKES_THE_LEAD);
        Participants participants = Participants.of(scorer, MatchSide.HOME, assistant, MatchSide.HOME);
        return event(EventType.GOAL, MatchSide.HOME, time, participants, detail);
    }

    private MatchEvent save(Player shooter, Player goalkeeper) {
        MatchSide shooterSide = sideOf(shooter);
        ShotProfile profile = ShotProfile.ofShot(0.2, ShotKind.FOOT, ShotQuality.HALF_CHANCE);
        EventDetail detail = EventDetail.save(profile, SaveQuality.ROUTINE);
        Participants participants = Participants.of(shooter, shooterSide, goalkeeper, shooterSide.opposite());
        return event(EventType.SHOT_SAVED, shooterSide, minute(10), participants, detail);
    }

    private MatchEvent foul(Player fouler, FoulSeverity severity) {
        MatchSide foulerSide = sideOf(fouler);
        Player fouled = fouledOpponentOf(foulerSide);
        EventDetail detail = EventDetail.foul(severity, false);
        Participants participants = Participants.of(fouler, foulerSide, fouled, foulerSide.opposite());
        return event(EventType.FOUL, foulerSide.opposite(), minute(10), participants, detail);
    }

    private Player fouledOpponentOf(MatchSide foulerSide) {
        if (foulerSide == MatchSide.HOME) {
            return awayPlayer(RatedTeams.SECOND_FORWARD);
        }
        return homePlayer(RatedTeams.SECOND_FORWARD);
    }

    private MatchSide sideOf(Player player) {
        if (home.starters().contains(player)) {
            return MatchSide.HOME;
        }
        return MatchSide.AWAY;
    }

    private MatchEvent plain(EventType type, MatchSide side, Player player, MatchTime time) {
        EventDetail detail = detailOf(type);
        return event(type, side, time, Participants.of(player, sideOf(player)), detail);
    }

    private EventDetail detailOf(EventType type) {
        if (type.isDismissal()) {
            return EventDetail.playerRemoved(DEPLOYMENT);
        }
        return EventDetail.none();
    }

    private MatchEvent injury(MatchSide side, Player injured, MatchTime time) {
        EventDetail detail = EventDetail.injury(InjurySeverity.LIGHT, InjuryOrigin.CHANCE, DEPLOYMENT);
        return event(EventType.INJURY, side, time, Participants.of(injured, side), detail);
    }

    private MatchEvent substitution(MatchSide side, Player leaving, Player entering, MatchTime time) {
        EventDetail detail = EventDetail.lineupChange(leaving.role(), ChangeReason.MANAGER_DECISION, DEPLOYMENT,
                DEPLOYMENT);
        Participants participants = Participants.of(leaving, side, entering, side);
        return event(EventType.SUBSTITUTION, side, time, participants, detail);
    }

    private MatchEvent suspension(MatchTime time) {
        Score fieldScore = new Score(1, 0);
        EventDetail detail = EventDetail.suspension(MatchSide.AWAY, fieldScore, fieldScore);
        return event(EventType.MATCH_SUSPENDED, MatchSide.AWAY, time, Participants.nobody(), detail);
    }

    private MatchEvent shootoutKick(MatchSide side, Player taker, Player goalkeeper, ShootoutKickOutcome outcome) {
        EventDetail detail = EventDetail.shootoutKick(outcome, 0, 0, 1);
        Participants participants = Participants.of(taker, side, goalkeeper, side.opposite());
        return shootoutEvent(EventType.SHOOTOUT_KICK, side, participants, detail);
    }

    private MatchEvent shootoutEvent(EventType type, MatchSide side, Participants participants,
            EventDetail detail) {
        MatchTime endOfExtraTime = new MatchTime(MatchPeriod.EXTRA_TIME_SECOND_HALF, MatchPeriod.EXTRA_TIME_SECONDS);
        return event(type, side, endOfExtraTime, participants, detail);
    }

    private MatchEvent matchEnd() {
        return event(EventType.MATCH_END, MatchSide.HOME, minute(90), Participants.nobody(), EventDetail.none());
    }

    private MatchEvent event(EventType type, MatchSide side, MatchTime time, Participants participants,
            EventDetail detail) {
        BallPosition ball = new BallPosition(side, ZoneRole.MIDFIELD);
        int order = events.size() + 1;
        return new MatchEvent(order, time, type, side, ZoneRole.MIDFIELD, ball, PlayPhase.BUILD_UP, participants, 0,
                detail);
    }

    private MatchTime minute(int minute) {
        if (minute <= MatchPeriod.MINUTES_PER_HALF) {
            return new MatchTime(MatchPeriod.FIRST_HALF, minute * MatchPeriod.SECONDS_PER_MINUTE);
        }
        int intoSecondHalf = minute - MatchPeriod.MINUTES_PER_HALF;
        return new MatchTime(MatchPeriod.SECOND_HALF, intoSecondHalf * MatchPeriod.SECONDS_PER_MINUTE);
    }

    private MatchTime extraTime(int minute) {
        int regulationMinutes = 2 * MatchPeriod.MINUTES_PER_HALF;
        int firstHalfEnd = regulationMinutes + MatchPeriod.EXTRA_TIME_MINUTES_PER_HALF;
        if (minute <= firstHalfEnd) {
            int intoHalf = minute - regulationMinutes;
            return new MatchTime(MatchPeriod.EXTRA_TIME_FIRST_HALF, intoHalf * MatchPeriod.SECONDS_PER_MINUTE);
        }
        int intoSecondHalf = minute - firstHalfEnd;
        return new MatchTime(MatchPeriod.EXTRA_TIME_SECOND_HALF, intoSecondHalf * MatchPeriod.SECONDS_PER_MINUTE);
    }
}

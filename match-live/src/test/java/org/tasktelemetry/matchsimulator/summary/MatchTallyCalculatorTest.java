package org.tasktelemetry.matchsimulator.summary;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.BallPosition;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.GoalContext;
import org.tasktelemetry.matchsimulator.engine.event.InjuryOrigin;
import org.tasktelemetry.matchsimulator.engine.event.InjurySeverity;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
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

class MatchTallyCalculatorTest {

    private static final Deployment DEPLOYMENT = new Deployment(4, 4, 2);
    private static final int FULL_TIME = 90;

    private final MatchTallyCalculator calculator = new MatchTallyCalculator();
    private final Team home = RatedTeams.team("Casa", "H");
    private final Team away = RatedTeams.team("Ospite", "A");
    private final List<MatchEvent> events = new ArrayList<>();

    @Test
    void aGoalIsCountedForItsScorerAndEveryStarterPlaysTheWholeMatch() {
        goal(MatchSide.HOME, homeForward(), 30);
        matchEnd(FULL_TIME);

        MatchTallies tallies = calculator.calculate(events, home, away);

        assertThat(tallies.home()).hasSize(Team.STARTERS_COUNT);
        assertThat(tallies.away()).hasSize(Team.STARTERS_COUNT);
        PlayerTally scorer = tallyOf(tallies.home(), homeForward());
        assertThat(scorer.goals()).isEqualTo(1);
        assertThat(scorer.minutes()).isEqualTo(FULL_TIME);
        assertThat(scorer.goalkeeperMinutes()).isZero();
        assertThat(tallyOf(tallies.home(), homeKeeper()).goals()).isZero();
        assertThat(tallyOf(tallies.away(), awayForward()).goals()).isZero();
    }

    @Test
    void theRowsFollowTheFormationOrderOfEachSide() {
        matchEnd(FULL_TIME);

        MatchTallies tallies = calculator.calculate(events, home, away);

        List<String> homeNames = namesOf(tallies.home());
        List<String> expectedNames = home.starters().stream()
                .map(Player::name)
                .toList();
        assertThat(homeNames).isEqualTo(expectedNames);
        assertThat(tallies.home()).allMatch(tally -> tally.teamName().equals("Casa"));
        assertThat(tallies.away()).allMatch(tally -> tally.teamName().equals("Ospite"));
    }

    @Test
    void aPenaltyScoredDuringThePlayCountsAsAGoal() {
        penaltyGoal(MatchSide.AWAY, awayForward(), 55);
        matchEnd(FULL_TIME);

        MatchTallies tallies = calculator.calculate(events, home, away);

        assertThat(tallyOf(tallies.away(), awayForward()).goals()).isEqualTo(1);
        assertThat(tallyOf(tallies.home(), homeKeeper()).goalsConceded()).isEqualTo(1);
    }

    @Test
    void theKicksOfThePenaltyShootoutCountNeitherAsGoalsNorAsMinutes() {
        goal(MatchSide.HOME, homeForward(), 10);
        goal(MatchSide.AWAY, awayForward(), 105);
        shootoutKickScored(homeForward(), awayKeeper());
        shootoutKickScored(awayForward(), homeKeeper());
        matchEnd(120);

        MatchTallies tallies = calculator.calculate(events, home, away);

        PlayerTally homeScorer = tallyOf(tallies.home(), homeForward());
        assertThat(homeScorer.goals()).isEqualTo(1);
        assertThat(homeScorer.minutes()).isEqualTo(120);
        assertThat(tallyOf(tallies.away(), awayKeeper()).goalsConceded()).isEqualTo(1);
        assertThat(tallyOf(tallies.home(), homeKeeper()).goalsConceded()).isEqualTo(1);
    }

    @Test
    void twoGoalsOfTheSamePlayerAreCountedAsTwo() {
        goal(MatchSide.HOME, homeForward(), 20);
        goal(MatchSide.HOME, homeForward(), 70);
        matchEnd(FULL_TIME);

        MatchTallies tallies = calculator.calculate(events, home, away);

        assertThat(tallyOf(tallies.home(), homeForward()).goals()).isEqualTo(2);
        assertThat(tallyOf(tallies.away(), awayKeeper()).goalsConceded()).isEqualTo(2);
    }

    @Test
    void aSubstituteWhoScoresAfterFewMinutesKeepsHisGoalAndHisShortPresence() {
        Player substitute = homeBenchForward();
        substitute(MatchSide.HOME, homeForward(), substitute, 80, Role.FORWARD);
        goal(MatchSide.HOME, substitute, 85);
        matchEnd(FULL_TIME);

        MatchTallies tallies = calculator.calculate(events, home, away);

        PlayerTally scorer = tallyOf(tallies.home(), substitute);
        assertThat(scorer.minutes()).isEqualTo(10);
        assertThat(scorer.goals()).isEqualTo(1);
        assertThat(tallyOf(tallies.home(), homeForward()).minutes()).isEqualTo(80);
    }

    @Test
    void aSubstituteWhoEntersAtTheLastMinuteHasARowWithZeroMinutes() {
        Player substitute = homeBenchForward();
        substitute(MatchSide.HOME, homeForward(), substitute, FULL_TIME, Role.FORWARD);
        matchEnd(FULL_TIME);

        MatchTallies tallies = calculator.calculate(events, home, away);

        assertThat(tallies.home()).hasSize(Team.STARTERS_COUNT + 1);
        assertThat(tallyOf(tallies.home(), substitute).minutes()).isZero();
    }

    @Test
    void aPlayerWhoNeverEnteredThePitchHasNoRow() {
        matchEnd(FULL_TIME);

        MatchTallies tallies = calculator.calculate(events, home, away);

        List<String> homeNames = namesOf(tallies.home());
        assertThat(homeNames).doesNotContain(homeBenchForward().name(), homeBenchKeeper().name());
    }

    @Test
    void theStartingGoalkeeperConcedesTheGoalsOfTheOpponentForTheWholeMatch() {
        goal(MatchSide.AWAY, awayForward(), 20);
        goal(MatchSide.AWAY, awayForward(), 70);
        matchEnd(FULL_TIME);

        MatchTallies tallies = calculator.calculate(events, home, away);

        PlayerTally keeper = tallyOf(tallies.home(), homeKeeper());
        assertThat(keeper.goalkeeperMinutes()).isEqualTo(FULL_TIME);
        assertThat(keeper.goalsConceded()).isEqualTo(2);
        assertThat(tallyOf(tallies.home(), homeDefender()).goalsConceded()).isZero();
        assertThat(tallyOf(tallies.away(), awayKeeper()).goalsConceded()).isZero();
    }

    @Test
    void aSubstitutedGoalkeeperAndHisReplacementShareTheGoalsAndTheMinutesInGoal() {
        Player reserve = homeBenchKeeper();
        goal(MatchSide.AWAY, awayForward(), 10);
        substitute(MatchSide.HOME, homeKeeper(), reserve, 50, Role.GOALKEEPER);
        goal(MatchSide.AWAY, awayForward(), 70);
        matchEnd(FULL_TIME);

        MatchTallies tallies = calculator.calculate(events, home, away);

        PlayerTally starter = tallyOf(tallies.home(), homeKeeper());
        PlayerTally replacement = tallyOf(tallies.home(), reserve);
        assertThat(starter.minutes()).isEqualTo(50);
        assertThat(starter.goalkeeperMinutes()).isEqualTo(50);
        assertThat(starter.goalsConceded()).isEqualTo(1);
        assertThat(replacement.minutes()).isEqualTo(40);
        assertThat(replacement.goalkeeperMinutes()).isEqualTo(40);
        assertThat(replacement.goalsConceded()).isEqualTo(1);
    }

    @Test
    void aGoalAtTheMinuteOfTheChangeGoesToWhoIsInGoalAccordingToTheOrderOfTheEvents() {
        Player reserve = homeBenchKeeper();
        goal(MatchSide.AWAY, awayForward(), 50);
        substitute(MatchSide.HOME, homeKeeper(), reserve, 50, Role.GOALKEEPER);
        goal(MatchSide.AWAY, awayForward(), 50);
        matchEnd(FULL_TIME);

        MatchTallies tallies = calculator.calculate(events, home, away);

        assertThat(tallyOf(tallies.home(), homeKeeper()).goalsConceded()).isEqualTo(1);
        assertThat(tallyOf(tallies.home(), reserve).goalsConceded()).isEqualTo(1);
    }

    @Test
    void aDismissedGoalkeeperIsReplacedByTheReserveWhoTakesTheGoalOfTheRestOfTheMatch() {
        Player reserve = homeBenchKeeper();
        sendOff(MatchSide.HOME, homeKeeper(), 30);
        substitute(MatchSide.HOME, homeSecondForward(), reserve, 30, Role.GOALKEEPER);
        goal(MatchSide.AWAY, awayForward(), 60);
        matchEnd(FULL_TIME);

        MatchTallies tallies = calculator.calculate(events, home, away);

        PlayerTally dismissed = tallyOf(tallies.home(), homeKeeper());
        PlayerTally replacement = tallyOf(tallies.home(), reserve);
        PlayerTally sacrificed = tallyOf(tallies.home(), homeSecondForward());
        assertThat(dismissed.minutes()).isEqualTo(30);
        assertThat(dismissed.goalkeeperMinutes()).isEqualTo(30);
        assertThat(dismissed.goalsConceded()).isZero();
        assertThat(replacement.goalkeeperMinutes()).isEqualTo(60);
        assertThat(replacement.goalsConceded()).isEqualTo(1);
        assertThat(sacrificed.minutes()).isEqualTo(30);
        assertThat(sacrificed.goalkeeperMinutes()).isZero();
    }

    @Test
    void aDismissedGoalkeeperWithoutReserveIsReplacedByAFieldPlayerWhoHasGoalMinutesOnlyFromThatMoment() {
        Player makeshift = homeDefender();
        goal(MatchSide.AWAY, awayForward(), 20);
        sendOff(MatchSide.HOME, homeKeeper(), 30);
        move(MatchSide.HOME, makeshift, Role.GOALKEEPER, 30);
        goal(MatchSide.AWAY, awayForward(), 60);
        matchEnd(FULL_TIME);

        MatchTallies tallies = calculator.calculate(events, home, away);

        PlayerTally dismissed = tallyOf(tallies.home(), homeKeeper());
        PlayerTally replacement = tallyOf(tallies.home(), makeshift);
        assertThat(dismissed.goalsConceded()).isEqualTo(1);
        assertThat(dismissed.goalkeeperMinutes()).isEqualTo(30);
        assertThat(replacement.minutes()).isEqualTo(FULL_TIME);
        assertThat(replacement.goalkeeperMinutes()).isEqualTo(60);
        assertThat(replacement.goalsConceded()).isEqualTo(1);
    }

    @Test
    void anInjuredGoalkeeperStopsConcedingAndHisReplacementStartsFromTheChange() {
        Player reserve = homeBenchKeeper();
        injury(MatchSide.HOME, homeKeeper(), 40);
        substitute(MatchSide.HOME, homeSecondForward(), reserve, 40, Role.GOALKEEPER);
        goal(MatchSide.AWAY, awayForward(), 41);
        matchEnd(FULL_TIME);

        MatchTallies tallies = calculator.calculate(events, home, away);

        assertThat(tallyOf(tallies.home(), homeKeeper()).goalkeeperMinutes()).isEqualTo(40);
        assertThat(tallyOf(tallies.home(), homeKeeper()).goalsConceded()).isZero();
        assertThat(tallyOf(tallies.home(), reserve).goalsConceded()).isEqualTo(1);
    }

    @Test
    void aStarterWhoPlaysInGoalOutOfRoleIsTheGoalkeeperFromKickOff() {
        Player naturalKeeper = homeKeeper();
        Player inGoal = homeDefender();
        Team shuffled = homeWithDefenderInGoal(naturalKeeper, inGoal);
        goal(MatchSide.AWAY, awayForward(), 25);
        matchEnd(FULL_TIME);

        MatchTallies tallies = calculator.calculate(events, shuffled, away);

        PlayerTally keeper = tallyOf(tallies.home(), inGoal);
        assertThat(keeper.goalkeeperMinutes()).isEqualTo(FULL_TIME);
        assertThat(keeper.goalsConceded()).isEqualTo(1);
        PlayerTally outOfGoal = tallyOf(tallies.home(), naturalKeeper);
        assertThat(outOfGoal.goalkeeperMinutes()).isZero();
        assertThat(outOfGoal.goalsConceded()).isZero();
    }

    @Test
    void aReserveGoalkeeperWhoEntersAtTheLastEventMinuteConcedesWithZeroGoalkeeperMinutes() {
        Player reserve = homeBenchKeeper();
        substitute(MatchSide.HOME, homeKeeper(), reserve, FULL_TIME, Role.GOALKEEPER);
        goal(MatchSide.AWAY, awayForward(), FULL_TIME);
        matchEnd(FULL_TIME);

        MatchTallies tallies = calculator.calculate(events, home, away);

        PlayerTally replacement = tallyOf(tallies.home(), reserve);
        assertThat(replacement.goalkeeperMinutes()).isZero();
        assertThat(replacement.goalsConceded()).isEqualTo(1);
        assertThat(tallyOf(tallies.home(), homeKeeper()).goalsConceded()).isZero();
    }

    @Test
    void aSuspendedMatchCountsTheGoalsOfThePitchUntilTheSuspension() {
        goal(MatchSide.HOME, homeForward(), 20);
        goal(MatchSide.AWAY, awayForward(), 40);
        suspension(60);

        MatchTallies tallies = calculator.calculate(events, home, away);

        PlayerTally scorer = tallyOf(tallies.home(), homeForward());
        assertThat(scorer.goals()).isEqualTo(1);
        assertThat(scorer.minutes()).isEqualTo(60);
        assertThat(tallyOf(tallies.home(), homeKeeper()).goalsConceded()).isEqualTo(1);
        assertThat(tallyOf(tallies.away(), awayKeeper()).goalsConceded()).isEqualTo(1);
    }

    @Test
    void theGoalsConcededByASideAlwaysEqualTheGoalsOfTheOpponentWhateverTheChangeOfGoalkeeper() {
        int[] changeMinutes = {1, 10, 45, 50, 89, FULL_TIME};
        for (int changeMinute : changeMinutes) {
            events.clear();
            playMatchWithGoalkeeperChangedAt(changeMinute);

            MatchTallies tallies = calculator.calculate(events, home, away);

            assertThat(conceded(tallies.home())).isEqualTo(goalsOf(tallies.away()));
            assertThat(conceded(tallies.away())).isEqualTo(goalsOf(tallies.home()));
            assertThat(goalsOf(tallies.home())).isEqualTo(3);
            assertThat(goalsOf(tallies.away())).isEqualTo(2);
        }
    }

    private void playMatchWithGoalkeeperChangedAt(int changeMinute) {
        goal(MatchSide.HOME, homeForward(), 10);
        goal(MatchSide.AWAY, awayForward(), 45);
        goal(MatchSide.HOME, homeSecondForward(), 50);
        goal(MatchSide.AWAY, awayForward(), 70);
        goal(MatchSide.HOME, homeForward(), 89);
        substitute(MatchSide.HOME, homeKeeper(), homeBenchKeeper(), changeMinute, Role.GOALKEEPER);
        matchEnd(FULL_TIME);
        events.sort(Comparator.comparingInt(this::minuteOf));
    }

    private int minuteOf(MatchEvent event) {
        return event.time().minute();
    }

    private List<String> namesOf(List<PlayerTally> tallies) {
        return tallies.stream()
                .map(PlayerTally::playerName)
                .toList();
    }

    private int conceded(List<PlayerTally> tallies) {
        return tallies.stream()
                .mapToInt(PlayerTally::goalsConceded)
                .sum();
    }

    private int goalsOf(List<PlayerTally> tallies) {
        return tallies.stream()
                .mapToInt(PlayerTally::goals)
                .sum();
    }

    private PlayerTally tallyOf(List<PlayerTally> tallies, Player player) {
        return tallies.stream()
                .filter(tally -> tally.playerName().equals(player.name()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no tally for " + player.name()));
    }

    private Team homeWithDefenderInGoal(Player keeper, Player defender) {
        Map<Player, Role> sectors = Map.of(keeper, Role.DEFENDER, defender, Role.GOALKEEPER);
        return new Team("Casa", home.style(), home.starters(), home.bench(), sectors);
    }

    private Player homeKeeper() {
        return home.starters().get(RatedTeams.GOALKEEPER);
    }

    private Player homeDefender() {
        return home.starters().get(RatedTeams.FIRST_DEFENDER);
    }

    private Player homeForward() {
        return home.starters().get(RatedTeams.FIRST_FORWARD);
    }

    private Player homeSecondForward() {
        return home.starters().get(RatedTeams.SECOND_FORWARD);
    }

    private Player homeBenchKeeper() {
        return home.bench().get(RatedTeams.BENCH_GOALKEEPER);
    }

    private Player homeBenchForward() {
        return home.bench().get(RatedTeams.BENCH_FORWARD);
    }

    private Player awayKeeper() {
        return away.starters().get(RatedTeams.GOALKEEPER);
    }

    private Player awayForward() {
        return away.starters().get(RatedTeams.FIRST_FORWARD);
    }

    private void goal(MatchSide side, Player scorer, int minute) {
        ShotProfile profile = ShotProfile.ofShot(0.2, ShotKind.FOOT, ShotQuality.HALF_CHANCE);
        EventDetail detail = EventDetail.goal(profile, GoalContext.TAKES_THE_LEAD);
        add(EventType.GOAL, side, minute, Participants.of(scorer, side), detail);
    }

    private void penaltyGoal(MatchSide side, Player scorer, int minute) {
        ShotProfile profile = ShotProfile.ofPenalty(0.76, ShotQuality.HALF_CHANCE);
        EventDetail detail = EventDetail.goal(profile, GoalContext.TAKES_THE_LEAD);
        add(EventType.GOAL, side, minute, Participants.of(scorer, side), detail);
    }

    private void substitute(MatchSide side, Player leaving, Player entering, int minute, Role sector) {
        EventDetail detail = EventDetail.lineupChange(sector, ChangeReason.MANAGER_DECISION, DEPLOYMENT, DEPLOYMENT);
        Participants participants = Participants.of(leaving, side, entering, side);
        add(EventType.SUBSTITUTION, side, minute, participants, detail);
    }

    private void move(MatchSide side, Player player, Role sector, int minute) {
        EventDetail detail = EventDetail.lineupChange(sector, ChangeReason.MAKESHIFT_GOALKEEPER, DEPLOYMENT,
                DEPLOYMENT);
        add(EventType.PLAYER_MOVED, side, minute, Participants.of(player, side), detail);
    }

    private void sendOff(MatchSide side, Player player, int minute) {
        EventDetail detail = EventDetail.playerRemoved(DEPLOYMENT);
        add(EventType.RED_CARD, side, minute, Participants.of(player, side), detail);
    }

    private void injury(MatchSide side, Player player, int minute) {
        EventDetail detail = EventDetail.injury(InjurySeverity.LIGHT, InjuryOrigin.CHANCE, DEPLOYMENT);
        add(EventType.INJURY, side, minute, Participants.of(player, side), detail);
    }

    private void shootoutKickScored(Player taker, Player goalkeeper) {
        MatchSide takerSide = sideOf(taker);
        MatchSide goalkeeperSide = takerSide.opposite();
        EventDetail detail = EventDetail.shootoutKick(ShootoutKickOutcome.SCORED, 1, 0, 1);
        Participants participants = Participants.of(taker, takerSide, goalkeeper, goalkeeperSide);
        add(EventType.SHOOTOUT_KICK, takerSide, 120, participants, detail);
    }

    private void suspension(int minute) {
        Score score = new Score(1, 1);
        EventDetail detail = EventDetail.suspension(MatchSide.AWAY, score, score);
        add(EventType.MATCH_SUSPENDED, MatchSide.AWAY, minute, Participants.nobody(), detail);
    }

    private void matchEnd(int minute) {
        add(EventType.MATCH_END, MatchSide.HOME, minute, Participants.nobody(), EventDetail.none());
    }

    private MatchSide sideOf(Player player) {
        return home.starters().contains(player) ? MatchSide.HOME : MatchSide.AWAY;
    }

    private void add(EventType type, MatchSide side, int minute, Participants participants, EventDetail detail) {
        BallPosition ball = new BallPosition(side, ZoneRole.MIDFIELD);
        int order = events.size() + 1;
        MatchTime time = timeOf(minute);
        events.add(new MatchEvent(order, time, type, side, ZoneRole.MIDFIELD, ball, PlayPhase.BUILD_UP, participants,
                0, detail));
    }

    private MatchTime timeOf(int minute) {
        int secondsPerMinute = MatchPeriod.SECONDS_PER_MINUTE;
        if (minute <= MatchPeriod.MINUTES_PER_HALF) {
            return new MatchTime(MatchPeriod.FIRST_HALF, minute * secondsPerMinute);
        }
        if (minute <= 2 * MatchPeriod.MINUTES_PER_HALF) {
            int intoSecondHalf = minute - MatchPeriod.MINUTES_PER_HALF;
            return new MatchTime(MatchPeriod.SECOND_HALF, intoSecondHalf * secondsPerMinute);
        }
        int regulation = 2 * MatchPeriod.MINUTES_PER_HALF;
        int intoExtraTime = minute - regulation;
        return new MatchTime(MatchPeriod.EXTRA_TIME_FIRST_HALF, intoExtraTime * secondsPerMinute);
    }
}

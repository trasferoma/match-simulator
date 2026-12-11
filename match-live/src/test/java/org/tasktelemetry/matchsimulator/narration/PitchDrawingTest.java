package org.tasktelemetry.matchsimulator.narration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.OPENING_SETUPS;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.TEAM_NAMES;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.BallPosition;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.knockout.ShootoutKickOutcome;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.message.UserMessages;

class PitchDrawingTest {

    private static final Score GOALLESS = Score.goalless();

    private final PitchDrawing drawing = new PitchDrawing(UserMessages.italian());

    @ParameterizedTest
    @CsvSource({
            "OWN_BOX, |>____|",
            "DEFENCE, |_>___|",
            "MIDFIELD, |__>__|",
            "ATTACKING_THIRD, |___>_|",
            "OPPONENT_BOX, |____>|"})
    void theHomeSideInPossessionIsDrawnWithAnArrowTowardsTheRightFromItsOwnBoxToTheOpponentBox(
            ZoneRole zoneRole, String field) {
        MatchEvent pass = eventWithBall(EventType.PASS_COMPLETED, MatchSide.HOME, MatchSide.HOME, zoneRole);

        String line = drawing.draw(pass, TEAM_NAMES, GOALLESS, OPENING_SETUPS);

        assertThat(line).isEqualTo("    Aquile 4-4-2 equ. " + field + " 4-4-2 equ. Lupi (0 - 0)");
    }

    @ParameterizedTest
    @CsvSource({
            "OWN_BOX, |____<|",
            "DEFENCE, |___<_|",
            "MIDFIELD, |__<__|",
            "ATTACKING_THIRD, |_<___|",
            "OPPONENT_BOX, |<____|"})
    void theAwaySideInPossessionIsDrawnWithAnArrowTowardsTheLeftFromItsOwnBoxToTheOpponentBox(
            ZoneRole zoneRole, String field) {
        MatchEvent pass = eventWithBall(EventType.PASS_COMPLETED, MatchSide.AWAY, MatchSide.AWAY, zoneRole);

        String line = drawing.draw(pass, TEAM_NAMES, GOALLESS, OPENING_SETUPS);

        assertThat(line).isEqualTo("    Aquile 4-4-2 equ. " + field + " 4-4-2 equ. Lupi (0 - 0)");
    }

    @Test
    void theArrowFollowsTheSideWithTheBallAfterTheEventNotTheSideThatActed() {
        MatchEvent interception = eventWithBall(EventType.INTERCEPTION, MatchSide.HOME, MatchSide.AWAY,
                ZoneRole.DEFENCE);

        String line = drawing.draw(interception, TEAM_NAMES, GOALLESS, OPENING_SETUPS);

        assertThat(line).isEqualTo("    Aquile 4-4-2 equ. |___<_| 4-4-2 equ. Lupi (0 - 0)");
    }

    @ParameterizedTest
    @CsvSource({
            "INJURY, HOME, OPPONENT_BOX, |____O|",
            "INJURY, AWAY, ATTACKING_THIRD, |_O___|"})
    void aStoppedPlayEventDrawsABallLetterInTheZoneOfTheEvent(EventType type, MatchSide possession,
            ZoneRole zoneRole, String field) {
        MatchEvent stopped = eventWithBall(type, possession, possession, zoneRole);

        String line = drawing.draw(stopped, TEAM_NAMES, GOALLESS, OPENING_SETUPS);

        assertThat(line).isEqualTo("    Aquile 4-4-2 equ. " + field + " 4-4-2 equ. Lupi (0 - 0)");
    }

    @ParameterizedTest
    @CsvSource({
            "FOUL, HOME, OWN_BOX, |>____|",
            "YELLOW_CARD, HOME, ATTACKING_THIRD, |___>_|",
            "SECOND_YELLOW_CARD, AWAY, OWN_BOX, |____<|",
            "RED_CARD, AWAY, DEFENCE, |___<_|"})
    void aFoulAndItsCardsDrawTheArrowOfTheTeamThatSufferedTheFoulInTheZoneOfTheFoul(EventType type,
            MatchSide fouledSide, ZoneRole zoneRole, String field) {
        MatchSide foulingSide = fouledSide.opposite();
        MatchEvent foul = eventWithBall(type, foulingSide, fouledSide, zoneRole);

        String line = drawing.draw(foul, TEAM_NAMES, GOALLESS, OPENING_SETUPS);

        assertThat(line).isEqualTo("    Aquile 4-4-2 equ. " + field + " 4-4-2 equ. Lupi (0 - 0)");
    }

    @ParameterizedTest
    @CsvSource({
            "HOME, |___<_|",
            "AWAY, |_>___|"})
    void anOffsideDrawsTheArrowOfTheDefendingTeamThatTakesTheFreeKick(MatchSide offsideSide, String field) {
        MatchSide defendingSide = offsideSide.opposite();
        MatchEvent offside = eventWithBall(EventType.OFFSIDE, offsideSide, defendingSide, ZoneRole.DEFENCE);

        String line = drawing.draw(offside, TEAM_NAMES, GOALLESS, OPENING_SETUPS);

        assertThat(line).isEqualTo("    Aquile 4-4-2 equ. " + field + " 4-4-2 equ. Lupi (0 - 0)");
    }

    @ParameterizedTest
    @CsvSource({
            "STOPPAGE_ANNOUNCED, HOME, |____O|",
            "FIRST_HALF_END, AWAY, |O____|",
            "MATCH_END, HOME, |____O|",
            "MATCH_SUSPENDED, AWAY, |O____|",
            "SUBSTITUTION, HOME, |____O|"})
    void anEventNotAboutTheActionDrawsABallLetterWhereTheBallIs(EventType type, MatchSide possession,
            String field) {
        MatchEvent event = eventWithBall(type, possession, possession, ZoneRole.OPPONENT_BOX);

        String line = drawing.draw(event, TEAM_NAMES, GOALLESS, OPENING_SETUPS);

        assertThat(line).isEqualTo("    Aquile 4-4-2 equ. " + field + " 4-4-2 equ. Lupi (0 - 0)");
    }

    @Test
    void aKickOffIsDrawnWithTheArrowOfTheSideThatKicksOff() {
        MatchEvent homeKickOff = eventWithBall(EventType.KICK_OFF, MatchSide.HOME, MatchSide.HOME, ZoneRole.MIDFIELD);
        MatchEvent awayKickOff = eventWithBall(EventType.SECOND_HALF_START, MatchSide.AWAY, MatchSide.AWAY,
                ZoneRole.MIDFIELD);

        assertThat(drawing.draw(homeKickOff, TEAM_NAMES, GOALLESS, OPENING_SETUPS)).isEqualTo("    Aquile 4-4-2 equ. |__>__| 4-4-2 equ. Lupi (0 - 0)");
        assertThat(drawing.draw(awayKickOff, TEAM_NAMES, GOALLESS, OPENING_SETUPS)).isEqualTo("    Aquile 4-4-2 equ. |__<__| 4-4-2 equ. Lupi (0 - 0)");
    }

    @Test
    void aGoalByTheHomeSideHasTheBallInTheAwayBoxAndAGoalByTheAwaySideInTheHomeBox() {
        MatchEvent homeGoal = eventWithBall(EventType.GOAL, MatchSide.HOME, MatchSide.HOME, ZoneRole.OPPONENT_BOX);
        MatchEvent awayGoal = eventWithBall(EventType.GOAL, MatchSide.AWAY, MatchSide.AWAY, ZoneRole.OPPONENT_BOX);

        assertThat(drawing.draw(homeGoal, TEAM_NAMES, GOALLESS, OPENING_SETUPS)).isEqualTo("    Aquile 4-4-2 equ. |____>| 4-4-2 equ. Lupi (0 - 0)");
        assertThat(drawing.draw(awayGoal, TEAM_NAMES, GOALLESS, OPENING_SETUPS)).isEqualTo("    Aquile 4-4-2 equ. |<____| 4-4-2 equ. Lupi (0 - 0)");
    }

    @Test
    void theFieldIsDrawnWithTheNamesOfTheTeamsOnTheirSides() {
        TeamNames names = new TeamNames("Lilliput Dragons", "Real Rivoli", "Rossi", "Verdi");
        MatchEvent pass = eventWithBall(EventType.PASS_COMPLETED, MatchSide.HOME, MatchSide.HOME,
                ZoneRole.ATTACKING_THIRD);

        assertThat(drawing.draw(pass, names, GOALLESS, OPENING_SETUPS)).isEqualTo("    Lilliput Dragons 4-4-2 equ. |___>_| 4-4-2 equ. Real Rivoli (0 - 0)");
    }

    @Test
    void theFormationAndTheAbbreviatedStyleInForceAreDrawnNextToEachTeamName() {
        MatchSetups setups = new MatchSetups(
                new TeamSetup(new Deployment(4, 4, 2), PlayStyle.ATTACKING),
                new TeamSetup(new Deployment(3, 5, 2), PlayStyle.COUNTER_ATTACK));
        MatchEvent pass = eventWithBall(EventType.PASS_COMPLETED, MatchSide.HOME, MatchSide.HOME, ZoneRole.MIDFIELD);

        String line = drawing.draw(pass, TEAM_NAMES, GOALLESS, setups);

        assertThat(line).isEqualTo("    Aquile 4-4-2 off. |__>__| 3-5-2 contr. Lupi (0 - 0)");
    }

    @Test
    void theScoreIsDrawnAfterTheAwayTeamNameWithTheHomeGoalsFirst() {
        MatchEvent pass = eventWithBall(EventType.PASS_COMPLETED, MatchSide.HOME, MatchSide.HOME, ZoneRole.MIDFIELD);

        String line = drawing.draw(pass, TEAM_NAMES, new Score(3, 1), OPENING_SETUPS);

        assertThat(line).isEqualTo("    Aquile 4-4-2 equ. |__>__| 4-4-2 equ. Lupi (3 - 1)");
    }

    @ParameterizedTest
    @CsvSource({
            "OWN_BOX, HOME, 0, MOVING_RIGHT",
            "OPPONENT_BOX, HOME, 4, MOVING_RIGHT",
            "OWN_BOX, AWAY, 4, MOVING_LEFT",
            "MIDFIELD, AWAY, 2, MOVING_LEFT",
            "OPPONENT_BOX, AWAY, 0, MOVING_LEFT"})
    void theViewHoldsTheColumnAndTheDirectionOfTheBallInPlay(ZoneRole zoneRole, MatchSide possession, int column,
            BallMark ball) {
        MatchEvent pass = eventWithBall(EventType.PASS_COMPLETED, possession, possession, zoneRole);

        PitchView view = drawing.view(pass, GOALLESS, OPENING_SETUPS);

        assertThat(view.column()).isEqualTo(column);
        assertThat(view.ball()).isEqualTo(ball);
        assertThat(view.score()).isEqualTo(GOALLESS);
        assertThat(view.setups()).isEqualTo(OPENING_SETUPS);
        assertThat(view.time()).isEqualTo(pass.time());
    }

    @Test
    void theViewOfAStoppedPlayEventHoldsAStoppedBallInTheColumnOfTheEvent() {
        MatchEvent injury = eventWithBall(EventType.INJURY, MatchSide.AWAY, MatchSide.AWAY,
                ZoneRole.ATTACKING_THIRD);

        PitchView view = drawing.view(injury, GOALLESS, OPENING_SETUPS);

        assertThat(view.column()).isEqualTo(1);
        assertThat(view.ball()).isEqualTo(BallMark.STOPPED);
    }

    @Test
    void theLineIsDrawnFromTheViewOfTheEventWithTheSameResult() {
        MatchEvent pass = eventWithBall(EventType.PASS_COMPLETED, MatchSide.AWAY, MatchSide.AWAY,
                ZoneRole.DEFENCE);
        Score score = new Score(2, 1);

        PitchView view = drawing.view(pass, score, OPENING_SETUPS);

        assertThat(drawing.draw(view, TEAM_NAMES)).isEqualTo(drawing.draw(pass, TEAM_NAMES, score, OPENING_SETUPS));
    }

    @Test
    void theViewOfAShootoutKickCarriesTheShootoutScoreAfterThatKickBesideTheScoreOfThePlayedTime() {
        EventDetail detail = EventDetail.shootoutKick(ShootoutKickOutcome.SCORED, 3, 2, 5);
        MatchEvent kick = eventWithDetail(EventType.SHOOTOUT_KICK, detail);
        Score playedTime = new Score(1, 1);

        PitchView view = drawing.view(kick, playedTime, OPENING_SETUPS);

        assertThat(view.score()).isEqualTo(playedTime);
        assertThat(view.inShootout()).isTrue();
        assertThat(view.shootoutScore()).isEqualTo(new Score(3, 2));
    }

    @Test
    void theViewOfTheStartOfTheShootoutCarriesAGoallessShootoutScore() {
        MatchEvent start = eventWithDetail(EventType.SHOOTOUT_START, EventDetail.none());

        PitchView view = drawing.view(start, new Score(1, 1), OPENING_SETUPS);

        assertThat(view.inShootout()).isTrue();
        assertThat(view.shootoutScore()).isEqualTo(GOALLESS);
    }

    @Test
    void theViewOfAnOrdinaryEventCarriesNoShootout() {
        MatchEvent pass = eventWithBall(EventType.PASS_COMPLETED, MatchSide.HOME, MatchSide.HOME, ZoneRole.MIDFIELD);

        PitchView view = drawing.view(pass, GOALLESS, OPENING_SETUPS);

        assertThat(view.inShootout()).isFalse();
    }

    @Test
    void theLineOfAShootoutKickStillShowsOnlyThePlayedTimeScore() {
        EventDetail detail = EventDetail.shootoutKick(ShootoutKickOutcome.SCORED, 3, 2, 5);
        MatchEvent kick = eventWithDetail(EventType.SHOOTOUT_KICK, detail);

        String line = drawing.draw(kick, TEAM_NAMES, new Score(1, 1), OPENING_SETUPS);

        assertThat(line).endsWith("(1 - 1)");
    }

    @Test
    void theViewOfTheEndOfTheMatchAfterTheShootoutKeepsTheFinalShootoutScore() {
        NarrationEvents fixture = new NarrationEvents();
        EventDetail detail = EventDetail.shootoutKick(ShootoutKickOutcome.SCORED, 3, 2, 5);
        fixture.add(EventType.SHOOTOUT_KICK, MatchSide.HOME, ZoneRole.MIDFIELD, Participants.nobody(), detail);
        MatchEvent end = fixture.add(EventType.MATCH_END, MatchSide.HOME, ZoneRole.MIDFIELD, Participants.nobody(),
                EventDetail.none());
        NarrationContext context = new NarrationContext(fixture.list(), TEAM_NAMES, OPENING_SETUPS);

        PitchView view = drawing.view(end, end, context);

        assertThat(view.inShootout()).isTrue();
        assertThat(view.shootoutScore()).isEqualTo(new Score(3, 2));
    }

    @Test
    void theViewOfTheEndOfAMatchWithoutShootoutCarriesNoShootout() {
        NarrationEvents fixture = new NarrationEvents();
        fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, ZoneRole.MIDFIELD, Participants.nobody(),
                EventDetail.none());
        MatchEvent end = fixture.add(EventType.MATCH_END, MatchSide.HOME, ZoneRole.MIDFIELD, Participants.nobody(),
                EventDetail.none());
        NarrationContext context = new NarrationContext(fixture.list(), TEAM_NAMES, OPENING_SETUPS);

        PitchView view = drawing.view(end, end, context);

        assertThat(view.inShootout()).isFalse();
    }

    private MatchEvent eventWithDetail(EventType type, EventDetail detail) {
        BallPosition ball = new BallPosition(MatchSide.HOME, ZoneRole.MIDFIELD);
        MatchTime time = new MatchTime(MatchPeriod.FIRST_HALF, 600);
        return new MatchEvent(1, time, type, MatchSide.HOME, ZoneRole.MIDFIELD, ball, PlayPhase.BUILD_UP,
                Participants.nobody(), 0, detail);
    }

    private MatchEvent eventWithBall(EventType type, MatchSide side, MatchSide possession, ZoneRole zoneRole) {
        BallPosition ball = new BallPosition(possession, zoneRole);
        MatchTime time = new MatchTime(MatchPeriod.FIRST_HALF, 600);
        return new MatchEvent(1, time, type, side, zoneRole, ball, PlayPhase.BUILD_UP, Participants.nobody(), 0,
                EventDetail.none());
    }
}

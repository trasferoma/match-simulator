package org.tasktelemetry.matchsimulator.narration.field;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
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
import org.tasktelemetry.matchsimulator.engine.event.ShotKind;
import org.tasktelemetry.matchsimulator.engine.event.ShotProfile;
import org.tasktelemetry.matchsimulator.engine.event.ShotQuality;
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.narration.NarrationEvents;

class FieldChoreographerTest {

    private static final int GOALKEEPER = 0;
    private static final int FIRST_DEFENDER = 1;
    private static final int LAST_DEFENDER = 4;
    private static final int FIRST_MIDFIELDER = 5;
    private static final int SECOND_MIDFIELDER = 6;
    private static final int LAST_MIDFIELDER = 8;
    private static final int FIRST_FORWARD = 9;
    private static final int SECOND_FORWARD = 10;
    private static final double TOLERANCE = 1e-9;
    private static final PitchPoint FREE_KICK_SPOT = new PitchPoint(0.3, 0.8);
    private static final double SMALL_AREA_LINE = 5.5 / 105.0;
    private static final double PENALTY_AREA_LINE = 16.5 / 105.0;
    private static final Deployment DEPLOYMENT = new Deployment(4, 4, 2);
    private static final Team HOME = buildTeam("H");
    private static final Team AWAY = buildTeam("A");
    private static final ChoreographyConfig CONFIG = ChoreographyConfig.defaults();

    private final FieldChoreographer choreographer = new FieldChoreographer(CONFIG);

    @Test
    void anEmptyListGivesOnlyTheStartingScene() {
        List<PitchScene> scenes = choreographer.scenesOf(HOME, AWAY, List.of());

        assertThat(scenes).hasSize(1);
    }

    @Test
    void thereIsOneSceneBeforeTheFirstEventAndOneAfterEachEvent() {
        MatchEvent kickOff = event(1, EventType.KICK_OFF, MatchSide.HOME, ZoneRole.MIDFIELD, Participants.nobody());
        MatchEvent pass = pass(2, MatchSide.HOME, ZoneRole.MIDFIELD, FIRST_MIDFIELDER, FIRST_FORWARD);
        MatchEvent booking = event(3, EventType.YELLOW_CARD, MatchSide.HOME, ZoneRole.MIDFIELD,
                Participants.of(player(MatchSide.AWAY, FIRST_DEFENDER), MatchSide.AWAY));

        List<PitchScene> scenes = scenesOf(kickOff, pass, booking);

        assertThat(scenes).hasSize(4);
    }

    @Test
    void theStartingSceneHasElevenPlayersPerSideAndNobodyHasTheBall() {
        PitchScene start = scenesOf().get(0);

        assertThat(start.players()).hasSize(22);
        assertThat(playersOf(start, MatchSide.HOME)).hasSize(11);
        assertThat(playersOf(start, MatchSide.AWAY)).hasSize(11);
        assertThat(start.holder()).isEmpty();
        assertThat(start.ball()).isEqualTo(new PitchPoint(0.5, 0.5));
    }

    @Test
    void theScenePlayersComeHomeFirstAndByReparto() {
        PitchScene start = scenesOf().get(0);

        assertThat(start.players().get(0).player()).isEqualTo(fieldPlayer(MatchSide.HOME, GOALKEEPER));
        assertThat(start.players().get(1).player()).isEqualTo(fieldPlayer(MatchSide.HOME, FIRST_DEFENDER));
        assertThat(start.players().get(10).player()).isEqualTo(fieldPlayer(MatchSide.HOME, SECOND_FORWARD));
        assertThat(start.players().get(11).player()).isEqualTo(fieldPlayer(MatchSide.AWAY, GOALKEEPER));
    }

    @Test
    void homeAttacksUpwardsAndAwayDownwards() {
        PitchScene start = scenesOf().get(0);

        PitchPoint homeKeeper = positionOf(start, fieldPlayer(MatchSide.HOME, GOALKEEPER));
        PitchPoint homeForward = positionOf(start, fieldPlayer(MatchSide.HOME, FIRST_FORWARD));
        PitchPoint awayKeeper = positionOf(start, fieldPlayer(MatchSide.AWAY, GOALKEEPER));
        PitchPoint awayForward = positionOf(start, fieldPlayer(MatchSide.AWAY, FIRST_FORWARD));
        assertThat(homeKeeper.y()).isLessThan(homeForward.y());
        assertThat(awayKeeper.y()).isGreaterThan(awayForward.y());
        assertThat(playersOf(start, MatchSide.HOME))
                .allSatisfy(spot -> assertThat(spot.position().y()).isLessThan(0.5));
        assertThat(playersOf(start, MatchSide.AWAY))
                .allSatisfy(spot -> assertThat(spot.position().y()).isGreaterThan(0.5));
    }

    @Test
    void theLinesSlideWithTheZoneOfTheBallSeenFromEachTeam() {
        PitchScene deep = sceneAfterPassBy(MatchSide.HOME, ZoneRole.DEFENCE, FIRST_FORWARD);
        PitchScene high = sceneAfterPassBy(MatchSide.HOME, ZoneRole.ATTACKING_THIRD, FIRST_FORWARD);

        PitchPoint homeDefenderDeep = positionOf(deep, fieldPlayer(MatchSide.HOME, FIRST_DEFENDER));
        PitchPoint homeDefenderHigh = positionOf(high, fieldPlayer(MatchSide.HOME, FIRST_DEFENDER));
        PitchPoint awayDefenderDeep = positionOf(deep, fieldPlayer(MatchSide.AWAY, FIRST_DEFENDER));
        PitchPoint awayDefenderHigh = positionOf(high, fieldPlayer(MatchSide.AWAY, FIRST_DEFENDER));
        assertThat(homeDefenderHigh.y()).isGreaterThan(homeDefenderDeep.y());
        assertThat(awayDefenderHigh.y()).isGreaterThan(awayDefenderDeep.y());
    }

    @Test
    void thePossessingTeamPlaysHigherAndWiderThanWhenItHasNoBall() {
        PitchScene homeHasTheBall = sceneAfterPassBy(MatchSide.HOME, ZoneRole.MIDFIELD, FIRST_FORWARD);
        PitchScene awayHasTheBall = sceneAfterPassBy(MatchSide.AWAY, ZoneRole.MIDFIELD, FIRST_FORWARD);

        List<PitchPoint> withTheBall = midfieldersOf(homeHasTheBall, MatchSide.HOME);
        List<PitchPoint> withoutTheBall = midfieldersOf(awayHasTheBall, MatchSide.HOME);

        assertThat(averageHeightOf(withTheBall)).isGreaterThan(averageHeightOf(withoutTheBall));
        assertThat(widthOf(withTheBall)).isGreaterThan(widthOf(withoutTheBall));
    }

    @Test
    void homeForwardsNeverGoBeyondTheLastLineOfTheAwayDefence() {
        PitchScene scene = sceneAfterPassBy(MatchSide.HOME, ZoneRole.OPPONENT_BOX, FIRST_DEFENDER);

        double lastLine = lowestHeightOf(defendersOf(scene, MatchSide.AWAY));
        assertThat(positionOf(scene, fieldPlayer(MatchSide.HOME, FIRST_FORWARD)).y()).isLessThan(lastLine);
        assertThat(positionOf(scene, fieldPlayer(MatchSide.HOME, SECOND_FORWARD)).y()).isLessThan(lastLine);
    }

    @Test
    void awayForwardsNeverGoBeyondTheLastLineOfTheHomeDefence() {
        PitchScene scene = sceneAfterPassBy(MatchSide.AWAY, ZoneRole.OPPONENT_BOX, FIRST_DEFENDER);

        double lastLine = highestHeightOf(defendersOf(scene, MatchSide.HOME));
        assertThat(positionOf(scene, fieldPlayer(MatchSide.AWAY, FIRST_FORWARD)).y()).isGreaterThan(lastLine);
        assertThat(positionOf(scene, fieldPlayer(MatchSide.AWAY, SECOND_FORWARD)).y()).isGreaterThan(lastLine);
    }

    @Test
    void aCompletedPassGivesTheBallToItsReceiverInTheZoneOfTheEvent() {
        MatchEvent pass = pass(1, MatchSide.HOME, ZoneRole.ATTACKING_THIRD, FIRST_MIDFIELDER, FIRST_FORWARD);

        PitchScene scene = scenesOf(pass).get(1);

        FieldPlayer receiver = fieldPlayer(MatchSide.HOME, FIRST_FORWARD);
        assertThat(scene.holder()).contains(receiver);
        assertThat(positionOf(scene, receiver)).isEqualTo(scene.ball());
        assertThat(scene.ball().y()).isCloseTo(0.7, within(TOLERANCE));
    }

    @ParameterizedTest
    @EnumSource(value = EventType.class, names = {"DRIBBLE_COMPLETED", "BALL_CIRCULATED", "INTERCEPTION", "TACKLE",
            "GOAL_KICK", "FREE_KICK", "OFFSIDE_FREE_KICK"})
    void theCarrierNamedByTheEventHasTheBallOnTheSpot(EventType type) {
        MatchEvent event = playedBy(1, type, MatchSide.HOME, ZoneRole.MIDFIELD, SECOND_MIDFIELDER);

        PitchScene scene = scenesOf(event).get(1);

        FieldPlayer carrier = fieldPlayer(MatchSide.HOME, SECOND_MIDFIELDER);
        assertThat(scene.holder()).contains(carrier);
        assertThat(positionOf(scene, carrier)).isEqualTo(scene.ball());
        assertThat(scene.ball().y()).isCloseTo(0.5, within(TOLERANCE));
    }

    @Test
    void theAwayCarrierSeesTheZoneFromHisOwnEndOfThePitch() {
        MatchEvent interception = playedBy(1, EventType.INTERCEPTION, MatchSide.AWAY, ZoneRole.ATTACKING_THIRD,
                SECOND_MIDFIELDER);

        PitchScene scene = scenesOf(interception).get(1);

        assertThat(scene.ball().y()).isCloseTo(0.3, within(TOLERANCE));
        assertThat(scene.holder()).contains(fieldPlayer(MatchSide.AWAY, SECOND_MIDFIELDER));
    }

    @ParameterizedTest
    @EnumSource(value = EventType.class, names = {"INTERCEPTION", "TACKLE", "DRIBBLE_COMPLETED"})
    void aContestedCarryPlacesTheClosestOutfieldOpponentAheadOfTheCarrier(EventType type) {
        MatchEvent uncontested = playedBy(1, EventType.BALL_CIRCULATED, MatchSide.AWAY, ZoneRole.MIDFIELD,
                SECOND_MIDFIELDER);
        MatchEvent contested = playedBy(2, type, MatchSide.AWAY, ZoneRole.MIDFIELD, SECOND_MIDFIELDER);
        List<PitchScene> scenes = scenesOf(uncontested, contested);
        PitchScene before = scenes.get(1);
        PitchScene after = scenes.get(2);
        FieldPlayer carrier = fieldPlayer(MatchSide.AWAY, SECOND_MIDFIELDER);
        FieldPlayer opponent = closestOutfieldPlayer(before, MatchSide.HOME, before.ball());

        assertThat(after.ball()).isEqualTo(before.ball());
        assertThat(after.holder()).contains(carrier);
        assertThat(positionOf(after, carrier)).isEqualTo(after.ball());
        assertOpponentBesideBall(after, opponent, MatchSide.AWAY);
        assertOnlyPlayerMoved(before, after, opponent);
    }

    @Test
    void theFouledPlayerHasTheBallAndTheOpponentWhoFouledStandsBesideItTowardsHisOwnGoal() {
        MatchEvent foul = foul(1, MatchSide.HOME);

        PitchScene scene = scenesOf(foul).get(1);

        FieldPlayer fouled = fieldPlayer(MatchSide.HOME, FIRST_MIDFIELDER);
        FieldPlayer fouler = fieldPlayer(MatchSide.AWAY, FIRST_DEFENDER);
        PitchPoint ball = scene.ball();
        PitchPoint foulerSpot = positionOf(scene, fouler);
        assertThat(scene.holder()).contains(fouled);
        assertThat(positionOf(scene, fouled)).isEqualTo(ball);
        assertThat(foulerSpot.x()).isCloseTo(ball.x() + CONFIG.opponentBesideBall().lateral(), within(TOLERANCE));
        assertThat(foulerSpot.y()).isCloseTo(ball.y() + CONFIG.opponentBesideBall().ahead(), within(TOLERANCE));
    }

    @Test
    void theAwayFouledPlayerHasHisOpponentBesideHimTowardsTheOtherEnd() {
        MatchEvent foul = foul(1, MatchSide.AWAY);

        PitchScene scene = scenesOf(foul).get(1);

        PitchPoint ball = scene.ball();
        PitchPoint foulerSpot = positionOf(scene, fieldPlayer(MatchSide.HOME, FIRST_DEFENDER));
        assertThat(scene.holder()).contains(fieldPlayer(MatchSide.AWAY, FIRST_MIDFIELDER));
        assertThat(foulerSpot.y()).isCloseTo(ball.y() - CONFIG.opponentBesideBall().ahead(), within(TOLERANCE));
    }

    @Test
    void aSavedShotLeavesTheBallToTheGoalkeeperInFrontOfHisGoalAndTheShooterWhereHeWas() {
        MatchEvent toTheShooter = pass(1, MatchSide.HOME, ZoneRole.OPPONENT_BOX, FIRST_MIDFIELDER, FIRST_FORWARD);
        MatchEvent save = shot(2, EventType.SHOT_SAVED, MatchSide.HOME, FIRST_FORWARD, MatchSide.AWAY, GOALKEEPER);

        List<PitchScene> scenes = scenesOf(toTheShooter, save);

        FieldPlayer goalkeeper = fieldPlayer(MatchSide.AWAY, GOALKEEPER);
        FieldPlayer shooter = fieldPlayer(MatchSide.HOME, FIRST_FORWARD);
        PitchScene scene = scenes.get(2);
        assertThat(scene.ball()).isEqualTo(CONFIG.specialPoints().savedBall());
        assertThat(scene.holder()).contains(goalkeeper);
        assertThat(positionOf(scene, goalkeeper)).isEqualTo(scene.ball());
        assertThat(positionOf(scene, shooter)).isEqualTo(positionOf(scenes.get(1), shooter));
    }

    @Test
    void aSavedShotByTheAwayAttackersPutsTheBallInFrontOfTheHomeGoal() {
        MatchEvent toTheShooter = pass(1, MatchSide.AWAY, ZoneRole.OPPONENT_BOX, FIRST_MIDFIELDER, FIRST_FORWARD);
        MatchEvent save = shot(2, EventType.SHOT_SAVED, MatchSide.AWAY, FIRST_FORWARD, MatchSide.HOME, GOALKEEPER);

        PitchScene scene = scenesOf(toTheShooter, save).get(2);

        PitchPoint savedBall = CONFIG.specialPoints().savedBall();
        assertThat(scene.ball().y()).isCloseTo(1.0 - savedBall.y(), within(TOLERANCE));
        assertThat(scene.holder()).contains(fieldPlayer(MatchSide.HOME, GOALKEEPER));
    }

    @ParameterizedTest
    @EnumSource(value = EventType.class, names = {"CROSS_COMPLETED", "CORNER_KICK", "FREE_KICK_CROSS"})
    void aCrossIntoTheBoxLeavesTheBallInTheCentreOfTheOpponentBoxWithNobodyHoldingIt(EventType type) {
        MatchEvent cross = playedBy(1, type, MatchSide.HOME, ZoneRole.OPPONENT_BOX, SECOND_MIDFIELDER);

        PitchScene scene = scenesOf(cross).get(1);

        assertThat(scene.ball()).isEqualTo(CONFIG.specialPoints().boxCentre());
        assertThat(scene.holder()).isEmpty();
    }

    @Test
    void aCrossIntoTheAwayBoxLeavesTheBallInTheCentreOfTheHomeBox() {
        MatchEvent cross = playedBy(1, EventType.CORNER_KICK, MatchSide.AWAY, ZoneRole.OPPONENT_BOX,
                SECOND_MIDFIELDER);

        PitchScene scene = scenesOf(cross).get(1);

        PitchPoint boxCentre = CONFIG.specialPoints().boxCentre();
        assertThat(scene.ball().x()).isCloseTo(1.0 - boxCentre.x(), within(TOLERANCE));
        assertThat(scene.ball().y()).isCloseTo(1.0 - boxCentre.y(), within(TOLERANCE));
    }

    @ParameterizedTest
    @EnumSource(value = EventType.class, names = {"CROSS_FAILED", "CLEARANCE"})
    void aFailedCrossOrAClearanceLeavesTheBallInTheZoneOfTheEventWithNobodyHoldingIt(EventType type) {
        MatchEvent event = playedBy(1, type, MatchSide.AWAY, ZoneRole.OWN_BOX, FIRST_DEFENDER);

        PitchScene scene = scenesOf(event).get(1);

        assertThat(scene.ball().y()).isCloseTo(0.9, within(TOLERANCE));
        assertThat(scene.holder()).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(value = EventType.class, names = {"CROSS_FAILED", "CLEARANCE", "CROSS_DEFLECTED_TO_CORNER"})
    void aCrossOutcomeWithoutAPrimaryPlayerStillLeavesTheBallLoose(EventType type) {
        MatchEvent event = event(1, type, MatchSide.HOME, ZoneRole.OPPONENT_BOX, Participants.nobody());

        PitchScene scene = scenesOf(event).get(1);

        PitchPoint expectedBall = type == EventType.CROSS_DEFLECTED_TO_CORNER
                ? CONFIG.specialPoints().cornerFlag() : new PitchPoint(0.5, 0.9);
        assertThat(scene.ball()).isEqualTo(expectedBall);
        assertThat(scene.holder()).isEmpty();
        assertThat(scene.players()).hasSize(22);
    }

    @Test
    void aFailedHomeCrossMovesTheClosestAwayOutfieldPlayerBesideTheLooseBall() {
        MatchEvent goalKick = playedBy(1, EventType.GOAL_KICK, MatchSide.AWAY, ZoneRole.OWN_BOX, GOALKEEPER);
        Participants crosser = Participants.of(player(MatchSide.HOME, SECOND_MIDFIELDER), MatchSide.HOME);
        MatchEvent failed = event(2, EventType.CROSS_FAILED, MatchSide.AWAY, ZoneRole.OWN_BOX, crosser);
        List<PitchScene> scenes = scenesOf(goalKick, failed);
        PitchScene before = scenes.get(1);
        PitchScene after = scenes.get(2);
        FieldPlayer defender = closestOutfieldPlayer(before, MatchSide.AWAY, before.ball());

        assertThat(after.ball()).isEqualTo(before.ball());
        assertThat(after.holder()).isEmpty();
        assertOpponentBesideBall(after, defender, MatchSide.AWAY);
        assertThat(playersOf(after, MatchSide.HOME)).isEqualTo(playersOf(before, MatchSide.HOME));
    }

    @Test
    void aCrossDeflectedToCornerLeavesTheBallAtTheCornerFlagOfTheAttackers() {
        MatchEvent homeCorner = playedBy(1, EventType.CROSS_DEFLECTED_TO_CORNER, MatchSide.HOME,
                ZoneRole.OPPONENT_BOX, FIRST_DEFENDER);
        MatchEvent awayCorner = playedBy(2, EventType.CROSS_DEFLECTED_TO_CORNER, MatchSide.AWAY,
                ZoneRole.OPPONENT_BOX, FIRST_DEFENDER);

        List<PitchScene> scenes = scenesOf(homeCorner, awayCorner);

        PitchPoint cornerFlag = CONFIG.specialPoints().cornerFlag();
        assertThat(scenes.get(1).ball()).isEqualTo(cornerFlag);
        assertThat(scenes.get(2).ball().x()).isCloseTo(1.0 - cornerFlag.x(), within(TOLERANCE));
        assertThat(scenes.get(2).ball().y()).isCloseTo(1.0 - cornerFlag.y(), within(TOLERANCE));
        assertThat(scenes.get(1).holder()).isEmpty();
    }

    @Test
    void aCrossDeflectedToCornerPlacesTheNamedDefenderInsideThePitchByTheFlag() {
        FieldPlayer defender = fieldPlayer(MatchSide.AWAY, FIRST_DEFENDER);
        Participants participants = Participants.of(defender.player(), MatchSide.AWAY,
                player(MatchSide.HOME, FIRST_MIDFIELDER), MatchSide.HOME);
        MatchEvent deflection = event(1, EventType.CROSS_DEFLECTED_TO_CORNER, MatchSide.HOME,
                ZoneRole.OPPONENT_BOX, participants);

        PitchScene scene = scenesOf(deflection).get(1);

        PitchPoint ball = scene.ball();
        PitchPoint defenderSpot = positionOf(scene, defender);
        double expectedX = ball.x() - CONFIG.sideMargin();
        double expectedY = ball.y() - CONFIG.opponentBesideBall().ahead();
        assertThat(ball).isEqualTo(CONFIG.specialPoints().cornerFlag());
        assertThat(scene.holder()).isEmpty();
        assertThat(defenderSpot.x()).isCloseTo(expectedX, within(TOLERANCE));
        assertThat(defenderSpot.y()).isCloseTo(expectedY, within(TOLERANCE));
    }

    @Test
    void aClearancePlacesTheNamedDefenderBesideTheLooseBall() {
        FieldPlayer defender = fieldPlayer(MatchSide.AWAY, FIRST_DEFENDER);
        Participants participants = Participants.of(defender.player(), MatchSide.AWAY,
                player(MatchSide.HOME, FIRST_MIDFIELDER), MatchSide.HOME);
        MatchEvent clearance = event(1, EventType.CLEARANCE, MatchSide.HOME, ZoneRole.OPPONENT_BOX, participants);

        PitchScene scene = scenesOf(clearance).get(1);

        PitchPoint ball = scene.ball();
        PitchPoint defenderSpot = positionOf(scene, defender);
        double expectedX = ball.x() - CONFIG.opponentBesideBall().lateral();
        double expectedY = ball.y() - CONFIG.opponentBesideBall().ahead();
        assertThat(scene.holder()).isEmpty();
        assertThat(defenderSpot.x()).isCloseTo(expectedX, within(TOLERANCE));
        assertThat(defenderSpot.y()).isCloseTo(expectedY, within(TOLERANCE));
    }

    @Test
    void aBlockedShotLeavesTheBallBesideTheShooterWhoStaysWhereHeWas() {
        MatchEvent toTheShooter = pass(1, MatchSide.HOME, ZoneRole.ATTACKING_THIRD, FIRST_MIDFIELDER, FIRST_FORWARD);
        MatchEvent blocked = shot(2, EventType.SHOT_BLOCKED, MatchSide.HOME, FIRST_FORWARD, MatchSide.AWAY,
                FIRST_DEFENDER);

        List<PitchScene> scenes = scenesOf(toTheShooter, blocked);

        PitchScene before = scenes.get(1);
        PitchScene scene = scenes.get(2);
        FieldPlayer shooter = fieldPlayer(MatchSide.HOME, FIRST_FORWARD);
        PitchPoint shooterSpot = positionOf(before, shooter);
        FieldPlayer blocker = closestOutfieldPlayer(before, MatchSide.AWAY, scene.ball());
        assertThat(scene.holder()).isEmpty();
        assertThat(positionOf(scene, blocker)).isEqualTo(scene.ball());
        assertOnlyPlayerMoved(before, scene, blocker);
        assertThat(scene.ball().x()).isCloseTo(shooterSpot.x() + CONFIG.ballBesideShooter().lateral(),
                within(TOLERANCE));
        assertThat(scene.ball().y()).isCloseTo(shooterSpot.y() + CONFIG.ballBesideShooter().ahead(),
                within(TOLERANCE));
    }

    @Test
    void aShotOffTargetEndsOnTheGoalLineOutsideThePosts() {
        MatchEvent homeShot = shot(1, EventType.SHOT_OFF_TARGET, MatchSide.HOME, FIRST_FORWARD, MatchSide.HOME,
                SECOND_FORWARD);
        MatchEvent awayShot = shot(2, EventType.SHOT_OFF_TARGET, MatchSide.AWAY, FIRST_FORWARD, MatchSide.AWAY,
                SECOND_FORWARD);

        List<PitchScene> scenes = scenesOf(homeShot, awayShot);

        PitchPoint wideOfGoal = CONFIG.specialPoints().wideOfGoal();
        assertThat(scenes.get(1).ball()).isEqualTo(wideOfGoal);
        assertThat(scenes.get(1).ball().y()).isEqualTo(1.0);
        assertThat(scenes.get(2).ball().y()).isEqualTo(0.0);
        assertThat(scenes.get(2).ball().x()).isCloseTo(1.0 - wideOfGoal.x(), within(TOLERANCE));
        assertThat(scenes.get(1).holder()).isEmpty();
    }

    @Test
    void aGoalPutsTheBallInTheNetBetweenThePostsAndNobodyMoves() {
        MatchEvent toTheScorer = pass(1, MatchSide.HOME, ZoneRole.OPPONENT_BOX, FIRST_MIDFIELDER, FIRST_FORWARD);
        MatchEvent homeGoal = shot(2, EventType.GOAL, MatchSide.HOME, FIRST_FORWARD, MatchSide.HOME, SECOND_FORWARD);
        MatchEvent awayGoal = shot(3, EventType.GOAL, MatchSide.AWAY, FIRST_FORWARD, MatchSide.AWAY, SECOND_FORWARD);

        List<PitchScene> scenes = scenesOf(toTheScorer, homeGoal, awayGoal);

        PitchPoint goalMouth = CONFIG.specialPoints().goalMouth();
        assertThat(scenes.get(2).ball()).isEqualTo(goalMouth);
        assertThat(scenes.get(2).holder()).isEmpty();
        assertThat(scenes.get(2).players()).isEqualTo(scenes.get(1).players());
        assertThat(scenes.get(3).ball().y()).isEqualTo(0.0);
        assertThat(scenes.get(3).ball().x()).isCloseTo(1.0 - goalMouth.x(), within(TOLERANCE));
    }

    @Test
    void anOffsideLeavesTheBallWhereTheReceiverStandsWithNobodyHoldingIt() {
        Participants participants = Participants.of(player(MatchSide.HOME, FIRST_FORWARD), MatchSide.HOME,
                player(MatchSide.HOME, SECOND_MIDFIELDER), MatchSide.HOME);
        MatchEvent offside = event(1, EventType.OFFSIDE, MatchSide.AWAY, ZoneRole.DEFENCE, participants);

        PitchScene scene = scenesOf(offside).get(1);

        FieldPlayer receiver = fieldPlayer(MatchSide.HOME, FIRST_FORWARD);
        assertThat(scene.holder()).isEmpty();
        assertThat(positionOf(scene, receiver)).isEqualTo(scene.ball());
        assertThat(scene.ball().y()).isCloseTo(0.7, within(TOLERANCE));
    }

    @ParameterizedTest
    @EnumSource(value = EventType.class, names = {"KICK_OFF", "KICK_OFF_AFTER_GOAL", "SECOND_HALF_START"})
    void everyKickOffBringsEveryoneBackToTheStartingFormationWithTheBallInTheCentre(EventType type) {
        MatchEvent far = pass(1, MatchSide.HOME, ZoneRole.OPPONENT_BOX, FIRST_MIDFIELDER, FIRST_FORWARD);
        MatchEvent kickOff = event(2, type, MatchSide.AWAY, ZoneRole.MIDFIELD, Participants.nobody());

        List<PitchScene> scenes = scenesOf(far, kickOff);

        assertThat(scenes.get(1)).isNotEqualTo(scenes.get(0));
        assertThat(scenes.get(2)).isEqualTo(scenes.get(0));
        assertThat(scenes.get(2).ball()).isEqualTo(new PitchPoint(0.5, 0.5));
        assertThat(scenes.get(2).holder()).isEmpty();
    }

    @Test
    void anEventWithNoMovementKeepsEveryonePlaceAndTheBallHolder() {
        MatchEvent pass = pass(1, MatchSide.HOME, ZoneRole.MIDFIELD, FIRST_MIDFIELDER, FIRST_FORWARD);
        MatchEvent booking = event(2, EventType.YELLOW_CARD, MatchSide.HOME, ZoneRole.MIDFIELD,
                Participants.of(player(MatchSide.AWAY, FIRST_DEFENDER), MatchSide.AWAY));

        List<PitchScene> scenes = scenesOf(pass, booking);

        assertThat(scenes.get(2)).isEqualTo(scenes.get(1));
    }

    @Test
    void aSubstitutionTakesTheBallHolderOutAndPutsTheSubstituteOnThePitch() {
        Player substitute = NarrationEvents.player("H Sub", Role.FORWARD);
        MatchEvent toTheForward = pass(1, MatchSide.HOME, ZoneRole.ATTACKING_THIRD, FIRST_MIDFIELDER, FIRST_FORWARD);
        MatchEvent substitution = substitution(2, player(MatchSide.HOME, FIRST_FORWARD), substitute, Role.FORWARD);

        List<PitchScene> scenes = scenesOf(toTheForward, substitution);

        PitchScene before = scenes.get(1);
        PitchScene after = scenes.get(2);
        FieldPlayer leaving = fieldPlayer(MatchSide.HOME, FIRST_FORWARD);
        FieldPlayer unchanged = fieldPlayer(MatchSide.HOME, SECOND_MIDFIELDER);
        assertThat(after.holder()).isEmpty();
        assertThat(after.ball()).isEqualTo(before.ball());
        assertThat(after.positionOf(leaving)).isEmpty();
        assertThat(after.positionOf(new FieldPlayer(substitute, MatchSide.HOME))).isPresent();
        assertThat(playersOf(after, MatchSide.HOME)).hasSize(11);
        assertThat(positionOf(after, unchanged)).isEqualTo(positionOf(before, unchanged));
    }

    @Test
    void aSubstitutionOfSomeoneWithoutTheBallLeavesTheHolderOnTheBall() {
        Player substitute = NarrationEvents.player("H Sub", Role.MIDFIELDER);
        MatchEvent toTheForward = pass(1, MatchSide.HOME, ZoneRole.ATTACKING_THIRD, FIRST_MIDFIELDER, FIRST_FORWARD);
        MatchEvent substitution = substitution(2, player(MatchSide.HOME, SECOND_MIDFIELDER), substitute,
                Role.MIDFIELDER);

        PitchScene after = scenesOf(toTheForward, substitution).get(2);

        FieldPlayer holder = fieldPlayer(MatchSide.HOME, FIRST_FORWARD);
        assertThat(after.holder()).contains(holder);
        assertThat(positionOf(after, holder)).isEqualTo(after.ball());
    }

    @Test
    void aMovedPlayerGoesToTheLineOfHisNewSector() {
        MatchEvent move = move(1, player(MatchSide.HOME, FIRST_DEFENDER), Role.MIDFIELDER);
        MatchEvent pass = pass(2, MatchSide.HOME, ZoneRole.MIDFIELD, FIRST_MIDFIELDER, FIRST_FORWARD);

        List<PitchScene> scenes = scenesOf(move, pass);

        FieldPlayer moved = fieldPlayer(MatchSide.HOME, FIRST_DEFENDER);
        FieldPlayer midfielder = fieldPlayer(MatchSide.HOME, FIRST_MIDFIELDER);
        assertThat(positionOf(scenes.get(1), moved)).isNotEqualTo(positionOf(scenes.get(0), moved));
        assertThat(positionOf(scenes.get(2), moved).y()).isCloseTo(positionOf(scenes.get(2), midfielder).y(),
                within(TOLERANCE));
        assertThat(playersOf(scenes.get(2), MatchSide.HOME)).hasSize(11);
    }

    @Test
    void anInjuryWithoutASubstituteLeavesTheTeamWithTenPlayers() {
        MatchEvent injury = removal(1, EventType.INJURY, MatchSide.HOME, SECOND_MIDFIELDER);

        PitchScene scene = scenesOf(injury).get(1);

        assertThat(playersOf(scene, MatchSide.HOME)).hasSize(10);
        assertThat(playersOf(scene, MatchSide.AWAY)).hasSize(11);
        assertThat(scene.positionOf(fieldPlayer(MatchSide.HOME, SECOND_MIDFIELDER))).isEmpty();
    }

    @Test
    void aDismissalTakesThePlayerOffTheSceneAndTheHolderWhoLeavesLosesTheBall() {
        MatchEvent toTheForward = pass(1, MatchSide.AWAY, ZoneRole.MIDFIELD, FIRST_MIDFIELDER, FIRST_FORWARD);
        MatchEvent redCard = removal(2, EventType.RED_CARD, MatchSide.AWAY, FIRST_FORWARD);

        PitchScene scene = scenesOf(toTheForward, redCard).get(2);

        assertThat(playersOf(scene, MatchSide.AWAY)).hasSize(10);
        assertThat(playersOf(scene, MatchSide.HOME)).hasSize(11);
        assertThat(scene.holder()).isEmpty();
    }

    @Test
    void aSecondYellowCardTakesThePlayerOffTheScene() {
        MatchEvent secondYellow = removal(1, EventType.SECOND_YELLOW_CARD, MatchSide.HOME, FIRST_DEFENDER);

        PitchScene scene = scenesOf(secondYellow).get(1);

        assertThat(playersOf(scene, MatchSide.HOME)).hasSize(10);
    }

    @Test
    void theSameEventsGiveTheSameScenes() {
        List<MatchEvent> events = aMatchSequence();

        List<PitchScene> first = choreographer.scenesOf(HOME, AWAY, events);
        List<PitchScene> second = new FieldChoreographer(ChoreographyConfig.defaults()).scenesOf(HOME, AWAY, events);

        assertThat(second).isEqualTo(first);
    }

    @Test
    void inALongerSequenceEveryHolderSitsOnTheBallAndEverySceneKeepsItsPlayersInOrder() {
        List<MatchEvent> events = aMatchSequence();

        List<PitchScene> scenes = choreographer.scenesOf(HOME, AWAY, events);

        assertThat(scenes).hasSize(events.size() + 1);
        for (PitchScene scene : scenes) {
            scene.holder().ifPresent(holder -> assertThat(positionOf(scene, holder)).isEqualTo(scene.ball()));
            assertThat(playersOf(scene, MatchSide.HOME)).hasSizeLessThanOrEqualTo(11);
        }
    }

    @Test
    void aCompletedPassWithoutTheReceiverIsRefusedNamingTheEventAndThePasser() {
        Participants participants = Participants.of(player(MatchSide.HOME, FIRST_MIDFIELDER), MatchSide.HOME);
        MatchEvent withoutDetail = event(4, EventType.PASS_COMPLETED, MatchSide.HOME, ZoneRole.MIDFIELD,
                participants);

        assertThatThrownBy(() -> scenesOf(withoutDetail))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("event 4")
                .hasMessageContaining("PASS_COMPLETED")
                .hasMessageContaining(player(MatchSide.HOME, FIRST_MIDFIELDER).name());
    }

    @Test
    void aPassToAPlayerNotOnThePitchIsRefusedNamingTheReceiver() {
        Player stranger = NarrationEvents.player("Estraneo", Role.FORWARD);
        Participants participants = Participants.of(player(MatchSide.HOME, FIRST_MIDFIELDER), MatchSide.HOME);
        MatchEvent toTheStranger = event(1, EventType.PASS_COMPLETED, MatchSide.HOME, ZoneRole.MIDFIELD,
                participants, EventDetail.pass(stranger, MatchSide.HOME));

        assertThatThrownBy(() -> scenesOf(toTheStranger))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("event 1")
                .hasMessageContaining("Estraneo");
    }

    @Test
    void anEventNamingAPlayerNotOnThePitchIsRefusedNamingTheEventAndThePlayer() {
        Player stranger = NarrationEvents.player("Estraneo", Role.DEFENDER);
        MatchEvent interception = event(9, EventType.INTERCEPTION, MatchSide.HOME, ZoneRole.MIDFIELD,
                Participants.of(stranger, MatchSide.HOME));

        assertThatThrownBy(() -> scenesOf(interception))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("event 9")
                .hasMessageContaining("INTERCEPTION")
                .hasMessageContaining("Estraneo");
    }

    @Test
    void aPlayerWhoLeftThePitchCannotBeNamedAgain() {
        MatchEvent injury = removal(1, EventType.INJURY, MatchSide.HOME, SECOND_MIDFIELDER);
        MatchEvent dribble = playedBy(2, EventType.DRIBBLE_COMPLETED, MatchSide.HOME, ZoneRole.MIDFIELD,
                SECOND_MIDFIELDER);

        assertThatThrownBy(() -> scenesOf(injury, dribble))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("event 2")
                .hasMessageContaining(player(MatchSide.HOME, SECOND_MIDFIELDER).name());
    }

    @Test
    void theSamePlayerInBothTeamsIsKeptApart() {
        Team twin = buildTeam("X");
        Player twinMidfielder = twin.starters().get(FIRST_MIDFIELDER);
        MatchEvent tackle = event(1, EventType.TACKLE, MatchSide.AWAY, ZoneRole.MIDFIELD,
                Participants.of(twinMidfielder, MatchSide.AWAY));

        PitchScene scene = choreographer.scenesOf(twin, twin, List.of(tackle)).get(1);

        FieldPlayer awayTwin = new FieldPlayer(twinMidfielder, MatchSide.AWAY);
        FieldPlayer homeTwin = new FieldPlayer(twinMidfielder, MatchSide.HOME);
        assertThat(scene.holder()).contains(awayTwin);
        assertThat(positionOf(scene, awayTwin)).isEqualTo(scene.ball());
        assertThat(positionOf(scene, homeTwin)).isNotEqualTo(scene.ball());
        assertThat(scene.players()).hasSize(22);
    }

    @ParameterizedTest
    @EnumSource(MatchSide.class)
    void everySceneOfUnusualFormationsStaysOnThePitchInEveryZone(MatchSide possession) {
        Team fiveThreeTwo = buildTeam("X", 5, 3, 2);
        Team threeFiveTwo = buildTeam("Y", 3, 5, 2);
        List<MatchEvent> events = new ArrayList<>();
        int order = 1;
        for (ZoneRole zone : ZoneRole.values()) {
            Participants passer = Participants.of(fiveThreeTwo.starters().get(1), MatchSide.HOME);
            EventDetail toTheNext = EventDetail.pass(fiveThreeTwo.starters().get(2), MatchSide.HOME);
            events.add(event(order++, EventType.PASS_COMPLETED, possession, zone, passer, toTheNext));
            Participants shooterAndKeeper = Participants.of(threeFiveTwo.starters().get(10), MatchSide.AWAY,
                    fiveThreeTwo.starters().get(0), MatchSide.HOME);
            events.add(event(order++, EventType.SHOT_SAVED, possession, zone, shooterAndKeeper));
        }
        Participants sentOff = Participants.of(fiveThreeTwo.starters().get(1), MatchSide.HOME);
        events.add(event(order, EventType.RED_CARD, possession, ZoneRole.MIDFIELD, sentOff));

        List<PitchScene> scenes = choreographer.scenesOf(fiveThreeTwo, threeFiveTwo, events);

        assertThat(scenes).hasSize(events.size() + 1);
        PitchScene lastScene = scenes.get(scenes.size() - 1);
        assertThat(playersOf(lastScene, MatchSide.HOME)).hasSize(10);
    }

    @ParameterizedTest
    @EnumSource(MatchSide.class)
    void aGoalKickIsPreparedWithTheKeeperOnTheBallOnTheSmallAreaLineAndTheOpponentsAdvanced(MatchSide side) {
        MatchEvent goalKick = playedBy(1, EventType.GOAL_KICK, side, ZoneRole.OWN_BOX, GOALKEEPER);

        SetPiecePreparation preparation = preparationOf(goalKick);

        PitchScene scene = preparation.scene();
        FieldPlayer keeper = fieldPlayer(side, GOALKEEPER);
        PitchPoint ball = inFrameOf(side, scene.ball());
        assertThat(ball.x()).isCloseTo(0.5, within(TOLERANCE));
        assertThat(ball.y()).isCloseTo(SMALL_AREA_LINE, within(TOLERANCE));
        assertThat(scene.holder()).contains(keeper);
        assertThat(positionOf(scene, keeper)).isEqualTo(scene.ball());
        assertThat(pointsOf(scene, side, FIRST_DEFENDER, LAST_DEFENDER))
                .allSatisfy(point -> assertThat(inFrameOf(side, point).y()).isCloseTo(PENALTY_AREA_LINE,
                        within(TOLERANCE)));
        assertThat(pointsOf(scene, side.opposite(), FIRST_DEFENDER, SECOND_FORWARD))
                .allSatisfy(point -> assertThat(inFrameOf(side, point).y()).isGreaterThan(PENALTY_AREA_LINE));
        assertThat(preparation.decisive()).isFalse();
    }

    @Test
    void aCornerIsPreparedWithTheTakerOnTheBallAtTheFlagAndTheOthersAroundTheBox() {
        MatchEvent corner = playedBy(2, EventType.CORNER_KICK, MatchSide.HOME, ZoneRole.OPPONENT_BOX,
                SECOND_MIDFIELDER);

        SetPiecePreparation preparation = preparationOf(corner);

        PitchScene scene = preparation.scene();
        FieldPlayer taker = fieldPlayer(MatchSide.HOME, SECOND_MIDFIELDER);
        assertThat(scene.ball()).isEqualTo(CONFIG.specialPoints().cornerFlag());
        assertThat(scene.holder()).contains(taker);
        assertThat(positionOf(scene, taker)).isEqualTo(scene.ball());
        assertThat(positionOf(scene, fieldPlayer(MatchSide.HOME, FIRST_FORWARD)).y()).isGreaterThan(0.8);
        assertThat(positionOf(scene, fieldPlayer(MatchSide.AWAY, FIRST_DEFENDER)).y()).isGreaterThan(0.8);
        assertThat(preparation.decisive()).isTrue();
    }

    @ParameterizedTest
    @CsvSource({"0.1, 1, 0.0", "0.9, 1, 1.0", "0.5, 2, 1.0", "0.5, 3, 0.0"})
    void theCornerFlagIsTheOneNearestToWhereTheBallLeftAndTheyAlternateWhenItLeftFromTheCentre(
            double lastBallX, int order, double expectedFlagX) {
        MatchEvent corner = playedBy(order, EventType.CORNER_KICK, MatchSide.HOME, ZoneRole.OPPONENT_BOX,
                SECOND_MIDFIELDER);
        List<PitchScene> scenes = scenesOf(corner);
        PitchScene beforeTheCorner = scenes.get(0);
        PitchScene ballLeftAt = new PitchScene(beforeTheCorner.players(), new PitchPoint(lastBallX, 0.9),
                beforeTheCorner.holder());

        SetPiecePreparations preparations = choreographer.preparationsOf(HOME, AWAY, List.of(corner),
                List.of(ballLeftAt, scenes.get(1)));

        PitchPoint flag = preparations.of(corner).orElseThrow().scene().ball();
        assertThat(flag).isEqualTo(new PitchPoint(expectedFlagX, 1.0));
    }

    @ParameterizedTest
    @EnumSource(value = EventType.class, names = {"FREE_KICK", "FREE_KICK_CROSS", "OFFSIDE_FREE_KICK"})
    void aFreeKickWithoutADirectShotIsPreparedWithTheBallStillAndTheTakerBehindItAndNoWall(EventType type) {
        MatchEvent freeKick = playedBy(1, type, MatchSide.HOME, ZoneRole.ATTACKING_THIRD, SECOND_MIDFIELDER);

        SetPiecePreparation preparation = preparationWithTheBallAt(freeKick, FREE_KICK_SPOT);

        PitchScene scene = preparation.scene();
        FieldPlayer taker = fieldPlayer(MatchSide.HOME, SECOND_MIDFIELDER);
        assertThat(scene.ball()).isEqualTo(FREE_KICK_SPOT);
        assertThat(scene.holder()).contains(taker);
        assertThat(positionOf(scene, taker).y()).isCloseTo(FREE_KICK_SPOT.y() - CONFIG.setPieceStaging()
                .takerBehindBall().ahead(), within(TOLERANCE));
        assertThat(preparation.decisive()).isFalse();
    }

    @Test
    void aDirectFreeKickAddsAWallOfFourAtNineMetresOnTheLineBetweenTheBallAndTheGoal() {
        MatchEvent plainKick = playedBy(1, EventType.FREE_KICK, MatchSide.HOME, ZoneRole.ATTACKING_THIRD,
                SECOND_MIDFIELDER);
        MatchEvent directShot = shotFrom(1, EventType.SHOT_OFF_TARGET, ShotProfile.ofShot(0.1,
                ShotKind.DIRECT_FREE_KICK, ShotQuality.ATTEMPT), MatchSide.HOME, SECOND_MIDFIELDER);

        PitchScene withoutWall = preparationWithTheBallAt(plainKick, FREE_KICK_SPOT).scene();
        SetPiecePreparation direct = preparationWithTheBallAt(directShot, FREE_KICK_SPOT);

        PitchScene scene = direct.scene();
        List<PlayerSpot> wall = scene.players().stream()
                .filter(spot -> !withoutWall.players().contains(spot))
                .toList();
        assertThat(wall).hasSize(4).allSatisfy(spot -> assertThat(spot.player().side()).isEqualTo(MatchSide.AWAY));
        assertThat(wall).extracting(PlayerSpot::player)
                .doesNotContain(fieldPlayer(MatchSide.AWAY, GOALKEEPER));
        PitchPoint wallCentre = centreOf(wall);
        assertThat(distanceInMetres(wallCentre, FREE_KICK_SPOT)).isCloseTo(9.15, within(0.01));
        assertThat(isOnTheLineToTheGoal(wallCentre, FREE_KICK_SPOT)).isTrue();
        assertThat(scene.ball()).isEqualTo(FREE_KICK_SPOT);
        assertThat(scene.holder()).contains(fieldPlayer(MatchSide.HOME, SECOND_MIDFIELDER));
        assertThat(direct.decisive()).isTrue();
    }

    @ParameterizedTest
    @EnumSource(MatchSide.class)
    void aPenaltyPutsTheBallOnTheSpotTheTakerBehindItTheKeeperOnTheLineAndEveryoneElseOutsideTheArc(
            MatchSide side) {
        MatchEvent penalty = shotFrom(1, EventType.GOAL, ShotProfile.ofPenalty(0.79, ShotQuality.BIG_CHANCE), side,
                SECOND_FORWARD);

        SetPiecePreparation preparation = preparationOf(penalty);

        PitchScene scene = preparation.scene();
        FieldPlayer taker = fieldPlayer(side, SECOND_FORWARD);
        FieldPlayer keeper = fieldPlayer(side.opposite(), GOALKEEPER);
        PitchPoint spot = inFrameOf(side, scene.ball());
        assertThat(spot.x()).isCloseTo(0.5, within(TOLERANCE));
        assertThat(spot.y()).isCloseTo(1.0 - 11.0 / 105.0, within(TOLERANCE));
        assertThat(scene.holder()).contains(taker);
        assertThat(inFrameOf(side, positionOf(scene, taker)).y()).isLessThan(spot.y());
        PitchPoint keeperSpot = inFrameOf(side.opposite(), positionOf(scene, keeper));
        assertThat(keeperSpot.y()).isCloseTo(CONFIG.setPieceStaging().penalty().goalkeeperHeight(),
                within(TOLERANCE));
        assertThat(scene.players())
                .filteredOn(other -> !other.player().equals(taker) && !other.player().equals(keeper))
                .hasSize(20)
                .allSatisfy(waiting -> assertThat(distanceInMetres(waiting.position(), scene.ball()))
                        .isGreaterThanOrEqualTo(9.15));
        assertThat(preparation.decisive()).isTrue();
    }

    @Test
    void aShotFromOpenPlayHasNoPreparation() {
        MatchEvent openPlayShot = shotFrom(1, EventType.GOAL, ShotProfile.ofShot(0.2, ShotKind.FOOT,
                ShotQuality.HALF_CHANCE), MatchSide.HOME, FIRST_FORWARD);
        List<PitchScene> scenes = scenesOf(openPlayShot);

        SetPiecePreparations preparations = choreographer.preparationsOf(HOME, AWAY, List.of(openPlayShot), scenes);

        assertThat(preparations.of(openPlayShot)).isEmpty();
    }

    @Test
    void anAwayCornerIsPreparedAtTheMirroredFlag() {
        MatchEvent corner = playedBy(2, EventType.CORNER_KICK, MatchSide.AWAY, ZoneRole.OPPONENT_BOX,
                SECOND_MIDFIELDER);

        PitchPoint flag = preparationOf(corner).scene().ball();

        PitchPoint homeFlag = CONFIG.specialPoints().cornerFlag();
        assertThat(flag.x()).isCloseTo(1.0 - homeFlag.x(), within(TOLERANCE));
        assertThat(flag.y()).isCloseTo(1.0 - homeFlag.y(), within(TOLERANCE));
    }

    @Test
    void onlySetPiecesHaveAPreparationAndTheSameEventsGiveTheSamePreparations() {
        MatchEvent pass = pass(1, MatchSide.HOME, ZoneRole.MIDFIELD, FIRST_MIDFIELDER, FIRST_FORWARD);
        MatchEvent goalKick = playedBy(2, EventType.GOAL_KICK, MatchSide.AWAY, ZoneRole.OWN_BOX, GOALKEEPER);
        MatchEvent corner = playedBy(3, EventType.CORNER_KICK, MatchSide.HOME, ZoneRole.OPPONENT_BOX,
                SECOND_MIDFIELDER);
        List<MatchEvent> events = List.of(pass, goalKick, corner);
        List<PitchScene> scenes = choreographer.scenesOf(HOME, AWAY, events);

        SetPiecePreparations preparations = choreographer.preparationsOf(HOME, AWAY, events, scenes);
        SetPiecePreparations again = new FieldChoreographer(ChoreographyConfig.defaults())
                .preparationsOf(HOME, AWAY, events, scenes);

        assertThat(preparations.of(pass)).isEmpty();
        assertThat(preparations.of(goalKick)).isPresent();
        assertThat(preparations.of(corner)).isPresent();
        assertThat(again).isEqualTo(preparations);
    }

    @Test
    void preparationsOfScenesThatDoNotMatchTheEventsAreRefused() {
        MatchEvent corner = playedBy(1, EventType.CORNER_KICK, MatchSide.HOME, ZoneRole.OPPONENT_BOX,
                SECOND_MIDFIELDER);
        List<PitchScene> oneSceneTooMany = choreographer.scenesOf(HOME, AWAY, List.of(corner, corner));

        assertThatThrownBy(() -> choreographer.preparationsOf(HOME, AWAY, List.of(corner), oneSceneTooMany))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("one before the first event");
    }

    @Test
    void theArgumentsMustNotBeNull() {
        assertThatThrownBy(() -> new FieldChoreographer(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> choreographer.scenesOf(null, AWAY, List.of()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> choreographer.scenesOf(HOME, null, List.of()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> choreographer.scenesOf(HOME, AWAY, null))
                .isInstanceOf(NullPointerException.class);
    }

    private List<MatchEvent> aMatchSequence() {
        List<MatchEvent> events = new ArrayList<>();
        events.add(event(1, EventType.KICK_OFF, MatchSide.HOME, ZoneRole.MIDFIELD, Participants.nobody()));
        events.add(pass(2, MatchSide.HOME, ZoneRole.MIDFIELD, FIRST_MIDFIELDER, SECOND_MIDFIELDER));
        events.add(playedBy(3, EventType.DRIBBLE_COMPLETED, MatchSide.HOME, ZoneRole.ATTACKING_THIRD,
                SECOND_MIDFIELDER));
        events.add(pass(4, MatchSide.HOME, ZoneRole.OPPONENT_BOX, SECOND_MIDFIELDER, FIRST_FORWARD));
        events.add(shot(5, EventType.SHOT_SAVED, MatchSide.HOME, FIRST_FORWARD, MatchSide.AWAY, GOALKEEPER));
        events.add(playedBy(6, EventType.GOAL_KICK, MatchSide.AWAY, ZoneRole.OWN_BOX, GOALKEEPER));
        events.add(foul(7, MatchSide.AWAY));
        events.add(event(8, EventType.YELLOW_CARD, MatchSide.AWAY, ZoneRole.MIDFIELD,
                Participants.of(player(MatchSide.HOME, FIRST_DEFENDER), MatchSide.HOME)));
        events.add(playedBy(9, EventType.FREE_KICK, MatchSide.AWAY, ZoneRole.DEFENCE, SECOND_MIDFIELDER));
        events.add(playedBy(10, EventType.CROSS_COMPLETED, MatchSide.HOME, ZoneRole.OPPONENT_BOX, SECOND_MIDFIELDER));
        events.add(shot(11, EventType.GOAL, MatchSide.HOME, FIRST_FORWARD, MatchSide.HOME, SECOND_FORWARD));
        events.add(event(12, EventType.KICK_OFF_AFTER_GOAL, MatchSide.AWAY, ZoneRole.MIDFIELD,
                Participants.nobody()));
        events.add(removal(13, EventType.INJURY, MatchSide.AWAY, LAST_DEFENDER));
        events.add(move(14, player(MatchSide.AWAY, FIRST_DEFENDER), Role.FORWARD));
        events.add(playedBy(15, EventType.INTERCEPTION, MatchSide.AWAY, ZoneRole.MIDFIELD, LAST_MIDFIELDER));
        events.add(shot(16, EventType.SHOT_OFF_TARGET, MatchSide.AWAY, FIRST_DEFENDER, MatchSide.AWAY,
                SECOND_FORWARD));
        return events;
    }

    private SetPiecePreparation preparationWithTheBallAt(MatchEvent event, PitchPoint ball) {
        List<PitchScene> scenes = scenesOf(event);
        PitchScene before = scenes.get(0);
        PitchScene ballLeftAt = new PitchScene(before.players(), ball, before.holder());
        SetPiecePreparations preparations = choreographer.preparationsOf(HOME, AWAY, List.of(event),
                List.of(ballLeftAt, scenes.get(1)));
        return preparations.of(event).orElseThrow();
    }

    private static PitchPoint centreOf(List<PlayerSpot> spots) {
        double x = spots.stream().mapToDouble(spot -> spot.position().x()).average().orElseThrow();
        double y = spots.stream().mapToDouble(spot -> spot.position().y()).average().orElseThrow();
        return new PitchPoint(x, y);
    }

    private static boolean isOnTheLineToTheGoal(PitchPoint point, PitchPoint ball) {
        double towardsPointX = (point.x() - ball.x()) * 68.0;
        double towardsPointY = (point.y() - ball.y()) * 105.0;
        double towardsGoalX = (0.5 - ball.x()) * 68.0;
        double towardsGoalY = (1.0 - ball.y()) * 105.0;
        double crossProduct = towardsPointX * towardsGoalY - towardsPointY * towardsGoalX;
        return Math.abs(crossProduct) < 1e-6;
    }

    private static MatchEvent shotFrom(int order, EventType type, ShotProfile profile, MatchSide side,
            int shooterIndex) {
        Participants participants = Participants.of(player(side, shooterIndex), side);
        EventDetail detail = type == EventType.GOAL
                ? EventDetail.goal(profile, GoalContext.TAKES_THE_LEAD)
                : EventDetail.shot(profile);
        return event(order, type, side, ZoneRole.ATTACKING_THIRD, participants, detail);
    }

    private SetPiecePreparation preparationOf(MatchEvent event) {
        List<PitchScene> scenes = scenesOf(event);
        SetPiecePreparations preparations = choreographer.preparationsOf(HOME, AWAY, List.of(event), scenes);
        return preparations.of(event).orElseThrow();
    }

    private static PitchPoint inFrameOf(MatchSide side, PitchPoint point) {
        return side == MatchSide.HOME ? point : new PitchPoint(1.0 - point.x(), 1.0 - point.y());
    }

    private List<PitchScene> scenesOf(MatchEvent... events) {
        return choreographer.scenesOf(HOME, AWAY, List.of(events));
    }

    private PitchScene sceneAfterPassBy(MatchSide side, ZoneRole zone, int receiverIndex) {
        MatchEvent pass = pass(1, side, zone, FIRST_MIDFIELDER, receiverIndex);
        return scenesOf(pass).get(1);
    }

    private static List<PlayerSpot> playersOf(PitchScene scene, MatchSide side) {
        return scene.players().stream()
                .filter(spot -> spot.player().side() == side)
                .toList();
    }

    private static FieldPlayer closestOutfieldPlayer(PitchScene scene, MatchSide side, PitchPoint ball) {
        FieldPlayer goalkeeper = fieldPlayer(side, GOALKEEPER);
        return playersOf(scene, side).stream()
                .filter(spot -> !spot.player().equals(goalkeeper))
                .min(Comparator.comparingDouble(spot -> distanceInMetres(spot.position(), ball)))
                .orElseThrow()
                .player();
    }

    private static double distanceInMetres(PitchPoint point, PitchPoint ball) {
        return Math.hypot((point.x() - ball.x()) * 68.0, (point.y() - ball.y()) * 105.0);
    }

    private static void assertOpponentBesideBall(PitchScene scene, FieldPlayer opponent, MatchSide referenceSide) {
        PitchPoint position = positionOf(scene, opponent);
        double direction = referenceSide == MatchSide.HOME ? 1.0 : -1.0;
        double expectedX = scene.ball().x() + direction * CONFIG.opponentBesideBall().lateral();
        double expectedY = scene.ball().y() + direction * CONFIG.opponentBesideBall().ahead();
        assertThat(position.x()).isCloseTo(expectedX, within(TOLERANCE));
        assertThat(position.y()).isCloseTo(expectedY, within(TOLERANCE));
    }

    private static void assertOnlyPlayerMoved(PitchScene before, PitchScene after, FieldPlayer moved) {
        assertThat(positionOf(after, moved)).isNotEqualTo(positionOf(before, moved));
        List<PlayerSpot> unchanged = before.players().stream()
                .filter(spot -> !spot.player().equals(moved))
                .toList();
        assertThat(after.players()).filteredOn(spot -> !spot.player().equals(moved))
                .containsExactlyElementsOf(unchanged);
    }

    private static List<PitchPoint> midfieldersOf(PitchScene scene, MatchSide side) {
        return pointsOf(scene, side, FIRST_MIDFIELDER, LAST_MIDFIELDER);
    }

    private static List<PitchPoint> defendersOf(PitchScene scene, MatchSide side) {
        return pointsOf(scene, side, FIRST_DEFENDER, LAST_DEFENDER);
    }

    private static List<PitchPoint> pointsOf(PitchScene scene, MatchSide side, int firstIndex, int lastIndex) {
        return IntStream.rangeClosed(firstIndex, lastIndex)
                .mapToObj(index -> positionOf(scene, fieldPlayer(side, index)))
                .toList();
    }

    private static double averageHeightOf(List<PitchPoint> points) {
        return points.stream().mapToDouble(PitchPoint::y).average().orElseThrow();
    }

    private static double lowestHeightOf(List<PitchPoint> points) {
        return points.stream().mapToDouble(PitchPoint::y).min().orElseThrow();
    }

    private static double highestHeightOf(List<PitchPoint> points) {
        return points.stream().mapToDouble(PitchPoint::y).max().orElseThrow();
    }

    private static double widthOf(List<PitchPoint> points) {
        double leftmost = points.stream().mapToDouble(PitchPoint::x).min().orElseThrow();
        double rightmost = points.stream().mapToDouble(PitchPoint::x).max().orElseThrow();
        return rightmost - leftmost;
    }

    private static PitchPoint positionOf(PitchScene scene, FieldPlayer player) {
        return scene.positionOf(player).orElseThrow();
    }

    private static Team teamOf(MatchSide side) {
        return side == MatchSide.HOME ? HOME : AWAY;
    }

    private static Player player(MatchSide side, int index) {
        return teamOf(side).starters().get(index);
    }

    private static FieldPlayer fieldPlayer(MatchSide side, int index) {
        return new FieldPlayer(player(side, index), side);
    }

    private static MatchEvent pass(int order, MatchSide side, ZoneRole zone, int passerIndex, int receiverIndex) {
        Participants participants = Participants.of(player(side, passerIndex), side);
        EventDetail detail = EventDetail.pass(player(side, receiverIndex), side);
        return event(order, EventType.PASS_COMPLETED, side, zone, participants, detail);
    }

    private static MatchEvent playedBy(int order, EventType type, MatchSide side, ZoneRole zone, int index) {
        Participants participants = Participants.of(player(side, index), side);
        return event(order, type, side, zone, participants);
    }

    private static MatchEvent foul(int order, MatchSide fouledSide) {
        MatchSide foulerSide = fouledSide.opposite();
        Participants participants = Participants.of(player(foulerSide, FIRST_DEFENDER), foulerSide,
                player(fouledSide, FIRST_MIDFIELDER), fouledSide);
        EventDetail detail = EventDetail.foul(FoulSeverity.LIGHT, false);
        return event(order, EventType.FOUL, fouledSide, ZoneRole.MIDFIELD, participants, detail);
    }

    private static MatchEvent shot(int order, EventType type, MatchSide shooterSide, int shooterIndex,
            MatchSide otherSide, int otherIndex) {
        Participants participants = Participants.of(player(shooterSide, shooterIndex), shooterSide,
                player(otherSide, otherIndex), otherSide);
        return event(order, type, shooterSide.opposite(), ZoneRole.OWN_BOX, participants);
    }

    private static MatchEvent substitution(int order, Player leaving, Player entering, Role sector) {
        Participants participants = Participants.of(leaving, MatchSide.HOME, entering, MatchSide.HOME);
        EventDetail detail = EventDetail.lineupChange(sector, ChangeReason.MANAGER_DECISION, DEPLOYMENT, DEPLOYMENT);
        return event(order, EventType.SUBSTITUTION, MatchSide.HOME, ZoneRole.MIDFIELD, participants, detail);
    }

    private static MatchEvent move(int order, Player player, Role sector) {
        MatchSide side = sideOf(player);
        Participants participants = Participants.of(player, side);
        EventDetail detail = EventDetail.lineupChange(sector, ChangeReason.MANAGER_DECISION, DEPLOYMENT, DEPLOYMENT);
        return event(order, EventType.PLAYER_MOVED, side, ZoneRole.MIDFIELD, participants, detail);
    }

    private static MatchEvent removal(int order, EventType type, MatchSide side, int index) {
        Participants participants = Participants.of(player(side, index), side);
        EventDetail detail = removalDetailOf(type);
        return event(order, type, side, ZoneRole.MIDFIELD, participants, detail);
    }

    private static EventDetail removalDetailOf(EventType type) {
        if (type == EventType.INJURY) {
            return EventDetail.injury(InjurySeverity.LIGHT, InjuryOrigin.CHANCE, DEPLOYMENT);
        }
        return EventDetail.playerRemoved(DEPLOYMENT);
    }

    private static MatchSide sideOf(Player player) {
        return HOME.starters().contains(player) ? MatchSide.HOME : MatchSide.AWAY;
    }

    private static MatchEvent event(int order, EventType type, MatchSide ballSide, ZoneRole zone,
            Participants participants) {
        return event(order, type, ballSide, zone, participants, EventDetail.none());
    }

    private static MatchEvent event(int order, EventType type, MatchSide ballSide, ZoneRole zone,
            Participants participants, EventDetail detail) {
        BallPosition ball = new BallPosition(ballSide, zone);
        MatchTime time = NarrationEvents.firstHalf(order * 10);
        return new MatchEvent(order, time, type, ballSide, zone, ball, PlayPhase.BUILD_UP, participants, 10, detail);
    }

    private static Team buildTeam(String prefix) {
        return buildTeam(prefix, 4, 4, 2);
    }

    private static Team buildTeam(String prefix, int defenders, int midfielders, int forwards) {
        List<Player> starters = new ArrayList<>();
        starters.add(NarrationEvents.player(prefix + " GK", Role.GOALKEEPER));
        for (int number = 1; number <= defenders; number++) {
            starters.add(NarrationEvents.player(prefix + " D" + number, Role.DEFENDER));
        }
        for (int number = 1; number <= midfielders; number++) {
            starters.add(NarrationEvents.player(prefix + " M" + number, Role.MIDFIELDER));
        }
        for (int number = 1; number <= forwards; number++) {
            starters.add(NarrationEvents.player(prefix + " F" + number, Role.FORWARD));
        }
        return new Team(prefix + " team", PlayStyle.BALANCED, starters, List.of());
    }
}

package org.tasktelemetry.matchsimulator.narration.highlights;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.AWAY_DEFENDER;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.AWAY_FORWARD;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.AWAY_GOALKEEPER;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.HOME_FORWARD;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.HOME_MIDFIELDER;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.OPENING_SETUPS;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.TEAM_NAMES;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.firstHalf;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.secondHalf;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.FatigueBand;
import org.tasktelemetry.matchsimulator.engine.event.FoulSeverity;
import org.tasktelemetry.matchsimulator.engine.event.GoalContext;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.event.SaveQuality;
import org.tasktelemetry.matchsimulator.engine.event.ShotKind;
import org.tasktelemetry.matchsimulator.engine.event.ShotQuality;
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.message.UserMessages;
import org.tasktelemetry.matchsimulator.narration.BallMark;
import org.tasktelemetry.matchsimulator.narration.ChronicleMode;
import org.tasktelemetry.matchsimulator.narration.NarrationEvents;
import org.tasktelemetry.matchsimulator.narration.Narrator;
import org.tasktelemetry.matchsimulator.narration.PitchDrawing;
import org.tasktelemetry.matchsimulator.narration.PitchView;
import org.tasktelemetry.matchsimulator.narration.field.PitchPoint;
import org.tasktelemetry.matchsimulator.narration.field.PitchScene;

class HighlightsNarratorTest {

    private static final String GOAL_MARKER = "*** ";
    private static final String CONTEXT_INDENT = "    ";
    private static final int SENTENCE_LINE = 1;

    private final HighlightsNarrator narrator = HighlightsNarrator.italian();
    private final NarrationEvents fixture = new NarrationEvents();

    @Test
    void aFrameIsTheFieldLineWithTheScoreAfterTheEventThenASpaceAndTheMinute() {
        MatchEvent pass = fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        MatchEvent goal = fixture.addGoal(firstHalf(600), MatchSide.HOME, HOME_FORWARD, GoalContext.TAKES_THE_LEAD);
        MatchEvent late = fixture.add(secondHalf(2820), EventType.PASS_COMPLETED, MatchSide.HOME, ZoneRole.MIDFIELD,
                NarrationEvents.participantsOf(HOME_MIDFIELDER), EventDetail.none());
        List<MatchEvent> events = fixture.list();

        List<NarratedSegment> segments = narrator.narrate(frames(events), events, TEAM_NAMES, OPENING_SETUPS);

        assertThat(segments).containsExactly(
                new NarratedSegment.Frame("    Aquile 4-4-2 equ. |__>__| 4-4-2 equ. Lupi (0 - 0) " + pass.time().display(),
                        homeViewAt(2, new Score(0, 0), pass)),
                new NarratedSegment.Frame("    Aquile 4-4-2 equ. |____>| 4-4-2 equ. Lupi (1 - 0) " + goal.time().display(),
                        homeViewAt(4, new Score(1, 0), goal)),
                new NarratedSegment.Frame("    Aquile 4-4-2 equ. |__>__| 4-4-2 equ. Lupi (1 - 0) " + late.time().display(),
                        homeViewAt(2, new Score(1, 0), late)));
        assertThat(late.time().display()).isEqualTo("90+2'");
    }

    @Test
    void everyLineOfAnEventThatIsNotAGoalIsTheLineOfTheFullChronicle() {
        List<MatchEvent> events = matchWithManyKindsOfEvents();
        List<String> fullLines = fullSentenceLines(events);

        List<NarratedSegment> segments = narrator.narrate(singleEventStops(events, false), events, TEAM_NAMES, OPENING_SETUPS);

        for (int index = 0; index < events.size(); index++) {
            if (events.get(index).type() != EventType.GOAL) {
                assertThat(linesOf(segments.get(index))).containsExactly(fullLines.get(index));
            }
        }
    }

    @Test
    void theStopOfAChangeOfDeploymentTellsTheModuleChangeInItsOneLine() {
        Deployment before = new Deployment(4, 4, 2);
        Deployment after = new Deployment(4, 3, 3);
        EventDetail detail = EventDetail.lineupChange(Role.FORWARD, ChangeReason.CHASE_GAME, before, after);
        fixture.add(EventType.PLAYER_MOVED, MatchSide.HOME, ZoneRole.MIDFIELD,
                NarrationEvents.participantsOf(HOME_MIDFIELDER), detail);
        List<MatchEvent> events = fixture.list();

        List<NarratedSegment> segments = narrator.narrate(singleEventStops(events, false), events, TEAM_NAMES, OPENING_SETUPS);

        List<String> lines = linesOf(segments.get(0));
        assertThat(lines).hasSize(1);
        assertThat(lines.get(0)).containsAnyOf(" Si passa da 4-4-2 a 4-3-3.",
                " Cambia lo schieramento: da 4-4-2 a 4-3-3.");
    }

    @Test
    void theGoalLineAndTheContextLineHoldExactlyTheTwoVariantsOfTheFullLine() {
        List<MatchEvent> events = matchWithManyKindsOfEvents();
        List<String> fullLines = fullSentenceLines(events);

        List<NarratedSegment> segments = narrator.narrate(singleEventStops(events, true), events, TEAM_NAMES, OPENING_SETUPS);

        List<Integer> goalsWithContext = indexesOfGoalsWithContext(events, segments);
        assertThat(goalsWithContext).hasSize(4);
        for (int index : goalsWithContext) {
            List<String> lines = linesOf(segments.get(index));
            String contextWithoutIndent = lines.get(1).substring(CONTEXT_INDENT.length());
            assertThat(lines.get(0) + " " + contextWithoutIndent).isEqualTo(fullLines.get(index));
        }
    }

    @Test
    void theGoalLineKeepsTheMarkerAndDoesNotCarryTheContext() {
        MatchEvent goal = fixture.addGoal(firstHalf(600), MatchSide.HOME, HOME_FORWARD, GoalContext.TAKES_THE_LEAD);
        List<MatchEvent> events = fixture.list();

        List<NarratedSegment> segments = narrator.narrate(singleEventStops(events, true), events, TEAM_NAMES, OPENING_SETUPS);

        List<NarratedLine> lines = stopLines(segments, 0);
        String minute = goal.time().display();
        assertThat(lines).hasSize(2);
        assertThat(lines.get(0).text()).startsWith(GOAL_MARKER + minute + " ").doesNotContainIgnoringCase("vantaggio");
        assertThat(lines.get(1).text()).startsWith(CONTEXT_INDENT + "Rossi").containsIgnoringCase("vantaggio")
                .doesNotContain(minute);
    }

    @Test
    void aGoalThatExtendsTheLeadOrIsAConsolationHasNoContextLine() {
        fixture.addGoal(firstHalf(600), MatchSide.HOME, HOME_MIDFIELDER, GoalContext.EXTENDS_THE_LEAD);
        fixture.addGoal(firstHalf(1200), MatchSide.AWAY, AWAY_DEFENDER, GoalContext.CONSOLATION);
        List<MatchEvent> events = fixture.list();

        List<NarratedSegment> segments = narrator.narrate(singleEventStops(events, true), events, TEAM_NAMES, OPENING_SETUPS);

        assertThat(stopLines(segments, 0)).hasSize(1);
        assertThat(stopLines(segments, 1)).hasSize(1);
    }

    @Test
    void eachLineCarriesTheKindOfPauseThatTheStopAndTheEventCall() {
        fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        fixture.addGoal(firstHalf(600), MatchSide.HOME, HOME_FORWARD, GoalContext.TAKES_THE_LEAD);
        fixture.add(EventType.KICK_OFF_AFTER_GOAL, MatchSide.AWAY, ZoneRole.MIDFIELD, Participants.nobody(),
                EventDetail.none());
        List<MatchEvent> events = fixture.list();
        HighlightSegment withoutChance = new HighlightSegment.Stop(events.subList(0, 1), false);
        HighlightSegment withChance = new HighlightSegment.Stop(events.subList(1, 3), true);

        List<NarratedSegment> segments = narrator.narrate(List.of(withoutChance, withChance), events, TEAM_NAMES, OPENING_SETUPS);

        assertThat(pausesOf(stopLines(segments, 0))).containsExactly(LinePause.EVENT_LINE);
        assertThat(pausesOf(stopLines(segments, 1))).containsExactly(LinePause.GOAL_LINE,
                LinePause.GOAL_CONTEXT_LINE, LinePause.CHANCE_LINE);
        assertThat(((NarratedSegment.Stop) segments.get(1)).containsChance()).isTrue();
    }

    @Test
    void aGoalInAStopWithoutAChanceKeepsTheGoalAndContextPausesAndIsNotAChance() {
        fixture.addGoal(firstHalf(600), MatchSide.HOME, HOME_FORWARD, GoalContext.TAKES_THE_LEAD);
        List<MatchEvent> events = fixture.list();

        List<NarratedSegment> segments = narrator.narrate(singleEventStops(events, false), events, TEAM_NAMES, OPENING_SETUPS);

        assertThat(pausesOf(stopLines(segments, 0))).containsExactly(LinePause.GOAL_LINE,
                LinePause.GOAL_CONTEXT_LINE);
        assertThat(((NarratedSegment.Stop) segments.get(0)).containsChance()).isFalse();
    }

    @Test
    void theViewOfEachSegmentAndLineIsTheOneTheFieldLineIsDrawnFrom() {
        MatchEvent pass = fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        fixture.addGoal(firstHalf(600), MatchSide.HOME, HOME_FORWARD, GoalContext.TAKES_THE_LEAD);
        List<MatchEvent> events = fixture.list();
        List<HighlightSegment> segments = List.of(new HighlightSegment.Frame(pass),
                new HighlightSegment.Stop(events, true));

        List<NarratedSegment> narrated = narrator.narrate(segments, events, TEAM_NAMES, OPENING_SETUPS);

        NarratedSegment.Frame frame = (NarratedSegment.Frame) narrated.get(0);
        NarratedSegment.Stop stop = (NarratedSegment.Stop) narrated.get(1);
        assertThat(frame.line()).isEqualTo(drawn(frame.view()));
        assertThat(stop.fieldLine()).isEqualTo(drawn(stop.view()));
        for (NarratedLine line : stop.lines()) {
            assertThat(line.fieldLine()).isEqualTo(drawn(line.view()));
        }
        assertThat(stop.view()).isEqualTo(homeViewAt(2, new Score(0, 0), pass));
        assertThat(stop.lines().get(1).view().score()).isEqualTo(new Score(1, 0));
        assertThat(stop.lines().get(1).view().column()).isEqualTo(stop.view().column());
        assertThat(stop.lines().get(1).view().ball()).isEqualTo(BallMark.MOVING_RIGHT);
    }

    @Test
    void aStopCarriesTheFieldLineOfItsFirstEventWithTheScoreAfterThatEvent() {
        MatchEvent pass = fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        fixture.addGoal(firstHalf(600), MatchSide.HOME, HOME_FORWARD, GoalContext.TAKES_THE_LEAD);
        List<MatchEvent> events = fixture.list();
        HighlightSegment stop = new HighlightSegment.Stop(events, true);

        List<NarratedSegment> segments = narrator.narrate(List.of(stop), events, TEAM_NAMES, OPENING_SETUPS);

        NarratedSegment.Stop narratedStop = (NarratedSegment.Stop) segments.get(0);
        assertThat(narratedStop.fieldLine()).isEqualTo("    Aquile 4-4-2 equ. |__>__| 4-4-2 equ. Lupi (0 - 0) " + pass.time().display());
    }

    @Test
    void insideAStopTheBallAndMinuteStayOnTheFirstEventAndTheScoreFollowsTheEventOfEachLine() {
        MatchEvent pass = fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        fixture.addGoal(firstHalf(600), MatchSide.HOME, HOME_FORWARD, GoalContext.TAKES_THE_LEAD);
        fixture.add(EventType.KICK_OFF_AFTER_GOAL, MatchSide.AWAY, ZoneRole.MIDFIELD, Participants.nobody(),
                EventDetail.none());
        List<MatchEvent> events = fixture.list();
        HighlightSegment stop = new HighlightSegment.Stop(events, true);

        List<NarratedSegment> segments = narrator.narrate(List.of(stop), events, TEAM_NAMES, OPENING_SETUPS);

        String minute = pass.time().display();
        List<String> fieldLines = stopLines(segments, 0).stream()
                .map(NarratedLine::fieldLine)
                .toList();
        assertThat(fieldLines).containsExactly(
                "    Aquile 4-4-2 equ. |__>__| 4-4-2 equ. Lupi (0 - 0) " + minute,
                "    Aquile 4-4-2 equ. |__>__| 4-4-2 equ. Lupi (1 - 0) " + minute,
                "    Aquile 4-4-2 equ. |__>__| 4-4-2 equ. Lupi (1 - 0) " + minute,
                "    Aquile 4-4-2 equ. |__>__| 4-4-2 equ. Lupi (1 - 0) " + minute);
        assertThat(((NarratedSegment.Stop) segments.get(0)).fieldLine())
                .isEqualTo("    Aquile 4-4-2 equ. |__>__| 4-4-2 equ. Lupi (0 - 0) " + minute);
    }

    @Test
    void aStopThatStartsWithATiredPlayerIsDrawnFromTheFirstEventThatIsNotATiredPlayer() {
        fixture.addTired(MatchSide.AWAY, AWAY_DEFENDER, FatigueBand.TIRED);
        MatchEvent pass = fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        fixture.add(EventType.SHOT_OFF_TARGET, MatchSide.HOME, ZoneRole.OPPONENT_BOX,
                NarrationEvents.participantsOf(HOME_FORWARD),
                EventDetail.shot(NarrationEvents.shotProfile(ShotKind.FOOT, ShotQuality.HALF_CHANCE)));
        List<MatchEvent> events = fixture.list();
        HighlightSegment stop = new HighlightSegment.Stop(events, true);

        List<NarratedSegment> segments = narrator.narrate(List.of(stop), events, TEAM_NAMES, OPENING_SETUPS);

        String expectedFieldLine = "    Aquile 4-4-2 equ. |__>__| 4-4-2 equ. Lupi (0 - 0) " + pass.time().display();
        assertThat(((NarratedSegment.Stop) segments.get(0)).fieldLine()).isEqualTo(expectedFieldLine);
        assertThat(stopLines(segments, 0)).hasSize(4)
                .allSatisfy(line -> assertThat(line.fieldLine()).isEqualTo(expectedFieldLine));
    }

    @Test
    void aFoulAndItsCardPrecededByATiredPlayerAreDrawnFromTheFoul() {
        fixture.addTired(MatchSide.AWAY, AWAY_DEFENDER, FatigueBand.TIRED);
        MatchEvent foul = fixture.add(EventType.FOUL, MatchSide.HOME, ZoneRole.MIDFIELD,
                NarrationEvents.participantsOf(AWAY_DEFENDER, HOME_FORWARD),
                EventDetail.foul(FoulSeverity.LIGHT, false));
        fixture.add(EventType.YELLOW_CARD, MatchSide.AWAY, AWAY_DEFENDER);
        List<MatchEvent> events = fixture.list();
        HighlightSegment stop = new HighlightSegment.Stop(events, false);

        List<NarratedSegment> segments = narrator.narrate(List.of(stop), events, TEAM_NAMES, OPENING_SETUPS);

        String expectedFieldLine = "    Aquile 4-4-2 equ. |__>__| 4-4-2 equ. Lupi (0 - 0) " + foul.time().display();
        assertThat(stopLines(segments, 0)).hasSize(3)
                .allSatisfy(line -> assertThat(line.fieldLine()).isEqualTo(expectedFieldLine));
    }

    @Test
    void aStopMadeOnlyOfATiredPlayerKeepsItsOwnFieldLine() {
        MatchEvent tired = fixture.addTired(MatchSide.HOME, HOME_MIDFIELDER, FatigueBand.TIRED);
        List<MatchEvent> events = fixture.list();
        HighlightSegment stop = new HighlightSegment.Stop(events, false);

        List<NarratedSegment> segments = narrator.narrate(List.of(stop), events, TEAM_NAMES, OPENING_SETUPS);

        String expectedFieldLine = "    Aquile 4-4-2 equ. |__O__| 4-4-2 equ. Lupi (0 - 0) " + tired.time().display();
        assertThat(((NarratedSegment.Stop) segments.get(0)).fieldLine()).isEqualTo(expectedFieldLine);
    }

    @Test
    void aReplayCarriesTheScenesOfTheGlobalIndexOfItsEventsAndNotOfTheirPositionInTheStop() {
        List<MatchEvent> events = matchWithAReplayAfterTwoOtherEvents();
        HighlightSegment replay = new HighlightSegment.ReplayStop(events.subList(2, 6),
                List.of(events.get(3)), 0, 3);

        List<NarratedSegment> segments = narrator.narrate(List.of(replay), events, TEAM_NAMES, OPENING_SETUPS,
                scenesOf(events));

        NarratedSegment.ReplayStop narrated = (NarratedSegment.ReplayStop) segments.get(0);
        assertThat(narrated.openingScene()).isEqualTo(scene(2));
        assertThat(narrated.steps()).extracting(NarratedSegment.ReplayStep::scene)
                .containsExactly(scene(3), scene(4), scene(5), scene(6));
    }

    @Test
    void anEventNotToldInsideAReplayIsAStepWithoutLinesThatMovesInstantly() {
        List<MatchEvent> events = matchWithAReplayAfterTwoOtherEvents();
        HighlightSegment replay = new HighlightSegment.ReplayStop(events.subList(2, 6),
                List.of(events.get(3)), 0, 3);

        List<NarratedSegment> segments = narrator.narrate(List.of(replay), events, TEAM_NAMES, OPENING_SETUPS,
                scenesOf(events));

        NarratedSegment.ReplayStop narrated = (NarratedSegment.ReplayStop) segments.get(0);
        assertThat(narrated.steps()).extracting(NarratedSegment.ReplayStep::isNarrated)
                .containsExactly(true, false, true, true);
        assertThat(narrated.steps()).extracting(NarratedSegment.ReplayStep::movement).containsExactly(
                NarratedSegment.ReplayMovement.PACED, NarratedSegment.ReplayMovement.INSTANT,
                NarratedSegment.ReplayMovement.PACED, NarratedSegment.ReplayMovement.PACED);
    }

    @Test
    void theLinesOfAReplayAreTheLinesOfTheStopsItReplacesInTheSameOrder() {
        List<MatchEvent> events = matchWithAReplayAfterTwoOtherEvents();
        HighlightSegment replay = new HighlightSegment.ReplayStop(events.subList(2, 6),
                List.of(events.get(3)), 0, 3);
        List<HighlightSegment> standard = List.of(new HighlightSegment.Stop(events.subList(2, 3), false),
                new HighlightSegment.Frame(events.get(3)), new HighlightSegment.Stop(events.subList(4, 6), true));

        List<NarratedSegment> replayed = narrator.narrate(List.of(replay), events, TEAM_NAMES, OPENING_SETUPS,
                scenesOf(events));
        List<NarratedSegment> notReplayed = narrator.narrate(standard, events, TEAM_NAMES, OPENING_SETUPS);

        List<String> replayedTexts = ((NarratedSegment.ReplayStop) replayed.get(0)).lines().stream()
                .map(NarratedLine::text)
                .toList();
        List<String> standardTexts = notReplayed.stream()
                .filter(NarratedSegment.Stop.class::isInstance)
                .flatMap(segment -> ((NarratedSegment.Stop) segment).lines().stream())
                .map(NarratedLine::text)
                .toList();
        assertThat(replayedTexts).hasSize(3).containsExactlyElementsOf(standardTexts);
    }

    @Test
    void theLinesBeforeAndAfterTheReplayAreToldOutsideItsSteps() {
        fixture.add(EventType.FOUL, MatchSide.HOME, ZoneRole.MIDFIELD,
                NarrationEvents.participantsOf(AWAY_DEFENDER, HOME_FORWARD),
                EventDetail.foul(FoulSeverity.LIGHT, false));
        fixture.add(EventType.YELLOW_CARD, MatchSide.AWAY, AWAY_DEFENDER);
        fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        addSavedShot();
        fixture.add(EventType.CORNER_KICK, MatchSide.HOME, ZoneRole.OPPONENT_BOX,
                NarrationEvents.participantsOf(HOME_MIDFIELDER), EventDetail.none());
        List<MatchEvent> events = fixture.list();
        HighlightSegment replay = new HighlightSegment.ReplayStop(events, List.of(), 2, 4);

        List<NarratedSegment> segments = narrator.narrate(List.of(replay), events, TEAM_NAMES, OPENING_SETUPS,
                scenesOf(events));

        NarratedSegment.ReplayStop narrated = (NarratedSegment.ReplayStop) segments.get(0);
        assertThat(narrated.linesBefore()).hasSize(2);
        assertThat(narrated.steps()).extracting(step -> step.lines().size()).containsExactly(1, 1, 1);
        assertThat(narrated.linesAfter()).hasSize(1);
        assertThat(narrated.lines()).hasSize(6);
        assertThat(pausesOf(narrated.lines())).containsOnly(LinePause.CHANCE_LINE);
        assertThat(narrated.openingScene()).isEqualTo(scene(2));
    }

    @Test
    void aGoalInsideAReplayHasItsContextLineAndTheKickOffAfterItMovesNormally() {
        fixture.addGoal(firstHalf(600), MatchSide.HOME, HOME_FORWARD, GoalContext.TAKES_THE_LEAD);
        fixture.add(EventType.KICK_OFF_AFTER_GOAL, MatchSide.AWAY, ZoneRole.MIDFIELD, Participants.nobody(),
                EventDetail.none());
        fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        addSavedShot();
        List<MatchEvent> events = fixture.list();
        HighlightSegment replay = new HighlightSegment.ReplayStop(events, List.of(), 0, 3);

        List<NarratedSegment> segments = narrator.narrate(List.of(replay), events, TEAM_NAMES, OPENING_SETUPS,
                scenesOf(events));

        NarratedSegment.ReplayStop narrated = (NarratedSegment.ReplayStop) segments.get(0);
        assertThat(pausesOf(narrated.steps().get(0).lines())).containsExactly(LinePause.GOAL_LINE,
                LinePause.GOAL_CONTEXT_LINE);
        assertThat(narrated.steps().get(1).movement()).isEqualTo(NarratedSegment.ReplayMovement.PACED);
        assertThat(narrated.steps().get(1).lines()).hasSize(1);
    }

    @Test
    void theGoalLineOfAReplayStepCarriesTheScoreBeforeTheGoalAndTheStepCarriesTheScoreAfterIt() {
        MatchEvent goal = fixture.addGoal(firstHalf(600), MatchSide.HOME, HOME_FORWARD, GoalContext.TAKES_THE_LEAD);
        fixture.add(EventType.KICK_OFF_AFTER_GOAL, MatchSide.AWAY, ZoneRole.MIDFIELD, Participants.nobody(),
                EventDetail.none());
        List<MatchEvent> events = fixture.list();
        HighlightSegment replay = new HighlightSegment.ReplayStop(events, List.of(), 0, 1);

        List<NarratedSegment> segments = narrator.narrate(List.of(replay), events, TEAM_NAMES, OPENING_SETUPS,
                scenesOf(events));

        NarratedSegment.ReplayStep goalStep = ((NarratedSegment.ReplayStop) segments.get(0)).steps().get(0);
        PitchView viewBefore = homeViewAt(4, new Score(0, 0), goal);
        PitchView viewAfter = homeViewAt(4, new Score(1, 0), goal);
        assertThat(goalStep.lines()).isNotEmpty()
                .allSatisfy(line -> assertThat(line.pause()).isIn(LinePause.GOAL_LINE, LinePause.GOAL_CONTEXT_LINE));
        assertThat(goalStep.lines().get(0).view()).isEqualTo(viewBefore);
        assertThat(goalStep.lines().get(0).fieldLine()).isEqualTo(drawn(viewBefore));
        assertThat(goalStep.lines().get(1).view()).isEqualTo(viewAfter);
        assertThat(goalStep.hasScoreUpdate()).isTrue();
        assertThat(goalStep.closingScoreUpdate())
                .isEqualTo(new NarratedSegment.ScoreUpdate(drawn(viewAfter), viewAfter));
    }

    @Test
    void aReplayStepThatIsNotAGoalKeepsItsViewAndHasNoScoreUpdate() {
        fixture.addGoal(firstHalf(600), MatchSide.HOME, HOME_FORWARD, GoalContext.TAKES_THE_LEAD);
        MatchEvent pass = fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        List<MatchEvent> events = fixture.list();
        HighlightSegment replay = new HighlightSegment.ReplayStop(events, List.of(), 0, 1);

        List<NarratedSegment> segments = narrator.narrate(List.of(replay), events, TEAM_NAMES, OPENING_SETUPS,
                scenesOf(events));

        NarratedSegment.ReplayStep passStep = ((NarratedSegment.ReplayStop) segments.get(0)).steps().get(1);
        assertThat(passStep.hasScoreUpdate()).isFalse();
        assertThat(passStep.lines().get(0).view().score()).isEqualTo(new Score(1, 0));
        assertThat(passStep.lines().get(0).view().time()).isEqualTo(pass.time());
    }

    @Test
    void theGoalLinesOutsideAReplayStepKeepTheScoreAfterTheGoal() {
        MatchEvent goal = fixture.addGoal(firstHalf(600), MatchSide.HOME, HOME_FORWARD, GoalContext.TAKES_THE_LEAD);
        List<MatchEvent> events = fixture.list();
        HighlightSegment stop = new HighlightSegment.Stop(events, true);

        List<NarratedSegment> segments = narrator.narrate(List.of(stop), events, TEAM_NAMES, OPENING_SETUPS);

        assertThat(stopLines(segments, 0)).isNotEmpty().allSatisfy(
                line -> assertThat(line.view()).isEqualTo(homeViewAt(4, new Score(1, 0), goal)));
    }

    @Test
    void cardsSubstitutionsAndStateChangesInsideAReplayMoveInstantlyAndTheirLineIsToldAnyway() {
        fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        fixture.add(EventType.YELLOW_CARD, MatchSide.AWAY, AWAY_DEFENDER);
        Deployment deployment = new Deployment(4, 4, 2);
        EventDetail detail = EventDetail.lineupChange(Role.MIDFIELDER, ChangeReason.MANAGER_DECISION, deployment,
                deployment);
        fixture.add(EventType.SUBSTITUTION, MatchSide.HOME, ZoneRole.MIDFIELD,
                NarrationEvents.participantsOf(HOME_MIDFIELDER, NarrationEvents.HOME_BENCH), detail);
        fixture.addTired(MatchSide.HOME, HOME_MIDFIELDER, FatigueBand.EXHAUSTED);
        addSavedShot();
        List<MatchEvent> events = fixture.list();
        HighlightSegment replay = new HighlightSegment.ReplayStop(events, List.of(), 0, 4);

        List<NarratedSegment> segments = narrator.narrate(List.of(replay), events, TEAM_NAMES, OPENING_SETUPS,
                scenesOf(events));

        NarratedSegment.ReplayStop narrated = (NarratedSegment.ReplayStop) segments.get(0);
        assertThat(narrated.steps()).extracting(NarratedSegment.ReplayStep::movement).containsExactly(
                NarratedSegment.ReplayMovement.PACED, NarratedSegment.ReplayMovement.INSTANT,
                NarratedSegment.ReplayMovement.INSTANT, NarratedSegment.ReplayMovement.INSTANT,
                NarratedSegment.ReplayMovement.PACED);
        assertThat(narrated.steps()).allSatisfy(step -> assertThat(step.isNarrated()).isTrue());
    }

    @Test
    void theLinesInsideAReplayAreDrawnFromTheirOwnEvent() {
        List<MatchEvent> events = matchWithAReplayAfterTwoOtherEvents();
        HighlightSegment replay = new HighlightSegment.ReplayStop(events.subList(2, 6),
                List.of(events.get(3)), 0, 3);

        List<NarratedSegment> segments = narrator.narrate(List.of(replay), events, TEAM_NAMES, OPENING_SETUPS,
                scenesOf(events));

        NarratedSegment.ReplayStop narrated = (NarratedSegment.ReplayStop) segments.get(0);
        PitchView recoveryView = narrated.steps().get(0).lines().get(0).view();
        PitchView shotView = narrated.steps().get(3).lines().get(0).view();
        assertThat(recoveryView.column()).isEqualTo(2);
        assertThat(shotView.column()).isEqualTo(4);
        assertThat(narrated.steps().get(3).lines().get(0).fieldLine()).isEqualTo(drawn(shotView));
    }

    @Test
    void aReplayNeedsTheScenesOfTheWholeMatch() {
        List<MatchEvent> events = matchWithAReplayAfterTwoOtherEvents();
        List<HighlightSegment> replay = List.of(new HighlightSegment.ReplayStop(events.subList(2, 6),
                List.of(events.get(3)), 0, 3));
        List<PitchScene> missingTheLastScene = scenesOf(events).subList(0, events.size());

        assertThatThrownBy(() -> narrator.narrate(replay, events, TEAM_NAMES, OPENING_SETUPS))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> narrator.narrate(replay, events, TEAM_NAMES, OPENING_SETUPS, missingTheLastScene))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("one before the first event");
    }

    @Test
    void theSegmentsWithoutReplayAreNarratedTheSameWhateverTheScenesGiven() {
        List<MatchEvent> events = matchWithManyKindsOfEvents();
        List<HighlightSegment> stops = singleEventStops(events, false);

        List<NarratedSegment> withoutScenes = narrator.narrate(stops, events, TEAM_NAMES, OPENING_SETUPS);
        List<NarratedSegment> withScenes = narrator.narrate(stops, events, TEAM_NAMES, OPENING_SETUPS,
                scenesOf(events));

        assertThat(withScenes).isEqualTo(withoutScenes);
    }

    @Test
    void aReplayStopRejectsAReplayOutsideItsEventsOrWithoutEvents() {
        List<MatchEvent> events = matchWithAReplayAfterTwoOtherEvents();

        assertThatThrownBy(() -> new HighlightSegment.ReplayStop(events, List.of(), 3, 6))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new HighlightSegment.ReplayStop(events, List.of(), 4, 3))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new HighlightSegment.ReplayStop(List.of(), List.of(), 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private List<MatchEvent> matchWithManyKindsOfEvents() {
        fixture.add(EventType.KICK_OFF, MatchSide.HOME, ZoneRole.MIDFIELD, Participants.nobody(), EventDetail.none());
        fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        fixture.add(EventType.SHOT_SAVED, MatchSide.HOME, ZoneRole.OPPONENT_BOX,
                NarrationEvents.participantsOf(HOME_FORWARD, AWAY_GOALKEEPER),
                EventDetail.save(NarrationEvents.shotProfile(ShotKind.FOOT, ShotQuality.HALF_CHANCE),
                        SaveQuality.ROUTINE));
        fixture.addGoal(firstHalf(600), MatchSide.HOME, HOME_FORWARD, GoalContext.TAKES_THE_LEAD);
        fixture.add(EventType.INTERCEPTION, MatchSide.HOME, AWAY_DEFENDER);
        fixture.addGoal(firstHalf(900), MatchSide.AWAY, AWAY_FORWARD, GoalContext.EQUALISER);
        fixture.addGoal(firstHalf(1200), MatchSide.HOME, HOME_FORWARD, GoalContext.TAKES_THE_LEAD);
        fixture.addGoal(secondHalf(300), MatchSide.HOME, HOME_FORWARD, GoalContext.EXTENDS_THE_LEAD);
        fixture.addGoal(secondHalf(600), MatchSide.HOME, HOME_MIDFIELDER, GoalContext.EXTENDS_THE_LEAD);
        fixture.addGoal(secondHalf(900), MatchSide.AWAY, AWAY_DEFENDER, GoalContext.CONSOLATION);
        return fixture.list();
    }

    private List<MatchEvent> matchWithAReplayAfterTwoOtherEvents() {
        fixture.add(EventType.KICK_OFF, MatchSide.HOME, ZoneRole.MIDFIELD, Participants.nobody(), EventDetail.none());
        fixture.add(EventType.PASS_COMPLETED, MatchSide.AWAY, AWAY_DEFENDER);
        fixture.add(EventType.INTERCEPTION, MatchSide.HOME, ZoneRole.MIDFIELD,
                NarrationEvents.participantsOf(HOME_MIDFIELDER), EventDetail.none());
        fixture.addTired(MatchSide.HOME, HOME_MIDFIELDER, FatigueBand.TIRED);
        fixture.add(EventType.PASS_COMPLETED, MatchSide.HOME, HOME_MIDFIELDER);
        addSavedShot();
        return fixture.list();
    }

    private void addSavedShot() {
        EventDetail detail = EventDetail.save(NarrationEvents.shotProfile(ShotKind.FOOT, ShotQuality.HALF_CHANCE),
                SaveQuality.ROUTINE);
        fixture.add(EventType.SHOT_SAVED, MatchSide.HOME, ZoneRole.OPPONENT_BOX,
                NarrationEvents.participantsOf(HOME_FORWARD, AWAY_GOALKEEPER), detail);
    }

    private List<PitchScene> scenesOf(List<MatchEvent> events) {
        return IntStream.rangeClosed(0, events.size())
                .mapToObj(HighlightsNarratorTest::scene)
                .toList();
    }

    private static PitchScene scene(int index) {
        PitchPoint ball = new PitchPoint(index / 100.0, 0.5);
        return new PitchScene(List.of(), ball, Optional.empty());
    }

    private List<Integer> indexesOfGoalsWithContext(List<MatchEvent> events, List<NarratedSegment> segments) {
        return IntStream.range(0, events.size())
                .filter(index -> events.get(index).type() == EventType.GOAL)
                .filter(index -> linesOf(segments.get(index)).size() == 2)
                .boxed()
                .toList();
    }

    private List<String> fullSentenceLines(List<MatchEvent> events) {
        return Narrator.italian().narrate(events, TEAM_NAMES, OPENING_SETUPS, ChronicleMode.FULL).stream()
                .map(block -> block.get(SENTENCE_LINE))
                .toList();
    }

    private PitchView homeViewAt(int column, Score score, MatchEvent event) {
        return new PitchView(column, BallMark.MOVING_RIGHT, score, OPENING_SETUPS, event.time());
    }

    private String drawn(PitchView view) {
        PitchDrawing drawing = new PitchDrawing(UserMessages.italian());
        return drawing.draw(view, TEAM_NAMES) + " " + view.time().display();
    }

    private List<HighlightSegment> frames(List<MatchEvent> events) {
        return events.stream()
                .<HighlightSegment>map(HighlightSegment.Frame::new)
                .toList();
    }

    private List<HighlightSegment> singleEventStops(List<MatchEvent> events, boolean containsChance) {
        return events.stream()
                .<HighlightSegment>map(event -> new HighlightSegment.Stop(List.of(event), containsChance))
                .toList();
    }

    private List<NarratedLine> stopLines(List<NarratedSegment> segments, int index) {
        return ((NarratedSegment.Stop) segments.get(index)).lines();
    }

    private List<String> linesOf(NarratedSegment segment) {
        return ((NarratedSegment.Stop) segment).lines().stream()
                .map(NarratedLine::text)
                .toList();
    }

    private List<LinePause> pausesOf(List<NarratedLine> lines) {
        return lines.stream()
                .map(NarratedLine::pause)
                .toList();
    }
}

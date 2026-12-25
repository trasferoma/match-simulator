package org.tasktelemetry.matchsimulator.engine.agents;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.LongStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.config.agents.FoulConfig;
import org.tasktelemetry.matchsimulator.engine.config.agents.RestartConfig;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.ShotProfile;
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason;
import org.tasktelemetry.matchsimulator.engine.motion.PlayerSpot;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;
import org.tasktelemetry.matchsimulator.engine.team.Player;

class AgentMatchRulesTest {

    private static final List<WatchedMatch> MATCHES = new ArrayList<>();
    private static final int SEEDS_TO_SEARCH = 20;

    @BeforeAll
    static void playSomeMatches() {
        for (long seed = 1; seed <= 3; seed++) {
            MATCHES.add(WatchedMatch.of(seed));
        }
    }

    @Test
    void whenACornerIsTakenTheAttackersAreAlreadyInTheBox() {
        int corners = 0;
        int minimumWait = RestartConfig.defaults().waits().corner().minimumSteps();
        for (WatchedMatch match : MATCHES) {
            for (MatchEvent event : match.events()) {
                if (event.type() == EventType.CORNER_KICK) {
                    int taken = match.snapshotIndexOf(event);
                    long inTheBox = match.frame(taken).players().stream()
                            .filter(player -> player.side() == event.side())
                            .filter(AgentMatchRulesTest::isAtTheAttackedBox)
                            .count();

                    assertThat(inTheBox).isGreaterThanOrEqualTo(5);
                    List<WatchedMatch.Snapshot> waiting = match.snapshots().subList(taken - minimumWait, taken);
                    assertThat(waiting).allSatisfy(snapshot -> assertThat(snapshot.frame().stopped()).isTrue());
                    corners++;
                }
            }
        }
        assertThat(corners).isPositive();
    }

    @Test
    void afterAGoalKickOrAFreeKickTheOutcomeOfThePassArrivesAsASetPiece() {
        List<EventType> restarts = List.of(EventType.GOAL_KICK, EventType.FREE_KICK, EventType.OFFSIDE_FREE_KICK);
        int checked = 0;
        for (WatchedMatch match : MATCHES) {
            List<MatchEvent> events = match.events();
            for (MatchEvent restart : events) {
                if (restarts.contains(restart.type())) {
                    MatchEvent outcome = events.stream()
                            .skip(restart.order())
                            .filter(AgentMatchRulesTest::isPassOutcome)
                            .findFirst()
                            .orElseThrow();

                    assertThat(outcome.phase()).isEqualTo(PlayPhase.SET_PIECE);
                    checked++;
                }
            }
        }
        assertThat(checked).isPositive();
    }

    @Test
    void aSecondYellowSendsThePlayerOffAndTooFewPlayersSuspendTheMatch() {
        FoulConfig.Card alwaysYellow = new FoulConfig.Card(1, 0);
        WatchedMatch match = WatchedMatch.of(alwaysFouling(alwaysYellow), 1);
        List<MatchEvent> events = match.events();
        List<MatchEvent> dismissals = events.stream()
                .filter(event -> event.type().isDismissal())
                .toList();

        assertThat(dismissals).isNotEmpty();
        assertThat(dismissals).allSatisfy(dismissal -> {
            Player dismissed = dismissal.participants().primary().orElseThrow();
            List<Player> involvedLater = events.stream()
                    .skip(dismissal.order())
                    .flatMap(AgentMatchRulesTest::playersOf)
                    .toList();
            assertThat(involvedLater).doesNotContain(dismissed);
        });
        assertThat(events.getLast().type()).isEqualTo(EventType.MATCH_SUSPENDED);
        assertThat(match.frame(match.snapshots().size() - 1).players()).hasSize(22 - dismissals.size());
    }

    @Test
    void afterASendingOffPlayGoesOnWithTenAndAnEmptiedSectorIsFilled() {
        WatchedMatch match = firstMatchWithAnEmptiedSector();
        List<MatchEvent> events = match.events();
        MatchEvent first = events.stream()
                .filter(event -> event.type().isDismissal())
                .findFirst()
                .orElseThrow();

        int sentOff = match.snapshotIndexOf(first);
        assertThat(match.frame(sentOff + 1).players()).hasSize(21);
        assertThat(events.stream().skip(first.order()))
                .anyMatch(event -> event.type() == EventType.PASS_COMPLETED)
                .anyMatch(AgentMatchRulesTest::fillsAnEmptiedSector);
    }

    @Test
    void everyPenaltyFoulIsFollowedByThePenaltyShot() {
        FoulConfig.Card never = new FoulConfig.Card(0, 0);
        int penaltiesSeen = 0;
        for (long seed = 1; seed <= SEEDS_TO_SEARCH; seed++) {
            List<MatchEvent> events = WatchedMatch.of(alwaysFouling(never), seed).events();
            List<MatchEvent> penalties = events.stream()
                    .filter(event -> event.detail() instanceof EventDetail.Foul foul && foul.penalty())
                    .toList();

            assertThat(penalties).allSatisfy(foul -> {
                MatchEvent shot = events.stream()
                        .skip(foul.order())
                        .filter(event -> event.type().isShot())
                        .findFirst()
                        .orElseThrow();
                assertThat(profileOf(shot).penalty()).isTrue();
                assertThat(shot.side()).isEqualTo(foul.side());
            });
            penaltiesSeen += penalties.size();
        }
        assertThat(penaltiesSeen).isPositive();
    }

    private static WatchedMatch firstMatchWithAnEmptiedSector() {
        FoulConfig.Card alwaysYellow = new FoulConfig.Card(1, 0);
        FoulConfig fouling = alwaysFouling(alwaysYellow);
        return LongStream.rangeClosed(1, SEEDS_TO_SEARCH)
                .mapToObj(seed -> WatchedMatch.of(fouling, seed))
                .filter(match -> match.events().stream().anyMatch(AgentMatchRulesTest::fillsAnEmptiedSector))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no seed empties a sector"));
    }

    private static boolean fillsAnEmptiedSector(MatchEvent event) {
        return event.detail() instanceof EventDetail.LineupChange change
                && change.reason() == ChangeReason.EMPTIED_SECTOR;
    }

    private static FoulConfig alwaysFouling(FoulConfig.Card card) {
        FoulConfig.Challenge challenge = new FoulConfig.Challenge(1, 1, 1);
        FoulConfig.Tackling tackling = new FoulConfig.Tackling(0, 0, 1, 1);
        FoulConfig.Severity severity = new FoulConfig.Severity(1, 0);
        FoulConfig.Cards cards = new FoulConfig.Cards(card, card, card);
        return new FoulConfig(challenge, tackling, 1, severity, cards);
    }

    private static boolean isAtTheAttackedBox(PlayerSpot player) {
        double depthToGoalLine = player.side() == MatchSide.HOME ? 105 - player.x() : player.x();
        return depthToGoalLine <= 19;
    }

    private static boolean isPassOutcome(MatchEvent event) {
        return switch (event.type()) {
            case PASS_COMPLETED, INTERCEPTION, OFFSIDE, PASS_OUT_OF_PLAY, CROSS_COMPLETED, CROSS_FAILED -> true;
            default -> false;
        };
    }

    private static Stream<Player> playersOf(MatchEvent event) {
        return Stream.concat(event.participants().primary().stream(), event.participants().secondary().stream());
    }

    private static ShotProfile profileOf(MatchEvent shot) {
        return switch (shot.detail()) {
            case EventDetail.Goal goal -> goal.profile();
            case EventDetail.Save save -> save.profile();
            case EventDetail.Shot attempt -> attempt.profile();
            default -> throw new AssertionError("not a shot: " + shot);
        };
    }
}

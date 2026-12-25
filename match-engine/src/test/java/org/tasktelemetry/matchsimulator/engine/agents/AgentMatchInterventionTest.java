package org.tasktelemetry.matchsimulator.engine.agents;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import org.tasktelemetry.matchsimulator.engine.MatchEngine;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.PlayableMatch;
import org.tasktelemetry.matchsimulator.engine.TestTeams;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason;
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention;
import org.tasktelemetry.matchsimulator.engine.intervention.InterventionResult;
import org.tasktelemetry.matchsimulator.engine.intervention.PreviewVerdict;
import org.tasktelemetry.matchsimulator.engine.intervention.RefusalReason;
import org.tasktelemetry.matchsimulator.engine.motion.MotionFrame;
import org.tasktelemetry.matchsimulator.engine.motion.PlayerSpot;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class AgentMatchInterventionTest {

    private static final long SEED = 1;
    private static final long SEED_OF_A_DANGER_WITHOUT_GOALS = 2;
    private static final int STEPS_INTO_THE_HALF = 40;
    private static final double LONGEST_STRIDE = 1.2;

    private static final Team HOME = TestTeams.uniformTeam("home", 70);
    private static final Team AWAY = TestTeams.uniformTeam("away", 70);

    static Stream<Intervention> validInterventions() {
        Intervention move = moveOf(starter(Role.FORWARD, 1), Role.MIDFIELDER);
        List<Intervention.SectorShift> shifts = List.of(
                new Intervention.SectorShift(starter(Role.DEFENDER, 1), Role.MIDFIELDER),
                new Intervention.SectorShift(starter(Role.MIDFIELDER, 1), Role.FORWARD));
        Intervention formation = new Intervention.FormationChange(MatchSide.HOME, shifts,
                ChangeReason.MANAGER_DECISION);
        Intervention substitution = substitutionOf(starter(Role.FORWARD, 2), substitute(Role.FORWARD, 1));
        return Stream.of(substitution, move, formation, styleOf(PlayStyle.ATTACKING));
    }

    @ParameterizedTest
    @MethodSource("validInterventions")
    void anInterventionIsCarriedOutAtOnceWhenTheBallIsHarmless(Intervention intervention) {
        PlayableMatch match = inTheFirstHalf(WatchedMatch.engine().start(HOME, AWAY, SEED));
        int recorded = match.events().size();

        InterventionResult result = match.apply(intervention);

        assertThat(result).isEqualTo(InterventionResult.executed());
        assertThat(match.events().subList(recorded, match.events().size()))
                .isNotEmpty()
                .allSatisfy(event -> assertThat(event.side()).isEqualTo(MatchSide.HOME))
                .allSatisfy(event -> assertThat(event.type()).isEqualTo(typeOf(intervention)));
    }

    @ParameterizedTest
    @EnumSource(value = RefusalReason.class, names = "INTERVENTION_ALREADY_PENDING", mode = EnumSource.Mode.EXCLUDE)
    void anInvalidRequestIsRefusedAsTheCurrentEngineRefusesIt(RefusalReason reason) {
        PlayableMatch agents = WatchedMatch.engine().start(HOME, AWAY, SEED);
        PlayableMatch current = new MatchEngine(EngineConfig.defaults()).start(HOME, AWAY, SEED);
        if (reason != RefusalReason.MATCH_NOT_IN_PLAY) {
            inTheFirstHalf(agents);
            current.step();
        }
        if (reason == RefusalReason.NO_SUBSTITUTIONS_LEFT) {
            useAllTheSubstitutions(agents);
            useAllTheSubstitutions(current);
        }
        Intervention request = requestRefusedFor(reason);
        int recorded = agents.events().size();

        InterventionResult result = agents.apply(request);

        assertThat(result).isEqualTo(InterventionResult.refused(reason));
        assertThat(result).isEqualTo(current.apply(request));
        assertThat(agents.events()).hasSize(recorded);
    }

    @Test
    void anInterventionWaitsForTheEndOfADangerousAction() {
        PlayableMatch match = inTheFirstHalf(
                WatchedMatch.engine().start(HOME, AWAY, SEED_OF_A_DANGER_WITHOUT_GOALS));
        while (!match.isBallLive()) {
            match.step();
        }

        InterventionResult first = match.apply(styleOf(PlayStyle.ATTACKING));
        InterventionResult second = match.apply(styleOf(PlayStyle.DEFENSIVE));
        List<MatchEvent> whileWaiting = match.events();
        while (match.isBallLive()) {
            match.step();
        }

        assertThat(first).isEqualTo(InterventionResult.pending());
        assertThat(second).isEqualTo(InterventionResult.refused(RefusalReason.INTERVENTION_ALREADY_PENDING));
        assertThat(whileWaiting).noneMatch(event -> event.type() == EventType.STYLE_CHANGED);
        assertThat(match.events()).noneMatch(event -> event.type() == EventType.GOAL)
                .anyMatch(event -> event.type() == EventType.STYLE_CHANGED);
    }

    @Test
    void thePreviewForetellsTheOutcomeAndChangesNothing() {
        PlayableMatch match = inTheFirstHalf(WatchedMatch.engine().start(HOME, AWAY, SEED));
        Intervention move = moveOf(starter(Role.FORWARD, 1), Role.MIDFIELDER);
        Intervention emptying = moveOf(starter(Role.FORWARD, 2), Role.MIDFIELDER);
        Intervention substitution = substitutionOf(starter(Role.DEFENDER, 1), substitute(Role.DEFENDER, 1));
        List<Intervention> requests = List.of(move, emptying, substitution);
        int recorded = match.events().size();

        List<PreviewVerdict> verdicts = match.previewInterventions(requests);
        int afterThePreview = match.events().size();
        List<InterventionResult> results = requests.stream().map(match::apply).toList();

        assertThat(afterThePreview).isEqualTo(recorded);
        assertThat(verdicts).containsExactly(PreviewVerdict.accepted(),
                PreviewVerdict.refused(RefusalReason.SECTOR_WOULD_BE_EMPTIED), PreviewVerdict.accepted());
        assertThat(results).containsExactly(InterventionResult.executed(),
                InterventionResult.refused(RefusalReason.SECTOR_WOULD_BE_EMPTIED), InterventionResult.executed());
    }

    @Test
    void aMovedPlayerLinesUpOutOfHisSector() {
        PlayableMatch match = inTheFirstHalf(WatchedMatch.engine().start(HOME, AWAY, SEED));
        Player forward = starter(Role.FORWARD, 1);

        match.apply(moveOf(forward, Role.MIDFIELDER));
        InterventionResult again = match.apply(moveOf(forward, Role.MIDFIELDER));

        EventDetail.LineupChange change = (EventDetail.LineupChange) match.events().getLast().detail();
        assertThat(change.after()).isEqualTo(new Deployment(4, 5, 1));
        assertThat(again).isEqualTo(InterventionResult.refused(RefusalReason.ALREADY_IN_THAT_SECTOR));
    }

    @Test
    void theNewcomerRunsInFromTheTouchlineAndNobodyJumps() {
        List<MotionFrame> frames = new ArrayList<>();
        AgentMatchEngine engine = WatchedMatch.engine().watchedBy(frames::add);
        PlayableMatch match = inTheFirstHalf(engine.start(HOME, AWAY, SEED));
        Player entering = substitute(Role.FORWARD, 1);
        int before = frames.size();

        match.apply(substitutionOf(starter(Role.FORWARD, 2), entering));
        match.apply(moveOf(starter(Role.DEFENDER, 1), Role.FORWARD));
        for (int step = 0; step < STEPS_INTO_THE_HALF; step++) {
            match.step();
        }

        List<MotionFrame> afterwards = frames.subList(before - 1, frames.size());
        List<Double> newcomerWidths = afterwards.stream()
                .flatMap(frame -> frame.players().stream())
                .filter(spot -> spot.player().equals(entering))
                .map(PlayerSpot::y)
                .toList();
        assertThat(newcomerWidths.getFirst()).isLessThan(LONGEST_STRIDE);
        assertThat(newcomerWidths).anyMatch(width -> width > 10);
        for (int index = 1; index < afterwards.size(); index++) {
            assertNobodyJumps(afterwards.get(index - 1), afterwards.get(index));
        }
    }

    private static void assertNobodyJumps(MotionFrame from, MotionFrame to) {
        if (from.period() != to.period()) {
            return;
        }
        for (PlayerSpot after : to.players()) {
            from.players().stream()
                    .filter(spot -> spot.player().equals(after.player()) && spot.side() == after.side())
                    .forEach(spot -> assertThat(Math.hypot(after.x() - spot.x(), after.y() - spot.y()))
                            .isLessThan(LONGEST_STRIDE));
        }
    }

    private static PlayableMatch inTheFirstHalf(PlayableMatch match) {
        for (int step = 0; step < STEPS_INTO_THE_HALF; step++) {
            match.step();
        }
        while (match.isBallLive()) {
            match.step();
        }
        return match;
    }

    private static void useAllTheSubstitutions(PlayableMatch match) {
        match.apply(substitutionOf(starter(Role.DEFENDER, 1), substitute(Role.DEFENDER, 1)));
        match.apply(substitutionOf(starter(Role.DEFENDER, 2), substitute(Role.DEFENDER, 2)));
        match.apply(substitutionOf(starter(Role.MIDFIELDER, 1), substitute(Role.MIDFIELDER, 1)));
        match.apply(substitutionOf(starter(Role.MIDFIELDER, 2), substitute(Role.MIDFIELDER, 2)));
        match.apply(substitutionOf(starter(Role.FORWARD, 1), substitute(Role.FORWARD, 1)));
    }

    private static Intervention requestRefusedFor(RefusalReason reason) {
        Player forward = starter(Role.FORWARD, 1);
        Player keeper = starter(Role.GOALKEEPER, 1);
        Player reserve = substitute(Role.FORWARD, 2);
        return switch (reason) {
            case MATCH_NOT_IN_PLAY, INTERVENTION_ALREADY_PENDING -> styleOf(PlayStyle.ATTACKING);
            case PLAYER_NOT_ON_PITCH -> substitutionOf(substitute(Role.DEFENDER, 1), reserve);
            case SUBSTITUTE_NOT_AVAILABLE -> substitutionOf(forward, starter(Role.FORWARD, 2));
            case NO_SUBSTITUTIONS_LEFT -> substitutionOf(starter(Role.FORWARD, 2), reserve);
            case GOALKEEPER_NOT_COVERED -> substitutionOf(keeper, reserve);
            case GOALKEEPER_CANNOT_MOVE -> moveOf(keeper, Role.DEFENDER);
            case ALREADY_IN_THAT_SECTOR -> moveOf(forward, Role.FORWARD);
            case SECTOR_WOULD_BE_EMPTIED -> new Intervention.FormationChange(MatchSide.HOME,
                    List.of(new Intervention.SectorShift(forward, Role.MIDFIELDER),
                            new Intervention.SectorShift(starter(Role.FORWARD, 2), Role.MIDFIELDER)),
                    ChangeReason.MANAGER_DECISION);
            case STYLE_ALREADY_IN_USE -> styleOf(PlayStyle.BALANCED);
        };
    }

    private static EventType typeOf(Intervention intervention) {
        return switch (intervention) {
            case Intervention.StyleChange ignored -> EventType.STYLE_CHANGED;
            case Intervention.VoluntarySubstitution ignored -> EventType.SUBSTITUTION;
            case Intervention.SectorMove ignored -> EventType.PLAYER_MOVED;
            case Intervention.FormationChange ignored -> EventType.PLAYER_MOVED;
        };
    }

    private static Intervention styleOf(PlayStyle style) {
        return new Intervention.StyleChange(MatchSide.HOME, style, ChangeReason.MANAGER_DECISION);
    }

    private static Intervention moveOf(Player player, Role sector) {
        return new Intervention.SectorMove(MatchSide.HOME, player, sector, ChangeReason.MANAGER_DECISION);
    }

    private static Intervention substitutionOf(Player leaving, Player entering) {
        return new Intervention.VoluntarySubstitution(MatchSide.HOME, leaving, entering,
                ChangeReason.MANAGER_DECISION);
    }

    private static Player starter(Role role, int number) {
        return nth(HOME.starters(), role, number);
    }

    private static Player substitute(Role role, int number) {
        return nth(HOME.bench(), role, number);
    }

    private static Player nth(List<Player> players, Role role, int number) {
        return players.stream()
                .filter(player -> player.role() == role)
                .skip(number - 1)
                .findFirst()
                .orElseThrow();
    }
}

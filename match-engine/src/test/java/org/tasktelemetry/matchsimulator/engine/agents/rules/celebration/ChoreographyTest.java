package org.tasktelemetry.matchsimulator.engine.agents.rules.celebration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.TestTeams;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.config.agents.CelebrationConfig;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class ChoreographyTest {

    private static final double STEP_SECONDS = 0.1;
    private static final double CLOSEST_SPOTS = 0.8;

    private final CelebrationConfig config = CelebrationConfig.defaults();
    private final PitchGeometry geometry = new PitchGeometry(105, 68);
    private final PitchAgents agents = new PitchAgents();

    @ParameterizedTest
    @EnumSource(CelebrationStyle.class)
    void everySpotStaysOnThePitchAndApartHoweverManyMatesJoin(CelebrationStyle style) {
        PitchAgents.Agent scorer = scorerAt(104, 1);
        for (int mates = 0; mates <= config.maxMates(); mates++) {
            Choreography choreography = style.choreographyOn(stageOf(scorer));
            for (int step = 0; step < config.steps(); step++) {
                Formation formation = choreography.formationAt(step, mates);

                assertThat(formation.mates()).hasSize(mates);
                assertOnThePitchAndApart(formation);
            }
        }
    }

    @Test
    void theRoundDanceTurnsAtAConstantDistanceFromItsCentre() {
        Choreography dance = CelebrationStyle.ROUND_DANCE.choreographyOn(stageOf(scorerAt(94, 30)));
        PitchPoint centre = dance.meetingPoint();

        PitchPoint before = dance.formationAt(0, 3).scorer();
        PitchPoint after = dance.formationAt(10, 3).scorer();

        double radius = config.circle().radius();
        assertThat(distance(before, centre)).isCloseTo(radius, within(1e-9));
        assertThat(distance(after, centre)).isCloseTo(radius, within(1e-9));
        double turned = angle(centre, after) - angle(centre, before);
        double expected = config.circle().speed() * 10 * STEP_SECONDS / radius;
        assertThat(StrictMath.IEEEremainder(turned, 2 * Math.PI)).isCloseTo(expected, within(1e-9));
    }

    @Test
    void theMidfieldRunSendsTheScorerToTheCentreOfThePitch() {
        Choreography run = CelebrationStyle.MIDFIELD_RUN.choreographyOn(stageOf(scorerAt(94, 20)));

        Formation formation = run.formationAt(0, 2);

        assertThat(formation.scorer()).isEqualTo(new PitchPoint(52.5, 34));
    }

    @Test
    void aSideStillBehindAlwaysRunsBackToMidfield() {
        PitchAgents.Agent scorer = scorerAt(94, 20);
        ChoreographyPicker picker = picker();
        Score stillBehind = new Score(1, 2);

        for (int goal = 0; goal < 20; goal++) {
            assertThat(picker.pick(scorer, stillBehind)).isInstanceOf(MidfieldRunChoreography.class);
        }
    }

    @Test
    void aSideNotBehindDrawsEveryStyle() {
        PitchAgents.Agent scorer = scorerAt(94, 20);
        ChoreographyPicker picker = picker();
        Score level = new Score(1, 1);
        List<Class<?>> drawn = new ArrayList<>();

        for (int goal = 0; goal < 200; goal++) {
            drawn.add(picker.pick(scorer, level).getClass());
        }

        assertThat(drawn.stream().distinct()).hasSize(CelebrationStyle.values().length);
    }

    private ChoreographyPicker picker() {
        MatchRandom random = new MatchRandom(1);
        return new SeededChoreographyPicker(geometry, config, STEP_SECONDS, random);
    }

    private ChoreographyStage stageOf(PitchAgents.Agent scorer) {
        return new ChoreographyStage(geometry, config, STEP_SECONDS, scorer);
    }

    private PitchAgents.Agent scorerAt(double x, double y) {
        PlayerAttributes attributes = TestTeams.uniform(65);
        Player player = TestTeams.player("scorer", Role.FORWARD, attributes);
        return agents.add(player, MatchSide.HOME, Role.FORWARD, x, y);
    }

    private void assertOnThePitchAndApart(Formation formation) {
        List<PitchPoint> spots = new ArrayList<>(formation.mates());
        spots.add(formation.scorer());
        for (int index = 0; index < spots.size(); index++) {
            PitchPoint spot = spots.get(index);
            assertThat(spot.x()).isBetween(0.0, geometry.length());
            assertThat(spot.y()).isBetween(0.0, geometry.width());
            for (PitchPoint other : spots.subList(index + 1, spots.size())) {
                assertThat(distance(spot, other)).isGreaterThanOrEqualTo(CLOSEST_SPOTS);
            }
        }
    }

    private static double distance(PitchPoint from, PitchPoint to) {
        return PitchGeometry.distance(from.x(), from.y(), to.x(), to.y());
    }

    private static double angle(PitchPoint centre, PitchPoint point) {
        return StrictMath.atan2(point.y() - centre.y(), point.x() - centre.x());
    }
}

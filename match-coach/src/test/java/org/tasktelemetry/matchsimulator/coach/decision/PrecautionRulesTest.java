package org.tasktelemetry.matchsimulator.coach.decision;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.tasktelemetry.matchsimulator.coach.ScenarioEvents;
import org.tasktelemetry.matchsimulator.coach.ScenarioTeams;
import org.tasktelemetry.matchsimulator.coach.config.AssessmentBand;
import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.coach.reading.FatigueReading;
import org.tasktelemetry.matchsimulator.coach.reading.LineupReader;
import org.tasktelemetry.matchsimulator.coach.reading.LineupReading;
import org.tasktelemetry.matchsimulator.coach.reading.PlayedTime;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason;
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class PrecautionRulesTest {

    private static final MatchSide HOME = MatchSide.HOME;
    private static final int MINUTE_OF_THE_DECISION = 70;

    private final CoachConfig config = CoachConfig.defaults();
    private final LineupReader lineupReader = new LineupReader(config.styleScale());
    private final PrecautionRules rules = new PrecautionRules(config.styleScale(), config.resultTiming());

    @ParameterizedTest(name = "lead {0}, minute {1}: enters {2}")
    @CsvSource({"2, 59, false", "2, 60, false", "3, 59, false", "3, 60, true", "5, 90, true"})
    void entersOnlyWithAThreeGoalLeadFromTheSixtiethMinute(int lead, int minute, boolean enters) {
        TeamNow team = teamPlaying(PlayStyle.BALANCED);

        Optional<Intervention> decision = rules.decide(team, lead, minute);

        assertThat(decision.isPresent()).isEqualTo(enters);
        decision.ifPresent(change -> assertThat(change).isEqualTo(enteringPrecaution()));
    }

    @ParameterizedTest
    @EnumSource(value = PlayStyle.class, mode = EnumSource.Mode.EXCLUDE, names = "PRECAUTION")
    void entersDirectlyFromAnyOrdinaryStyleSkippingTheIntermediateSteps(PlayStyle style) {
        TeamNow team = teamPlaying(style);

        Optional<Intervention> decision = rules.decide(team, 3, 60);

        assertThat(decision).contains(enteringPrecaution());
    }

    @Test
    void doesNotEnterAgainWhenAlreadyInPrecaution() {
        TeamNow team = teamPlaying(PlayStyle.PRECAUTION);

        Optional<Intervention> decision = rules.decide(team, 4, 80);

        assertThat(decision).isEmpty();
    }

    @ParameterizedTest(name = "lead {0}: leaves {1}")
    @CsvSource({"3, false", "2, false", "1, true", "0, true", "-2, true"})
    void leavesPrecautionTowardDefensiveOnlyWhenTheLeadFallsBelowTwo(int lead, boolean leaves) {
        TeamNow team = teamPlaying(PlayStyle.PRECAUTION);
        Intervention leaving = new Intervention.StyleChange(HOME, PlayStyle.DEFENSIVE, ChangeReason.PROTECT_LEAD);

        Optional<Intervention> decision = rules.decide(team, lead, MINUTE_OF_THE_DECISION);

        assertThat(decision.isPresent()).isEqualTo(leaves);
        decision.ifPresent(change -> assertThat(change).isEqualTo(leaving));
    }

    @Test
    void withTheLeadGoingFromThreeToTwoToOneAndBackToThreeItEntersOnceStaysLeavesAndEntersAgainOnlyAfterThePause() {
        CoachRun run = CoachRun.of(PlayStyle.BALANCED, AssessmentBand.EVEN, PlayStyle.BALANCED);
        run.playUntil(55);
        run.deliver(run.events().goal(HOME, 56, 0));
        run.deliver(run.events().goal(HOME, 57, 0));
        run.deliver(run.events().goal(HOME, 58, 0));

        run.playUntil(75);

        assertThat(run.decisionMinutes()).containsExactly(60);
        assertThat(run.decisions().get(0).intervention()).isEqualTo(enteringPrecaution());

        Optional<Intervention> atLeadTwo = run.deliver(run.events().goal(MatchSide.AWAY, 76, 0));
        Optional<Intervention> atLeadOne = run.deliver(run.events().goal(MatchSide.AWAY, 77, 0));

        assertThat(atLeadTwo).isEmpty();
        assertThat(atLeadOne).contains(
                new Intervention.StyleChange(HOME, PlayStyle.DEFENSIVE, ChangeReason.PROTECT_LEAD));

        run.deliver(run.events().goal(HOME, 78, 0));
        Optional<Intervention> backToThreeInsideThePause = run.deliver(run.events().goal(HOME, 79, 0));
        run.playUntil(85);

        assertThat(backToThreeInsideThePause).isEmpty();
        assertThat(run.decisions()).hasSize(3);
        assertThat(run.decisions().get(2).intervention()).isEqualTo(enteringPrecaution());
        assertThat(run.decisions().get(2).minute()).isGreaterThan(79);
    }

    private Intervention enteringPrecaution() {
        return new Intervention.StyleChange(HOME, PlayStyle.PRECAUTION, ChangeReason.PROTECT_LEAD);
    }

    private TeamNow teamPlaying(PlayStyle style) {
        Team team = ScenarioTeams.fourFourTwo("Home", style);
        LineupReading lineup = lineupReader.start(team);
        PlayedTime now = PlayedTime.at(ScenarioEvents.timeAt(MINUTE_OF_THE_DECISION, 0));
        return new TeamNow(HOME, lineup, FatigueReading.none(), MINUTE_OF_THE_DECISION, now, () -> 0.0);
    }
}

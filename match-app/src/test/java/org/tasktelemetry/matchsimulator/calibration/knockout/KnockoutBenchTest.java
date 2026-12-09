package org.tasktelemetry.matchsimulator.calibration.knockout;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.calibration.SmallLeagueProfile;
import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutStage;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.model.League;

class KnockoutBenchTest {

    private static final int MATCHES = 60;
    private static final long LEAGUE_SEED = 7L;

    private final KnockoutBenchConfig smallConfig = new KnockoutBenchConfig(MATCHES, 42L);

    @Test
    void everyMatchEndsWithOneDecisionStage() {
        KnockoutReport report = run(smallConfig);

        long decided = report.decidedIn(KnockoutStage.REGULATION_TIME)
                + report.decidedIn(KnockoutStage.EXTRA_TIME)
                + report.decidedIn(KnockoutStage.SHOOTOUT);
        assertThat(report.matches()).hasSize(MATCHES);
        assertThat(decided).isEqualTo(MATCHES);
    }

    @Test
    void theShootoutsCountOnlyTheirOwnKicksAndGoals() {
        KnockoutReport report = run(smallConfig);

        boolean hasShootouts = report.decidedIn(KnockoutStage.SHOOTOUT) > 0;
        assertThat(report.shootoutKicksScored()).isLessThanOrEqualTo(report.shootoutKicks());
        assertThat(report.shootoutKicks() > 0).isEqualTo(hasShootouts);
        assertThat(report.reachedExtraTime()).isGreaterThanOrEqualTo(report.decidedIn(KnockoutStage.SHOOTOUT));
    }

    @Test
    void everyDecisionLeavesTheGoalsOrKicksThatExplainIt() {
        KnockoutReport report = run(smallConfig);

        assertThat(report.extraTimeGoals()).isGreaterThanOrEqualTo(report.decidedIn(KnockoutStage.EXTRA_TIME));
        assertThat(report.shootoutKicksScored()).isGreaterThanOrEqualTo(report.decidedIn(KnockoutStage.SHOOTOUT));
    }

    @Test
    void someMatchesGoBeyondTheRegulationTime() {
        KnockoutReport report = run(smallConfig);

        assertThat(report.reachedExtraTime()).isPositive();
    }

    @Test
    void theSameSeedGivesTheSameReport() {
        String first = run(smallConfig).render();
        String second = run(smallConfig).render();

        assertThat(first).isEqualTo(second);
    }

    @Test
    void anotherSeedGivesAnotherReport() {
        KnockoutBenchConfig otherSeed = new KnockoutBenchConfig(MATCHES, 43L);

        String first = run(smallConfig).render();
        String second = run(otherSeed).render();

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void theReportNamesEveryMeasure() {
        String text = run(smallConfig).render();

        assertThat(text).contains("Decise ai tempi regolari", "Decise ai supplementari", "Decise ai rigori",
                "Tiri segnati nella serie dei rigori", "Gol nei supplementari");
    }

    private KnockoutReport run(KnockoutBenchConfig config) {
        League league = LeagueFactory.standard().create(SmallLeagueProfile.create(), LEAGUE_SEED);
        return KnockoutBench.standard(config, league).run();
    }
}

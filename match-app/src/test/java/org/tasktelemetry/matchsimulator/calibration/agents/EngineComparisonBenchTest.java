package org.tasktelemetry.matchsimulator.calibration.agents;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.Row;

class EngineComparisonBenchTest {

    private static final String TEAMS = "--teams=" + System.getProperty("teams.dir", "../data/teams");
    private static final String TWO_MATCHES = "--matches=2";

    @Test
    void aMinimalRunReportsEveryCriterion() {
        EngineComparisonReport report = run(TWO_MATCHES, TEAMS);

        assertThat(report.sections())
                .flatExtracting(EngineComparisonReport.Section::rows)
                .extracting(Row::criterion)
                .contains("8", "9", "10", "11", "12", "14", "19", "20", "21", "22", "24");
    }

    @Test
    void theNumberOfThreadsDoesNotChangeTheMeasures() {
        String sections = "--sections=forza,talento,comportamento";

        String single = run(sections, TWO_MATCHES, "--threads=1").render();
        String several = run(sections, TWO_MATCHES, "--threads=3").render();

        assertThat(several).isEqualTo(single);
    }

    private EngineComparisonReport run(String... arguments) {
        EngineComparisonConfig config = EngineComparisonConfig.parse(arguments);
        return EngineComparisonBench.standard(config).run();
    }
}

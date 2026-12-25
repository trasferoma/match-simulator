package org.tasktelemetry.matchsimulator.engine.agents;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

class AgentMatchReproducibilityTest {

    private static final int TIMEOUT_SECONDS = 120;
    private static final long SEED = 7;

    @Test
    void aSecondJvmPlaysTheSameEventsWithAndWithoutPositions() throws Exception {
        String inThisJvm = AgentMatchRunner.fingerprintOf(SEED, false);

        List<String> inAnotherJvm = fingerprintsFromANewJvm();

        assertThat(inAnotherJvm).containsExactly(inThisJvm, inThisJvm);
    }

    private List<String> fingerprintsFromANewJvm() throws IOException, InterruptedException {
        Path java = Path.of(System.getProperty("java.home"), "bin", "java");
        String classpath = System.getProperty("java.class.path");
        String runner = AgentMatchRunner.class.getName();
        ProcessBuilder builder = new ProcessBuilder(java.toString(), "-cp", classpath, runner, Long.toString(SEED));
        builder.redirectError(ProcessBuilder.Redirect.INHERIT);
        Process process = builder.start();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            List<String> lines = reader.lines().toList();
            boolean finished = process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            assertThat(finished).as("the second JVM finished").isTrue();
            assertThat(process.exitValue()).isZero();
            return lines;
        }
    }
}

package org.tasktelemetry.matchsimulator.engine.agents;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

class PlatformStableMathTest {

    private static final Pattern PLATFORM_DEPENDENT = Pattern.compile(
            "\\bMath\\.(exp|expm1|log|log10|log1p|pow|sin|cos|tan|asin|acos|atan|atan2|sinh|cosh|tanh|cbrt|hypot)\\b");
    private static final Path ENGINE = Path.of("src", "main", "java", "org", "tasktelemetry", "matchsimulator",
            "engine");

    @Test
    void theAgentEngineUsesNoFunctionWhoseResultDependsOnThePlatform() throws IOException {
        Path module = Path.of(System.getProperty("basedir", System.getProperty("user.dir")));
        List<Path> sources;
        try (Stream<Path> files = Files.walk(module.resolve(ENGINE))) {
            sources = files.filter(file -> file.toString().endsWith(".java"))
                    .filter(file -> file.toString().contains("agents"))
                    .toList();
        }

        assertThat(sources).isNotEmpty()
                .allSatisfy(source -> assertThat(Files.readString(source, StandardCharsets.UTF_8))
                        .as("%s", source)
                        .doesNotContainPattern(PLATFORM_DEPENDENT));
    }
}

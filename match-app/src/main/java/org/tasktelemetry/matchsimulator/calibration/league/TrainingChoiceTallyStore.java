package org.tasktelemetry.matchsimulator.calibration.league;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Properties;

import org.tasktelemetry.matchsimulator.calibration.league.MoraleReport.StrengthThird;
import org.tasktelemetry.matchsimulator.calibration.league.TrainingChoiceReport.PolicyOutcome;
import org.tasktelemetry.matchsimulator.calibration.league.TrainingChoiceReport.ThirdPoints;
import org.tasktelemetry.matchsimulator.calibration.league.TrainingChoiceReport.TrainingPolicy;

final class TrainingChoiceTallyStore {

    private static final String FINGERPRINT_KEY = "fingerprint";
    private static final String KEY_SEPARATOR = ".";
    private static final String MATCHES_SUFFIX = "matches";
    private static final String POINTS_SUFFIX = "points";
    private static final String FINGERPRINT_FORMAT = "seasonsPerChain=%d;seeds=%s";

    private final String fingerprint;

    TrainingChoiceTallyStore(ManagementBenchConfig config) {
        Objects.requireNonNull(config, "config must not be null");
        int seasonsPerChain = config.seasonsPerChain();
        List<Long> seeds = config.seeds();
        this.fingerprint = String.format(FINGERPRINT_FORMAT, seasonsPerChain, seeds);
    }

    void save(Path file, List<PolicyOutcome> outcomes) {
        List<String> lines = new ArrayList<>();
        lines.add(FINGERPRINT_KEY + "=" + fingerprint);
        for (PolicyOutcome outcome : outcomes) {
            List<String> outcomeLines = linesOf(outcome);
            lines.addAll(outcomeLines);
        }
        try {
            createParentFolder(file);
            Files.write(file, lines, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new UncheckedIOException("cannot write the tallies to " + file, exception);
        }
    }

    List<PolicyOutcome> load(Path file) {
        Properties properties = read(file);
        requireSameFingerprint(properties, file);
        List<PolicyOutcome> outcomes = new ArrayList<>();
        for (TrainingPolicy policy : TrainingPolicy.values()) {
            if (isSaved(properties, policy)) {
                PolicyOutcome outcome = outcomeOf(properties, policy, file);
                outcomes.add(outcome);
            }
        }
        return outcomes;
    }

    private List<String> linesOf(PolicyOutcome outcome) {
        List<String> lines = new ArrayList<>();
        for (ThirdPoints points : outcome.thirds()) {
            TrainingPolicy policy = outcome.policy();
            StrengthThird third = points.third();
            String matchesKey = keyOf(policy, third, MATCHES_SUFFIX);
            String pointsKey = keyOf(policy, third, POINTS_SUFFIX);
            int matches = points.matches();
            int earnedPoints = points.points();
            lines.add(matchesKey + "=" + matches);
            lines.add(pointsKey + "=" + earnedPoints);
        }
        return lines;
    }

    private void createParentFolder(Path file) throws IOException {
        Path folder = file.toAbsolutePath().getParent();
        Files.createDirectories(folder);
    }

    private Properties read(Path file) {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (IOException exception) {
            throw new UncheckedIOException("cannot read the tallies from " + file, exception);
        }
        return properties;
    }

    private void requireSameFingerprint(Properties properties, Path file) {
        String savedFingerprint = properties.getProperty(FINGERPRINT_KEY);
        if (!fingerprint.equals(savedFingerprint)) {
            throw new IllegalArgumentException("the tallies in " + file + " were saved with a different configuration ("
                    + savedFingerprint + "), this run needs " + fingerprint);
        }
    }

    private boolean isSaved(Properties properties, TrainingPolicy policy) {
        StrengthThird firstThird = StrengthThird.values()[0];
        String firstKey = keyOf(policy, firstThird, MATCHES_SUFFIX);
        return properties.containsKey(firstKey);
    }

    private PolicyOutcome outcomeOf(Properties properties, TrainingPolicy policy, Path file) {
        List<ThirdPoints> thirds = new ArrayList<>();
        for (StrengthThird third : StrengthThird.values()) {
            String matchesKey = keyOf(policy, third, MATCHES_SUFFIX);
            String pointsKey = keyOf(policy, third, POINTS_SUFFIX);
            int matches = countOf(properties, matchesKey, file);
            int points = countOf(properties, pointsKey, file);
            ThirdPoints thirdPoints = new ThirdPoints(third, matches, points);
            thirds.add(thirdPoints);
        }
        return new PolicyOutcome(policy, thirds);
    }

    private int countOf(Properties properties, String key, Path file) {
        String text = properties.getProperty(key);
        if (text == null) {
            throw new IllegalArgumentException("the tallies in " + file + " lack the value " + key);
        }
        String trimmed = text.trim();
        return Integer.parseInt(trimmed);
    }

    private String keyOf(TrainingPolicy policy, StrengthThird third, String suffix) {
        return policy.name() + KEY_SEPARATOR + third.name() + KEY_SEPARATOR + suffix;
    }
}

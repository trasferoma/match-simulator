package org.tasktelemetry.matchsimulator.calibration.league;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import org.tasktelemetry.matchsimulator.calibration.league.TrainingChoiceReport.TrainingPolicy;

final class TrainingChoiceOptions {

    static final int DEFAULT_THREADS = 2;

    private static final String OPTION_PREFIX = "--";
    private static final String THRESHOLD_OPTION = "--threshold=";
    private static final String THREADS_OPTION = "--threads=";
    private static final String POLICIES_OPTION = "--policies=";
    private static final String SAVE_OPTION = "--save=";
    private static final String REUSE_OPTION = "--reuse=";
    private static final String POLICY_SEPARATOR = ",";
    private static final int DEFAULT_SEASONS_PER_CHAIN = 3;

    private final ManagementBenchConfig config;
    private final double threshold;
    private final int threads;
    private final Set<TrainingPolicy> policies;
    private final String saveFile;
    private final String reuseFile;

    private TrainingChoiceOptions(ManagementBenchConfig config, double threshold, int threads,
            Set<TrainingPolicy> policies, String saveFile, String reuseFile) {
        this.config = config;
        this.threshold = threshold;
        this.threads = threads;
        this.policies = policies;
        this.saveFile = saveFile;
        this.reuseFile = reuseFile;
    }

    static TrainingChoiceOptions parse(String[] arguments) {
        ManagementBenchConfig config = readConfig(arguments);
        double threshold = readThreshold(arguments);
        int threads = readThreads(arguments);
        Set<TrainingPolicy> policies = readPolicies(arguments);
        String saveFile = valueOf(arguments, SAVE_OPTION);
        String reuseFile = valueOf(arguments, REUSE_OPTION);
        return new TrainingChoiceOptions(config, threshold, threads, policies, saveFile, reuseFile);
    }

    ManagementBenchConfig config() {
        return config;
    }

    double threshold() {
        return threshold;
    }

    int threads() {
        return threads;
    }

    Set<TrainingPolicy> policies() {
        return policies;
    }

    Optional<Path> saveFile() {
        return Optional.ofNullable(saveFile).map(Path::of);
    }

    Optional<Path> reuseFile() {
        return Optional.ofNullable(reuseFile).map(Path::of);
    }

    private static ManagementBenchConfig readConfig(String[] arguments) {
        List<String> positional = positionalArguments(arguments);
        int seasonsPerChain = DEFAULT_SEASONS_PER_CHAIN;
        if (!positional.isEmpty()) {
            String seasonsText = positional.get(0);
            seasonsPerChain = Integer.parseInt(seasonsText);
        }
        List<Long> seeds = positional.size() > 1 ? seedsFrom(positional) : defaultSeeds();
        return new ManagementBenchConfig(seasonsPerChain, seeds);
    }

    private static List<Long> defaultSeeds() {
        ManagementBenchConfig defaults = ManagementBenchConfig.defaults();
        return defaults.seeds();
    }

    private static List<String> positionalArguments(String[] arguments) {
        List<String> positional = new ArrayList<>();
        for (String argument : arguments) {
            if (!argument.startsWith(OPTION_PREFIX)) {
                positional.add(argument);
            }
        }
        return positional;
    }

    private static List<Long> seedsFrom(List<String> positional) {
        List<Long> seeds = new ArrayList<>();
        for (int index = 1; index < positional.size(); index++) {
            String seedText = positional.get(index);
            long seed = Long.parseLong(seedText);
            seeds.add(seed);
        }
        return seeds;
    }

    private static double readThreshold(String[] arguments) {
        String valueText = valueOf(arguments, THRESHOLD_OPTION);
        if (valueText == null) {
            return TrainingChoiceReport.DEFAULT_THRESHOLD;
        }
        return Double.parseDouble(valueText);
    }

    private static int readThreads(String[] arguments) {
        String valueText = valueOf(arguments, THREADS_OPTION);
        if (valueText == null) {
            return DEFAULT_THREADS;
        }
        return Integer.parseInt(valueText);
    }

    private static Set<TrainingPolicy> readPolicies(String[] arguments) {
        String valueText = valueOf(arguments, POLICIES_OPTION);
        if (valueText == null) {
            return EnumSet.allOf(TrainingPolicy.class);
        }
        Set<TrainingPolicy> policies = EnumSet.noneOf(TrainingPolicy.class);
        for (String name : valueText.split(POLICY_SEPARATOR)) {
            TrainingPolicy policy = policyNamed(name);
            policies.add(policy);
        }
        return policies;
    }

    private static TrainingPolicy policyNamed(String name) {
        String normalized = name.trim().toUpperCase(Locale.ROOT);
        try {
            return TrainingPolicy.valueOf(normalized);
        } catch (IllegalArgumentException exception) {
            TrainingPolicy[] knownPolicies = TrainingPolicy.values();
            List<TrainingPolicy> known = List.of(knownPolicies);
            throw new IllegalArgumentException("unknown policy '" + name + "', the policies are " + known,
                    exception);
        }
    }

    private static String valueOf(String[] arguments, String option) {
        for (String argument : arguments) {
            if (argument.startsWith(option)) {
                int valueStart = option.length();
                return argument.substring(valueStart);
            }
        }
        return null;
    }
}

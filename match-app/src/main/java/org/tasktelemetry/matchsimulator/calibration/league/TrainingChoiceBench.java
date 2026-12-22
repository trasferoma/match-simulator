package org.tasktelemetry.matchsimulator.calibration.league;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.LongFunction;
import java.util.function.Supplier;

import org.tasktelemetry.matchsimulator.calibration.league.MoraleReport.StrengthThird;
import org.tasktelemetry.matchsimulator.calibration.league.TrainingChoiceReport.PolicyOutcome;
import org.tasktelemetry.matchsimulator.calibration.league.TrainingChoiceReport.ThirdPoints;
import org.tasktelemetry.matchsimulator.calibration.league.TrainingChoiceReport.TrainingPolicy;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.model.League;

public final class TrainingChoiceBench {

    private final ManagementBenchConfig config;
    private final double threshold;
    private final LongFunction<League> leagueOfSeed;
    private final Supplier<TrainingChain> chainFactory;
    private final int threads;

    TrainingChoiceBench(ManagementBenchConfig config, double threshold, LongFunction<League> leagueOfSeed,
            Supplier<TrainingChain> chainFactory, int threads) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.threshold = threshold;
        this.leagueOfSeed = Objects.requireNonNull(leagueOfSeed, "league of seed must not be null");
        this.chainFactory = Objects.requireNonNull(chainFactory, "chain factory must not be null");
        requireAtLeastOneThread(threads);
        this.threads = threads;
    }

    public static TrainingChoiceBench standard(ManagementBenchConfig config, double threshold,
            LeagueProfile leagueProfile, int threads) {
        LongFunction<League> leagueOfSeed = seed -> generateLeague(leagueProfile, seed);
        int seasonsPerChain = config.seasonsPerChain();
        Supplier<TrainingChain> chainFactory = () -> TrainingChain.standard(seasonsPerChain);
        return new TrainingChoiceBench(config, threshold, leagueOfSeed, chainFactory, threads);
    }

    public static void main(String[] arguments) {
        TrainingChoiceOptions options = TrainingChoiceOptions.parse(arguments);
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        ManagementBenchConfig config = options.config();
        double threshold = options.threshold();
        int threads = options.threads();
        TrainingChoiceBench bench = standard(config, threshold, leagueProfile, threads);
        TrainingChoiceReport report = bench.run(options);
        PrintStream output = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        String text = report.render();
        output.print(text);
    }

    public TrainingChoiceReport run() {
        Set<TrainingPolicy> allPolicies = EnumSet.allOf(TrainingPolicy.class);
        List<PolicyOutcome> outcomes = play(allPolicies);
        return new TrainingChoiceReport(config, threshold, outcomes);
    }

    TrainingChoiceReport run(TrainingChoiceOptions options) {
        TrainingChoiceTallyStore store = new TrainingChoiceTallyStore(config);
        List<PolicyOutcome> reused = loadReused(options, store);
        Set<TrainingPolicy> toPlay = options.policies();
        requireEveryPolicyCovered(toPlay, reused);
        List<PolicyOutcome> played = play(toPlay);
        List<PolicyOutcome> outcomes = mergePlayedOverReused(played, reused);
        saveIfRequested(options, store, outcomes);
        return new TrainingChoiceReport(config, threshold, outcomes);
    }

    List<PolicyOutcome> play(Set<TrainingPolicy> policies) {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            Map<TrainingPolicy, List<Future<ThirdPoints>>> pending = submitAll(pool, policies);
            return awaitOutcomes(pending);
        } finally {
            pool.shutdownNow();
        }
    }

    private Map<TrainingPolicy, List<Future<ThirdPoints>>> submitAll(ExecutorService pool,
            Set<TrainingPolicy> policies) {
        Map<TrainingPolicy, List<Future<ThirdPoints>>> pending = new EnumMap<>(TrainingPolicy.class);
        for (TrainingPolicy policy : TrainingPolicy.values()) {
            if (policies.contains(policy)) {
                List<Future<ThirdPoints>> chains = submitChains(pool, policy);
                pending.put(policy, chains);
            }
        }
        return pending;
    }

    private List<PolicyOutcome> awaitOutcomes(Map<TrainingPolicy, List<Future<ThirdPoints>>> pending) {
        List<PolicyOutcome> outcomes = new ArrayList<>();
        for (Map.Entry<TrainingPolicy, List<Future<ThirdPoints>>> entry : pending.entrySet()) {
            List<ThirdPoints> chainResults = awaitAll(entry.getValue());
            PolicyOutcome outcome = toOutcome(entry.getKey(), chainResults);
            outcomes.add(outcome);
        }
        return outcomes;
    }

    private List<Future<ThirdPoints>> submitChains(ExecutorService pool, TrainingPolicy policy) {
        List<Future<ThirdPoints>> pending = new ArrayList<>();
        for (long seed : config.seeds()) {
            for (StrengthThird third : StrengthThird.values()) {
                Future<ThirdPoints> chain = pool.submit(() -> playChain(policy, seed, third));
                pending.add(chain);
            }
        }
        return pending;
    }

    private ThirdPoints playChain(TrainingPolicy policy, long seed, StrengthThird third) {
        TrainingChain chain = chainFactory.get();
        League league = leagueOfSeed.apply(seed);
        return chain.play(league, policy, third);
    }

    private List<ThirdPoints> awaitAll(List<Future<ThirdPoints>> pending) {
        List<ThirdPoints> results = new ArrayList<>();
        for (Future<ThirdPoints> chain : pending) {
            ThirdPoints result = await(chain);
            results.add(result);
        }
        return results;
    }

    private ThirdPoints await(Future<ThirdPoints> chain) {
        try {
            return chain.get();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("the bench was interrupted", exception);
        } catch (ExecutionException exception) {
            throw new IllegalStateException("a chain of seasons failed", exception.getCause());
        }
    }

    private PolicyOutcome toOutcome(TrainingPolicy policy, List<ThirdPoints> chainResults) {
        List<ThirdPoints> thirds = new ArrayList<>();
        for (StrengthThird third : StrengthThird.values()) {
            ThirdPoints total = totalOf(third, chainResults);
            thirds.add(total);
        }
        return new PolicyOutcome(policy, thirds);
    }

    private ThirdPoints totalOf(StrengthThird third, List<ThirdPoints> chainResults) {
        List<ThirdPoints> ofThird = chainResults.stream()
                .filter(result -> result.third() == third)
                .toList();
        int matches = ofThird.stream()
                .mapToInt(ThirdPoints::matches)
                .sum();
        int points = ofThird.stream()
                .mapToInt(ThirdPoints::points)
                .sum();
        return new ThirdPoints(third, matches, points);
    }

    private List<PolicyOutcome> loadReused(TrainingChoiceOptions options, TrainingChoiceTallyStore store) {
        Optional<Path> reuseFile = options.reuseFile();
        if (reuseFile.isEmpty()) {
            return List.of();
        }
        Path file = reuseFile.get();
        return store.load(file);
    }

    private void requireEveryPolicyCovered(Set<TrainingPolicy> toPlay, List<PolicyOutcome> reused) {
        for (TrainingPolicy policy : TrainingPolicy.values()) {
            if (!toPlay.contains(policy) && findOutcome(reused, policy).isEmpty()) {
                throw new IllegalArgumentException("the policy " + policy
                        + " is neither played (--policies) nor present in the reused file (--reuse)");
            }
        }
    }

    private List<PolicyOutcome> mergePlayedOverReused(List<PolicyOutcome> played, List<PolicyOutcome> reused) {
        List<PolicyOutcome> merged = new ArrayList<>();
        for (TrainingPolicy policy : TrainingPolicy.values()) {
            Optional<PolicyOutcome> playedOutcome = findOutcome(played, policy);
            PolicyOutcome outcome = playedOutcome.orElseGet(() -> reusedOutcome(reused, policy));
            merged.add(outcome);
        }
        return merged;
    }

    private PolicyOutcome reusedOutcome(List<PolicyOutcome> reused, TrainingPolicy policy) {
        Optional<PolicyOutcome> outcome = findOutcome(reused, policy);
        return outcome.orElseThrow();
    }

    private Optional<PolicyOutcome> findOutcome(List<PolicyOutcome> outcomes, TrainingPolicy policy) {
        return outcomes.stream()
                .filter(outcome -> outcome.policy() == policy)
                .findFirst();
    }

    private void saveIfRequested(TrainingChoiceOptions options, TrainingChoiceTallyStore store,
            List<PolicyOutcome> outcomes) {
        Optional<Path> saveFile = options.saveFile();
        if (saveFile.isPresent()) {
            Path file = saveFile.get();
            store.save(file, outcomes);
        }
    }

    private static League generateLeague(LeagueProfile leagueProfile, long seed) {
        LeagueFactory factory = LeagueFactory.standard();
        return factory.create(leagueProfile, seed);
    }

    private static void requireAtLeastOneThread(int threads) {
        if (threads < 1) {
            throw new IllegalArgumentException("threads must be at least 1, was " + threads);
        }
    }
}

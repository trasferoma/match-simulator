package org.tasktelemetry.matchsimulator.calibration.knockout;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.calibration.CalibrationBench.EngineArguments;
import org.tasktelemetry.matchsimulator.calibration.agents.EngineChoice;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.SimulationEngine;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutResult;
import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutResultReader;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.management.SquadStrengthMeter;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.seed.SeedMixer;
import org.tasktelemetry.matchsimulator.live.LiveMatch;
import org.tasktelemetry.matchsimulator.live.MatchObserver;
import org.tasktelemetry.matchsimulator.live.MatchPreparation;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.live.SilentObserver;

public final class KnockoutBench {

    private final KnockoutBenchConfig config;
    private final League league;
    private final SquadStrengthMeter strengthMeter;
    private final MatchPreparation preparation;
    private final LiveMatch liveMatch;
    private final KnockoutResultReader resultReader;

    public KnockoutBench(KnockoutBenchConfig config, League league, SquadStrengthMeter strengthMeter,
            MatchPreparation preparation, LiveMatch liveMatch, KnockoutResultReader resultReader) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.league = Objects.requireNonNull(league, "league must not be null");
        this.strengthMeter = Objects.requireNonNull(strengthMeter, "strength meter must not be null");
        this.preparation = Objects.requireNonNull(preparation, "match preparation must not be null");
        this.liveMatch = Objects.requireNonNull(liveMatch, "live match must not be null");
        this.resultReader = Objects.requireNonNull(resultReader, "result reader must not be null");
    }

    public static KnockoutBench standard(KnockoutBenchConfig config) {
        Objects.requireNonNull(config, "config must not be null");
        League league = bundledLeague();
        return standard(config, league);
    }

    public static KnockoutBench standard(KnockoutBenchConfig config, League league) {
        return standard(config, league, EngineChoice.CURRENT);
    }

    public static KnockoutBench standard(KnockoutBenchConfig config, League league, EngineChoice choice) {
        Objects.requireNonNull(choice, "engine choice must not be null");
        SquadStrengthMeter strengthMeter = new SquadStrengthMeter();
        MatchPreparation preparation = MatchPreparation.standard();
        EngineConfig engineConfig = EngineConfig.defaults();
        SimulationEngine engine = choice.create(engineConfig);
        LiveMatch liveMatch = new LiveMatch(engine);
        KnockoutResultReader resultReader = new KnockoutResultReader();
        return new KnockoutBench(config, league, strengthMeter, preparation, liveMatch, resultReader);
    }

    public static void main(String[] arguments) {
        EngineArguments engineArguments = EngineArguments.parse(arguments);
        List<String> positionals = engineArguments.positionals();
        KnockoutBenchConfig config = readConfig(positionals);
        League league = bundledLeague();
        KnockoutBench bench = standard(config, league, engineArguments.engine());
        KnockoutReport report = bench.run();
        PrintStream output = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        String text = report.render();
        output.print(text);
    }

    public KnockoutReport run() {
        List<BalancedPair> pairs = balancedPairs();
        List<KnockoutMatchRecord> records = IntStream.range(0, config.matches())
                .mapToObj(index -> playMatch(index, pairs))
                .toList();
        return new KnockoutReport(config, pairs.size(), records);
    }

    private List<BalancedPair> balancedPairs() {
        List<Squad> squads = league.groups().stream()
                .flatMap(group -> squadsOf(group).stream())
                .toList();
        List<Squad> strongestFirst = strengthMeter.strongestFirst(squads);
        List<BalancedPair> pairs = new ArrayList<>();
        for (int index = 0; index < strongestFirst.size() - 1; index++) {
            Squad stronger = strongestFirst.get(index);
            Squad weaker = strongestFirst.get(index + 1);
            BalancedPair pair = new BalancedPair(stronger, weaker);
            pairs.add(pair);
        }
        return pairs;
    }

    private List<Squad> squadsOf(LeagueGroup group) {
        return group.teams().stream()
                .map(LeagueTeam::squad)
                .toList();
    }

    private KnockoutMatchRecord playMatch(int index, List<BalancedPair> pairs) {
        int pairIndex = index % pairs.size();
        BalancedPair pair = pairs.get(pairIndex);
        boolean strongerAtHome = index % 2 == 0;
        Squad home = strongerAtHome ? pair.stronger() : pair.weaker();
        Squad away = strongerAtHome ? pair.weaker() : pair.stronger();
        long seed = SeedMixer.mix(config.baseSeed(), index);
        PreparedMatch prepared = preparation.prepare(home, away);
        MatchObserver observer = new SilentObserver();
        List<MatchEvent> events = liveMatch.playKnockout(prepared, seed, observer);
        KnockoutResult result = resultReader.read(events);
        return KnockoutMatchRecord.of(result, events);
    }

    private static League bundledLeague() {
        LeagueFactory factory = LeagueFactory.standard();
        return factory.bundled();
    }

    private static KnockoutBenchConfig readConfig(List<String> arguments) {
        KnockoutBenchConfig defaults = KnockoutBenchConfig.defaults();
        int matches = arguments.size() > 0 ? Integer.parseInt(arguments.get(0)) : defaults.matches();
        long baseSeed = arguments.size() > 1 ? Long.parseLong(arguments.get(1)) : defaults.baseSeed();
        return new KnockoutBenchConfig(matches, baseSeed);
    }

    private record BalancedPair(Squad stronger, Squad weaker) {
    }
}

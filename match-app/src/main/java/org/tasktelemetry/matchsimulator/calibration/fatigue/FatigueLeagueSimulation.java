package org.tasktelemetry.matchsimulator.calibration.fatigue;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.random.RandomGenerator;
import java.util.random.RandomGeneratorFactory;

import org.tasktelemetry.matchsimulator.calibration.LeagueGenerator;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.live.LiveMatch;
import org.tasktelemetry.matchsimulator.live.MatchObserver;
import org.tasktelemetry.matchsimulator.live.MatchPreparation;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.live.SilentObserver;

final class FatigueLeagueSimulation {

    private static final String SEED_ALGORITHM = "L64X128MixRandom";

    private final FatigueBenchConfig config;
    private final LeagueGenerator generator;
    private final MatchPreparation preparation;
    private final LiveMatch liveMatch;
    private final MatchFatigueReader fatigueReader;
    private final MatchObserver silentObserver;

    FatigueLeagueSimulation(FatigueBenchConfig config, LeagueGenerator generator, MatchPreparation preparation,
            LiveMatch liveMatch, MatchFatigueReader fatigueReader) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.generator = Objects.requireNonNull(generator, "generator must not be null");
        this.preparation = Objects.requireNonNull(preparation, "match preparation must not be null");
        this.liveMatch = Objects.requireNonNull(liveMatch, "live match must not be null");
        this.fatigueReader = Objects.requireNonNull(fatigueReader, "fatigue reader must not be null");
        this.silentObserver = new SilentObserver();
    }

    List<MatchFatigue> simulate() {
        RandomGenerator seeds = newSeedSequence();
        List<MatchFatigue> played = new ArrayList<>();
        for (int season = 0; season < config.seasons(); season++) {
            List<MatchFatigue> seasonMatches = simulateSeason(seeds);
            played.addAll(seasonMatches);
        }
        return played;
    }

    private RandomGenerator newSeedSequence() {
        RandomGeneratorFactory<RandomGenerator> factory = RandomGeneratorFactory.of(SEED_ALGORITHM);
        long baseSeed = config.baseSeed();
        return factory.create(baseSeed);
    }

    private List<MatchFatigue> simulateSeason(RandomGenerator seeds) {
        long leagueSeed = seeds.nextLong();
        List<Squad> squads = generator.generate(leagueSeed);
        List<MatchFatigue> played = new ArrayList<>();
        for (Squad home : squads) {
            for (Squad away : squads) {
                if (home != away) {
                    long matchSeed = seeds.nextLong();
                    MatchFatigue matchFatigue = playAndRead(home, away, matchSeed);
                    played.add(matchFatigue);
                }
            }
        }
        return played;
    }

    private MatchFatigue playAndRead(Squad home, Squad away, long seed) {
        PreparedMatch prepared = preparation.prepare(home, away);
        List<MatchEvent> events = liveMatch.play(prepared, seed, silentObserver);
        Team homeTeam = prepared.home();
        Team awayTeam = prepared.away();
        return fatigueReader.read(homeTeam, awayTeam, events);
    }
}

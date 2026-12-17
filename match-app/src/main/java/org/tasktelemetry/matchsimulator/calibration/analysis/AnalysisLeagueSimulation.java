package org.tasktelemetry.matchsimulator.calibration.analysis;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.random.RandomGenerator;

import org.tasktelemetry.matchsimulator.calibration.LeagueGenerator;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.live.LiveMatch;
import org.tasktelemetry.matchsimulator.live.MatchObserver;
import org.tasktelemetry.matchsimulator.live.MatchPreparation;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.live.SilentObserver;

final class AnalysisLeagueSimulation {

    private final AnalysisBenchConfig config;
    private final LeagueGenerator generator;
    private final MatchPreparation preparation;
    private final LiveMatch liveMatch;
    private final AnalysedMatchReader matchReader;
    private final MatchObserver silentObserver;

    AnalysisLeagueSimulation(AnalysisBenchConfig config, LeagueGenerator generator, MatchPreparation preparation,
            LiveMatch liveMatch, AnalysedMatchReader matchReader) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.generator = Objects.requireNonNull(generator, "generator must not be null");
        this.preparation = Objects.requireNonNull(preparation, "match preparation must not be null");
        this.liveMatch = Objects.requireNonNull(liveMatch, "live match must not be null");
        this.matchReader = Objects.requireNonNull(matchReader, "match reader must not be null");
        this.silentObserver = new SilentObserver();
    }

    List<AnalysedMatch> simulate() {
        RandomGenerator seeds = config.newSeedSequence();
        List<AnalysedMatch> played = new ArrayList<>();
        for (int season = 0; season < config.seasons(); season++) {
            List<AnalysedMatch> seasonMatches = simulateSeason(seeds);
            played.addAll(seasonMatches);
        }
        return played;
    }

    private List<AnalysedMatch> simulateSeason(RandomGenerator seeds) {
        long leagueSeed = seeds.nextLong();
        List<Squad> squads = generator.generate(leagueSeed);
        List<AnalysedMatch> played = new ArrayList<>();
        for (Squad home : squads) {
            for (Squad away : squads) {
                if (home != away) {
                    long matchSeed = seeds.nextLong();
                    AnalysedMatch analysed = playAndRead(home, away, matchSeed);
                    played.add(analysed);
                }
            }
        }
        return played;
    }

    private AnalysedMatch playAndRead(Squad home, Squad away, long seed) {
        PreparedMatch prepared = preparation.prepare(home, away);
        List<MatchEvent> events = liveMatch.play(prepared, seed, silentObserver);
        return matchReader.read(prepared, seed, events);
    }
}

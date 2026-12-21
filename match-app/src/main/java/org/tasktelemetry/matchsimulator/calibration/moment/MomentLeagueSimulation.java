package org.tasktelemetry.matchsimulator.calibration.moment;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.random.RandomGenerator;

import org.tasktelemetry.matchsimulator.calibration.LeagueGenerator;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.live.LiveMatch;
import org.tasktelemetry.matchsimulator.live.MatchObserver;
import org.tasktelemetry.matchsimulator.live.MatchPreparation;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;

final class MomentLeagueSimulation {

    private final MomentBenchConfig config;
    private final LeagueGenerator generator;
    private final MatchPreparation preparation;
    private final LiveMatch liveMatch;

    MomentLeagueSimulation(MomentBenchConfig config, LeagueGenerator generator, MatchPreparation preparation,
            LiveMatch liveMatch) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.generator = Objects.requireNonNull(generator, "generator must not be null");
        this.preparation = Objects.requireNonNull(preparation, "match preparation must not be null");
        this.liveMatch = Objects.requireNonNull(liveMatch, "live match must not be null");
    }

    void play(Consumer<PlayedMatchEvents> matchConsumer) {
        Objects.requireNonNull(matchConsumer, "match consumer must not be null");
        RandomGenerator seeds = config.newSeedSequence();
        for (int season = 0; season < config.seasons(); season++) {
            playSeason(seeds, matchConsumer);
        }
    }

    private void playSeason(RandomGenerator seeds, Consumer<PlayedMatchEvents> matchConsumer) {
        long leagueSeed = seeds.nextLong();
        List<Squad> squads = generator.generate(leagueSeed);
        for (Squad home : squads) {
            for (Squad away : squads) {
                if (home != away) {
                    long matchSeed = seeds.nextLong();
                    PlayedMatchEvents played = playMatch(home, away, matchSeed);
                    matchConsumer.accept(played);
                }
            }
        }
    }

    private PlayedMatchEvents playMatch(Squad home, Squad away, long seed) {
        PreparedMatch prepared = preparation.prepare(home, away);
        BatchRecorder recorder = new BatchRecorder();
        liveMatch.play(prepared, seed, recorder);
        List<List<MatchEvent>> batches = recorder.batches();
        return new PlayedMatchEvents(prepared.home(), prepared.away(), prepared.names(), seed, batches);
    }

    private static final class BatchRecorder implements MatchObserver {

        private final List<List<MatchEvent>> batches = new ArrayList<>();

        @Override
        public void eventsHappened(List<MatchEvent> newEvents) {
            batches.add(newEvents);
        }

        @Override
        public void matchFinished() {
        }

        List<List<MatchEvent>> batches() {
            return List.copyOf(batches);
        }
    }
}

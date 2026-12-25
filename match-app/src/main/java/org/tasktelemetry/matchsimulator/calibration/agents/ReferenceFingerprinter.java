package org.tasktelemetry.matchsimulator.calibration.agents;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.stream.LongStream;

import org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.Row;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.SimulationEngine;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.MatchFingerprint;
import org.tasktelemetry.matchsimulator.live.MatchPreparation;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileReader;

final class ReferenceFingerprinter {

    private static final String HOME_FILE = "esempio-casa.json";
    private static final String AWAY_FILE = "esempio-ospite.json";
    private static final long FIRST_SEED = 1;
    private static final long LAST_SEED = 3;

    private final Path teamsDirectory;
    private final MatchRunner runner;

    ReferenceFingerprinter(Path teamsDirectory, MatchRunner runner) {
        this.teamsDirectory = Objects.requireNonNull(teamsDirectory, "teams directory must not be null");
        this.runner = Objects.requireNonNull(runner, "match runner must not be null");
    }

    List<Row> measure() {
        TeamFileReader reader = TeamFileReader.italian();
        Path homeFile = teamsDirectory.resolve(HOME_FILE);
        Path awayFile = teamsDirectory.resolve(AWAY_FILE);
        Squad home = reader.read(homeFile);
        Squad away = reader.read(awayFile);
        MatchPreparation preparation = MatchPreparation.standard();
        PreparedMatch prepared = preparation.prepare(home, away);
        return LongStream.rangeClosed(FIRST_SEED, LAST_SEED)
                .mapToObj(seed -> fingerprintRow(prepared, seed))
                .toList();
    }

    private Row fingerprintRow(PreparedMatch prepared, long seed) {
        EngineConfig rules = EngineConfig.defaults();
        SimulationEngine engine = EngineChoice.AGENTS.create(rules);
        List<MatchEvent> events = runner.play(engine, prepared, seed);
        MatchFingerprint fingerprint = MatchFingerprint.of(events);
        return Row.info("14", "impronta del motore nuovo, partita di esempio, seme " + seed, fingerprint.value());
    }
}

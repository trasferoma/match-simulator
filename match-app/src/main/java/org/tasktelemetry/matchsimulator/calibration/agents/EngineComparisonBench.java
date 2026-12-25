package org.tasktelemetry.matchsimulator.calibration.agents;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.calibration.BenchConfig;
import org.tasktelemetry.matchsimulator.calibration.LeagueGenerator;
import org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.Row;
import org.tasktelemetry.matchsimulator.calibration.tactics.TacticVariants;
import org.tasktelemetry.matchsimulator.calibration.tactics.TacticalMatchPreparation;
import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.league.generation.RoleProfiles;

public final class EngineComparisonBench {

    private static final String SETUP = "seme di base %d; partite per caso %d, di comportamento %d, di tempo %d%n";

    record Meters(StrengthCurveMeter strength, TacticEffectMeter tactics, TalentMeter talent,
            BehaviourSurveyor behaviour, SprintMeter sprint, TimingMeter timing, ReferenceFingerprinter fingerprints) {
    }

    private final EngineComparisonConfig config;
    private final Meters meters;

    EngineComparisonBench(EngineComparisonConfig config, Meters meters) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.meters = Objects.requireNonNull(meters, "meters must not be null");
    }

    static EngineComparisonBench standard(EngineComparisonConfig config) {
        Objects.requireNonNull(config, "config must not be null");
        CoachConfig coachConfig = CoachConfig.defaults();
        BenchConfig benchConfig = BenchConfig.defaults();
        RoleProfiles profiles = RoleProfiles.defaults();
        LeagueGenerator generator = new LeagueGenerator(benchConfig, profiles);
        ComparisonSampler sampler = new ComparisonSampler(generator, config.seed());
        MatchRunner runner = new MatchRunner(config.threads());
        TacticalMatchPreparation preparation = new TacticalMatchPreparation(coachConfig);
        TacticVariants variants = TacticVariants.from(coachConfig.formations());
        StrengthCurveMeter strength = new StrengthCurveMeter(sampler, runner, preparation, variants.reference());
        TacticEffectMeter tactics = new TacticEffectMeter(sampler, runner, preparation, variants);
        TalentMeter talent = new TalentMeter(sampler, runner, preparation, variants.reference());
        BehaviourSurveyor behaviour = new BehaviourSurveyor(sampler, runner, preparation, variants.reference());
        SprintMeter sprint = new SprintMeter();
        TimingMeter timing = new TimingMeter(sampler, runner, preparation, variants.reference());
        ReferenceFingerprinter fingerprints = new ReferenceFingerprinter(config.teamsDirectory(), runner);
        Meters meters = new Meters(strength, tactics, talent, behaviour, sprint, timing, fingerprints);
        return new EngineComparisonBench(config, meters);
    }

    public static void main(String[] arguments) {
        EngineComparisonConfig config = EngineComparisonConfig.parse(arguments);
        EngineComparisonBench bench = standard(config);
        PrintStream output = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        String setup = bench.describeSetup();
        output.print(setup);
        for (EngineComparisonConfig.Section section : config.sections()) {
            EngineComparisonReport.Section measured = bench.measure(section);
            String text = measured.render();
            output.print(text);
        }
    }

    EngineComparisonReport run() {
        List<EngineComparisonReport.Section> sections = config.sections().stream()
                .map(this::measure)
                .toList();
        return new EngineComparisonReport(sections);
    }

    private String describeSetup() {
        EngineComparisonConfig.Samples samples = config.samples();
        return String.format(SETUP, config.seed(), samples.perCase(), samples.behaviour(), samples.timing());
    }

    private EngineComparisonReport.Section measure(EngineComparisonConfig.Section section) {
        List<Row> rows = rowsOf(section);
        return new EngineComparisonReport.Section(section.label(), rows);
    }

    private List<Row> rowsOf(EngineComparisonConfig.Section section) {
        EngineComparisonConfig.Samples samples = config.samples();
        return switch (section) {
            case STRENGTH -> meters.strength().measure(samples.perCase());
            case STYLES -> meters.tactics().measureStyles(samples.perCase(), config.styles());
            case FORMATIONS -> meters.tactics().measureFormations(samples.perCase());
            case TALENT -> meters.talent().measure(samples.perCase());
            case BEHAVIOUR -> behaviourRows(samples.behaviour());
            case TIMING -> timingRows(samples.timing());
        };
    }

    private List<Row> behaviourRows(int matches) {
        List<Row> surveyRows = meters.behaviour().measure(matches);
        List<Row> rows = new ArrayList<>(surveyRows);
        List<Row> sprintRows = meters.sprint().measure();
        rows.addAll(sprintRows);
        return rows;
    }

    private List<Row> timingRows(int matches) {
        List<Row> durationRows = meters.timing().measure(matches);
        List<Row> rows = new ArrayList<>(durationRows);
        List<Row> fingerprintRows = meters.fingerprints().measure();
        rows.addAll(fingerprintRows);
        return rows;
    }
}

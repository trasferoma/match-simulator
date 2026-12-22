package org.tasktelemetry.matchsimulator.calibration.league;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.LongFunction;

import org.tasktelemetry.matchsimulator.calibration.league.MoraleReport.BandEffect;
import org.tasktelemetry.matchsimulator.calibration.league.MoraleReport.MoraleVariant;
import org.tasktelemetry.matchsimulator.calibration.league.MoraleReport.StrengthThird;
import org.tasktelemetry.matchsimulator.calibration.league.MoraleReport.ThirdOutcome;
import org.tasktelemetry.matchsimulator.calibration.league.MoraleReport.VariantOutcome;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.management.SquadStrengthMeter;
import org.tasktelemetry.matchsimulator.league.management.morale.LeagueMorale;
import org.tasktelemetry.matchsimulator.league.management.morale.MoraleBand;
import org.tasktelemetry.matchsimulator.league.management.morale.MoraleProfile;
import org.tasktelemetry.matchsimulator.league.management.morale.TeamMorale;
import org.tasktelemetry.matchsimulator.league.management.morale.TeamStrengthFactorRule;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.standings.Standings;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.standings.StandingsRow;
import org.tasktelemetry.matchsimulator.league.transition.NextSeasonStarter;

public final class MoraleBench {

    private static final String OPTION_PREFIX = "--";
    private static final String MAX_EFFECT_OPTION = "--max-effect=";
    private static final String EXPONENT_OPTION = "--exponent=";
    private static final Set<MoraleBand> EXTREME_BANDS = EnumSet.of(MoraleBand.ROCK_BOTTOM,
            MoraleBand.CRISIS_OF_CONFIDENCE, MoraleBand.EUPHORIC, MoraleBand.SKY_HIGH);
    private static final int DEFAULT_SEASONS_PER_CHAIN = 3;
    private static final int THIRDS = 3;
    private static final int PERCENT = 100;

    private final MoraleProfile profile;
    private final ManagementBenchConfig config;
    private final LongFunction<League> leagueOfSeed;
    private final Map<MoraleVariant, LeagueSimulator> simulators;
    private final BandEffectMeasurer effectMeasurer;
    private final NextSeasonStarter starter;
    private final SquadStrengthMeter strengthMeter = new SquadStrengthMeter();
    private final StandingsCalculator standingsCalculator = new StandingsCalculator();

    public MoraleBench(MoraleProfile profile, ManagementBenchConfig config, LongFunction<League> leagueOfSeed,
            Map<MoraleVariant, LeagueSimulator> simulators, BandEffectMeasurer effectMeasurer,
            NextSeasonStarter starter) {
        this.profile = Objects.requireNonNull(profile, "profile must not be null");
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.leagueOfSeed = Objects.requireNonNull(leagueOfSeed, "league of seed must not be null");
        requireASimulatorForEveryVariant(simulators);
        this.simulators = Map.copyOf(simulators);
        this.effectMeasurer = Objects.requireNonNull(effectMeasurer, "effect measurer must not be null");
        this.starter = Objects.requireNonNull(starter, "next season starter must not be null");
    }

    public static MoraleBench standard(MoraleProfile profile, ManagementBenchConfig config,
            LeagueProfile leagueProfile) {
        LeagueFactory factory = LeagueFactory.standard();
        LongFunction<League> leagueOfSeed = seed -> factory.create(leagueProfile, seed);
        TeamStrengthFactorRule moraleRule = TeamStrengthFactorRule.of(profile);
        TeamStrengthFactorRule neutralRule = TeamStrengthFactorRule.withoutMorale();
        LeagueSimulator withMorale = LeagueSimulator.standard(moraleRule);
        LeagueSimulator withoutMorale = LeagueSimulator.standard(neutralRule);
        Map<MoraleVariant, LeagueSimulator> simulators = new EnumMap<>(MoraleVariant.class);
        simulators.put(MoraleVariant.WITH_MORALE, withMorale);
        simulators.put(MoraleVariant.WITHOUT_MORALE, withoutMorale);
        BandEffectMeasurer effectMeasurer = new BandEffectMeasurer(withMorale, profile);
        NextSeasonStarter starter = NextSeasonStarter.standard();
        return new MoraleBench(profile, config, leagueOfSeed, simulators, effectMeasurer, starter);
    }

    public static void main(String[] arguments) {
        ManagementBenchConfig config = readConfig(arguments);
        MoraleProfile profile = readProfile(arguments);
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        MoraleBench bench = standard(profile, config, leagueProfile);
        MoraleReport report = bench.run();
        PrintStream output = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        String text = report.render();
        output.print(text);
    }

    public MoraleReport run() {
        List<BandEffect> bandEffects = measureBandEffects();
        List<VariantOutcome> outcomes = new ArrayList<>();
        for (MoraleVariant variant : MoraleVariant.values()) {
            VariantOutcome outcome = playChains(variant);
            outcomes.add(outcome);
        }
        return new MoraleReport(profile, config, bandEffects, outcomes);
    }

    private List<BandEffect> measureBandEffects() {
        Map<MoraleBand, BandEffect> totals = new EnumMap<>(MoraleBand.class);
        for (long seed : config.seeds()) {
            League league = leagueOfSeed.apply(seed);
            List<BandEffect> effects = effectMeasurer.measure(league);
            for (BandEffect effect : effects) {
                totals.merge(effect.band(), effect, BandEffect::plus);
            }
        }
        return List.copyOf(totals.values());
    }

    private VariantOutcome playChains(MoraleVariant variant) {
        LeagueSimulator simulator = simulators.get(variant);
        VariantTally tally = new VariantTally();
        for (long seed : config.seeds()) {
            League league = leagueOfSeed.apply(seed);
            playChain(league, simulator, tally);
        }
        return tally.toOutcome(variant);
    }

    private void playChain(League league, LeagueSimulator simulator, VariantTally tally) {
        Season season = Season.started(league);
        for (int seasonNumber = 1; seasonNumber <= config.seasonsPerChain(); seasonNumber++) {
            playSeason(season, simulator, tally);
            season = starter.startNextSeason(season);
        }
    }

    private void playSeason(Season season, LeagueSimulator simulator, VariantTally tally) {
        SeasonStrengths strengths = strengthsOf(season.league());
        Map<String, Integer> extremeRounds = new LinkedHashMap<>();
        while (!season.isOver()) {
            simulator.simulateRound(season);
            observeMorale(season, strengths, extremeRounds, tally);
        }
        int rounds = season.closedRoundCount();
        countSaturatedTeams(strengths, extremeRounds, rounds, tally);
        countStandings(season, strengths, tally);
    }

    private void observeMorale(Season season, SeasonStrengths strengths, Map<String, Integer> extremeRounds,
            VariantTally tally) {
        LeagueMorale morale = season.morale();
        for (Map.Entry<String, StrengthThird> entry : strengths.thirds().entrySet()) {
            String teamName = entry.getKey();
            StrengthThird third = entry.getValue();
            TeamMorale teamMorale = morale.moraleOf(teamName);
            int tenths = teamMorale.valueTenths();
            MoraleBand band = profile.bandOf(tenths);
            boolean extreme = EXTREME_BANDS.contains(band);
            ThirdTally thirdTally = tally.of(third);
            thirdTally.observe(tenths, extreme);
            if (extreme) {
                extremeRounds.merge(teamName, 1, Integer::sum);
            }
        }
    }

    private void countSaturatedTeams(SeasonStrengths strengths, Map<String, Integer> extremeRounds, int rounds,
            VariantTally tally) {
        for (Map.Entry<String, StrengthThird> entry : strengths.thirds().entrySet()) {
            String teamName = entry.getKey();
            StrengthThird third = entry.getValue();
            int teamExtremeRounds = extremeRounds.getOrDefault(teamName, 0);
            boolean saturated = isSaturated(teamExtremeRounds, rounds);
            ThirdTally thirdTally = tally.of(third);
            thirdTally.closeTeamSeason(saturated);
        }
    }

    private boolean isSaturated(int extremeRounds, int rounds) {
        return extremeRounds * PERCENT > MoraleReport.SATURATION_ROUNDS_PERCENT * rounds;
    }

    private void countStandings(Season season, SeasonStrengths strengths, VariantTally tally) {
        for (LeagueGroup group : season.league().groups()) {
            Standings standings = standingsCalculator.calculate(season, group);
            List<StandingsRow> rows = standings.rows();
            StandingsRow winner = rows.get(0);
            boolean strongestWon = strengths.groupStrongest().contains(winner.teamName());
            tally.closeGroupSeason(strongestWon);
            for (StandingsRow row : rows) {
                StrengthThird third = strengths.thirds().get(row.teamName());
                ThirdTally thirdTally = tally.of(third);
                thirdTally.addMatches(row.played(), row.points());
            }
        }
    }

    private SeasonStrengths strengthsOf(League league) {
        Map<String, StrengthThird> thirds = new LinkedHashMap<>();
        Set<String> groupStrongest = new LinkedHashSet<>();
        for (LeagueGroup group : league.groups()) {
            List<Squad> strongestFirst = squadsStrongestFirst(group);
            Squad strongest = strongestFirst.get(0);
            groupStrongest.add(strongest.name());
            for (int index = 0; index < strongestFirst.size(); index++) {
                StrengthThird third = thirdAt(index, strongestFirst.size());
                Squad squad = strongestFirst.get(index);
                thirds.put(squad.name(), third);
            }
        }
        return new SeasonStrengths(thirds, groupStrongest);
    }

    private List<Squad> squadsStrongestFirst(LeagueGroup group) {
        List<Squad> squads = group.teams().stream()
                .map(LeagueTeam::squad)
                .toList();
        return strengthMeter.strongestFirst(squads);
    }

    private StrengthThird thirdAt(int index, int groupSize) {
        int thirdSize = Math.max(1, groupSize / THIRDS);
        if (index < thirdSize) {
            return StrengthThird.STRONGEST;
        }
        if (index >= groupSize - thirdSize) {
            return StrengthThird.WEAKEST;
        }
        return StrengthThird.MIDDLE;
    }

    private static void requireASimulatorForEveryVariant(Map<MoraleVariant, LeagueSimulator> simulators) {
        Objects.requireNonNull(simulators, "simulators must not be null");
        for (MoraleVariant variant : MoraleVariant.values()) {
            if (!simulators.containsKey(variant)) {
                throw new IllegalArgumentException("a simulator is needed for the variant " + variant);
            }
        }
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

    private static MoraleProfile readProfile(String[] arguments) {
        Optional<String> maximumEffectText = optionText(arguments, MAX_EFFECT_OPTION);
        Optional<String> exponentText = optionText(arguments, EXPONENT_OPTION);
        if (maximumEffectText.isEmpty() && exponentText.isEmpty()) {
            return MoraleProfile.defaults();
        }
        MoraleCurve provisional = MoraleCurve.provisional();
        double maximumEffect = maximumEffectText.map(Double::parseDouble).orElse(provisional.maximumEffect());
        double exponent = exponentText.map(Double::parseDouble).orElse(provisional.exponent());
        MoraleCurve curve = new MoraleCurve(maximumEffect, exponent);
        return curve.moraleProfile();
    }

    private static Optional<String> optionText(String[] arguments, String option) {
        for (String argument : arguments) {
            if (argument.startsWith(option)) {
                int valueStart = option.length();
                String value = argument.substring(valueStart);
                return Optional.of(value);
            }
        }
        return Optional.empty();
    }

    private record SeasonStrengths(Map<String, StrengthThird> thirds, Set<String> groupStrongest) {
    }

    private static final class VariantTally {

        private final Map<StrengthThird, ThirdTally> thirds = new EnumMap<>(StrengthThird.class);
        private int groupSeasons;
        private int strongestWins;

        private VariantTally() {
            for (StrengthThird third : StrengthThird.values()) {
                ThirdTally thirdTally = new ThirdTally();
                thirds.put(third, thirdTally);
            }
        }

        private ThirdTally of(StrengthThird third) {
            return thirds.get(third);
        }

        private void closeGroupSeason(boolean strongestWon) {
            groupSeasons++;
            if (strongestWon) {
                strongestWins++;
            }
        }

        private VariantOutcome toOutcome(MoraleVariant variant) {
            List<ThirdOutcome> outcomes = new ArrayList<>();
            for (StrengthThird third : StrengthThird.values()) {
                ThirdTally thirdTally = thirds.get(third);
                ThirdOutcome outcome = thirdTally.toOutcome(third);
                outcomes.add(outcome);
            }
            return new VariantOutcome(variant, groupSeasons, strongestWins, outcomes);
        }
    }

    private static final class ThirdTally {

        private int teamSeasons;
        private int matches;
        private int points;
        private int saturatedTeamSeasons;
        private int observations;
        private int extremeObservations;
        private long tenthsSum;

        private void observe(int tenths, boolean extreme) {
            observations++;
            tenthsSum += tenths;
            if (extreme) {
                extremeObservations++;
            }
        }

        private void closeTeamSeason(boolean saturated) {
            teamSeasons++;
            if (saturated) {
                saturatedTeamSeasons++;
            }
        }

        private void addMatches(int played, int earnedPoints) {
            matches += played;
            points += earnedPoints;
        }

        private ThirdOutcome toOutcome(StrengthThird third) {
            return new ThirdOutcome(third, teamSeasons, matches, points, saturatedTeamSeasons, observations,
                    extremeObservations, tenthsSum);
        }
    }
}

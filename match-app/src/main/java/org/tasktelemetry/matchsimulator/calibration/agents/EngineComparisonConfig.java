package org.tasktelemetry.matchsimulator.calibration.agents;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;

record EngineComparisonConfig(Set<Section> sections, Samples samples, int threads, Set<PlayStyle> styles, long seed,
        Path teamsDirectory) {

    private static final String SECTIONS_OPTION = "--sections=";
    private static final String MATCHES_OPTION = "--matches=";
    private static final String THREADS_OPTION = "--threads=";
    private static final String STYLES_OPTION = "--styles=";
    private static final String SEED_OPTION = "--seed=";
    private static final String TEAMS_OPTION = "--teams=";
    private static final String LIST_SEPARATOR = ",";
    private static final int DEFAULT_THREADS = 2;
    private static final long DEFAULT_SEED = 42L;
    private static final String DEFAULT_TEAMS = "data/teams";

    enum Section {
        STRENGTH("forza"),
        STYLES("stili"),
        FORMATIONS("moduli"),
        TALENT("talento"),
        BEHAVIOUR("comportamento"),
        TIMING("tempo");

        private final String label;

        Section(String label) {
            this.label = label;
        }

        String label() {
            return label;
        }

        private static Section labelled(String label) {
            return Arrays.stream(values())
                    .filter(section -> section.label.equals(label))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("unknown section '" + label + "'"));
        }
    }

    record Samples(int perCase, int behaviour, int timing) {

        private static final int DEFAULT_PER_CASE = 2000;
        private static final int DEFAULT_BEHAVIOUR = 300;
        private static final int DEFAULT_TIMING = 30;

        Samples {
            boolean positive = perCase > 0 && behaviour > 0 && timing > 0;
            if (!positive) {
                throw new IllegalArgumentException("every number of matches must be at least 1");
            }
        }

        static Samples defaults() {
            return new Samples(DEFAULT_PER_CASE, DEFAULT_BEHAVIOUR, DEFAULT_TIMING);
        }

        static Samples uniform(int matches) {
            return new Samples(matches, matches, matches);
        }
    }

    EngineComparisonConfig {
        Objects.requireNonNull(sections, "sections must not be null");
        Objects.requireNonNull(samples, "samples must not be null");
        Objects.requireNonNull(styles, "styles must not be null");
        Objects.requireNonNull(teamsDirectory, "teams directory must not be null");
        if (threads < 1) {
            throw new IllegalArgumentException("threads must be at least 1, was " + threads);
        }
        sections = Collections.unmodifiableSet(sections);
        styles = Collections.unmodifiableSet(styles);
    }

    static EngineComparisonConfig parse(String[] arguments) {
        Set<Section> sections = EnumSet.allOf(Section.class);
        Samples samples = Samples.defaults();
        int threads = DEFAULT_THREADS;
        Set<PlayStyle> styles = EnumSet.allOf(PlayStyle.class);
        long seed = DEFAULT_SEED;
        Path teamsDirectory = Path.of(DEFAULT_TEAMS);
        for (String argument : arguments) {
            if (argument.startsWith(SECTIONS_OPTION)) {
                sections = sectionsIn(argument);
            } else if (argument.startsWith(MATCHES_OPTION)) {
                String value = valueOf(argument, MATCHES_OPTION);
                int matches = Integer.parseInt(value);
                samples = Samples.uniform(matches);
            } else if (argument.startsWith(THREADS_OPTION)) {
                String value = valueOf(argument, THREADS_OPTION);
                threads = Integer.parseInt(value);
            } else if (argument.startsWith(STYLES_OPTION)) {
                styles = stylesIn(argument);
            } else if (argument.startsWith(SEED_OPTION)) {
                String value = valueOf(argument, SEED_OPTION);
                seed = Long.parseLong(value);
            } else if (argument.startsWith(TEAMS_OPTION)) {
                String value = valueOf(argument, TEAMS_OPTION);
                teamsDirectory = Path.of(value);
            } else {
                throw new IllegalArgumentException("unknown option '" + argument + "'");
            }
        }
        return new EngineComparisonConfig(sections, samples, threads, styles, seed, teamsDirectory);
    }

    private static Set<Section> sectionsIn(String argument) {
        Set<Section> sections = EnumSet.noneOf(Section.class);
        String value = valueOf(argument, SECTIONS_OPTION);
        for (String label : value.split(LIST_SEPARATOR)) {
            Section section = Section.labelled(label);
            sections.add(section);
        }
        return sections;
    }

    private static Set<PlayStyle> stylesIn(String argument) {
        Set<PlayStyle> styles = EnumSet.noneOf(PlayStyle.class);
        String value = valueOf(argument, STYLES_OPTION);
        for (String name : value.split(LIST_SEPARATOR)) {
            String constantName = name.toUpperCase(Locale.ROOT);
            PlayStyle style = PlayStyle.valueOf(constantName);
            styles.add(style);
        }
        return styles;
    }

    private static String valueOf(String argument, String option) {
        int valueStart = option.length();
        return argument.substring(valueStart);
    }
}

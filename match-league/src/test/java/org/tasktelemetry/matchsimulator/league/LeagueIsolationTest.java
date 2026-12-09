package org.tasktelemetry.matchsimulator.league;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

class LeagueIsolationTest {

    private static final List<String> ALLOWED_IMPORT_PREFIXES = List.of(
            "java.",
            "tools.jackson.",
            "com.fasterxml.jackson.annotation.",
            "org.tasktelemetry.matchsimulator.");

    private static final List<String> ALLOWED_JAVA_IO_TYPES = List.of(
            "InputStream",
            "OutputStream",
            "Reader",
            "BufferedReader",
            "InputStreamReader",
            "StringReader",
            "Writer",
            "OutputStreamWriter",
            "IOException",
            "UncheckedIOException",
            "ByteArrayInputStream",
            "ByteArrayOutputStream");

    private static final Pattern IMPORT = Pattern.compile(
            "^\\s*import\\s+(?:static\\s+)?([\\w.]+(?:\\.\\*)?)\\s*;", Pattern.MULTILINE);
    private static final Pattern JAVA_IO_USE = Pattern.compile("\\bjava\\s*\\.\\s*io\\s*\\.\\s*(\\w+|\\*)");
    private static final Pattern GROUPING_BY = Pattern.compile("\\bCollectors\\s*\\.\\s*groupingBy\\s*\\(");

    private static final List<Prohibition> FILES_NETWORK_AND_CONSOLE = List.of(
            Prohibition.of("\\bjava\\s*\\.\\s*nio\\s*\\.\\s*file\\b", "java.nio.file is forbidden in the league"),
            Prohibition.of("\\bjava\\s*\\.\\s*net\\b", "java.net is forbidden in the league"),
            Prohibition.of("\\bSystem\\s*\\.\\s*(?:out|err)\\b", "System.out and System.err are forbidden in the league"));

    private static final List<Prohibition> RANDOMNESS_SOURCES = List.of(
            Prohibition.of("\\bMath\\s*\\.\\s*random\\b", "Math.random is not seeded"),
            Prohibition.of("\\bRandom\\b", "java.util.Random has no specified algorithm"),
            Prohibition.of("\\bSecureRandom\\b", "SecureRandom cannot be seeded"),
            Prohibition.of("\\bThreadLocalRandom\\b", "ThreadLocalRandom cannot be seeded"),
            Prohibition.of("\\bSplittableRandom\\b", "SplittableRandom has no specified algorithm"),
            Prohibition.of("\\bRandomGenerator\\s*\\.\\s*getDefault\\b", "the default generator is not reproducible"));

    private static final List<Prohibition> GENERATOR_FACTORY = List.of(
            Prohibition.of("\\bRandomGeneratorFactory\\b", "the generator factory belongs only to MatchRandom"),
            Prohibition.of("\\bRandomGenerator\\s*\\.\\s*of\\b", "the generator factory belongs only to MatchRandom"));

    private static final List<Prohibition> UNORDERED_COLLECTIONS = List.of(
            Prohibition.of("\\b(?:HashMap|HashSet|Hashtable|ConcurrentHashMap|IdentityHashMap|WeakHashMap)\\b",
                    "iteration order is not guaranteed"),
            Prohibition.of("\\bMap\\s*\\.\\s*(?:of|ofEntries|copyOf)\\b", "Map factories have no guaranteed order"),
            Prohibition.of("\\bSet\\s*\\.\\s*(?:of|copyOf)\\b", "Set factories have no guaranteed order"),
            Prohibition.of("\\bCollectors\\s*\\.\\s*(?:toMap|toSet|toUnmodifiableMap|toUnmodifiableSet)\\b",
                    "this collector has no guaranteed order"),
            Prohibition.of("import\\s+static\\s+java\\.util\\.stream\\.Collectors\\s*\\.",
                    "use Collectors qualified, so that the ordering guard can see the call"));

    private final LeagueSources sources = new LeagueSources();

    @Test
    void leagueSourcesAreFound() {
        assertThat(sources.mainSources()).isNotEmpty();
    }

    @Test
    void theAvailabilityClassesAreAmongTheCheckedSources() {
        boolean includesAvailability = sources.mainSources().stream()
                .anyMatch(file -> file.path().contains("/availability/"));

        assertThat(includesAvailability).isTrue();
    }

    @Test
    void leagueImportsOnlyJavaJacksonAndTheProjectModules() {
        assertThat(violationsInLeague(this::importViolations)).isEmpty();
    }

    @Test
    void leagueUsesOnlyStreamTypesOfJavaIo() {
        assertThat(violationsInLeague(this::javaIoViolations)).isEmpty();
    }

    @Test
    void leagueUsesNoFilesNetworkOrConsole() {
        assertThat(violationsInLeague(file -> findAll(FILES_NETWORK_AND_CONSOLE, file))).isEmpty();
    }

    @Test
    void leagueHasNoRandomnessSourceAndNoGeneratorFactory() {
        assertThat(violationsInLeague(file -> findAll(RANDOMNESS_SOURCES, file))).isEmpty();
        assertThat(violationsInLeague(file -> findAll(GENERATOR_FACTORY, file))).isEmpty();
    }

    @Test
    void leagueUsesOnlyCollectionsWithGuaranteedOrder() {
        assertThat(violationsInLeague(this::unorderedCollectionViolations)).isEmpty();
    }

    @Test
    void importGuardAcceptsJavaJacksonAndTheProjectModules() {
        SourceFile file = source("""
                import static java.util.Objects.requireNonNull;
                import java.util.*;
                import tools.jackson.databind.ObjectMapper;
                import com.fasterxml.jackson.annotation.JsonProperty;
                import org.tasktelemetry.matchsimulator.engine.team.Team;
                import org.tasktelemetry.matchsimulator.live.teamfile.TeamFileReader;
                """);

        assertThat(importViolations(file)).isEmpty();
    }

    @Test
    void importGuardRejectsAnyOtherPackage() {
        SourceFile file = source("""
                import javax.xml.parsers.DocumentBuilder;
                import com.fasterxml.jackson.databind.ObjectMapper;
                import android.os.Bundle;
                import org.apache.commons.lang3.StringUtils;
                """);

        assertThat(importViolations(file)).hasSize(4);
    }

    @Test
    void javaIoGuardAcceptsTheStreamTypes() {
        SourceFile file = source("""
                import java.io.InputStream;
                import java.io.OutputStream;
                import java.io.Reader;
                import java.io.BufferedReader;
                import java.io.InputStreamReader;
                import java.io.StringReader;
                import java.io.Writer;
                import java.io.OutputStreamWriter;
                import java.io.IOException;
                import java.io.UncheckedIOException;
                import java.io.ByteArrayInputStream;
                import java.io.ByteArrayOutputStream;
                java.io.InputStream in;
                """);

        assertThat(javaIoViolations(file)).isEmpty();
    }

    @Test
    void javaIoGuardRejectsFilesWildcardsAndEveryOtherType() {
        SourceFile file = source("""
                import java.io.File;
                import java.io.FileInputStream;
                import java.io.*;
                import java.io.PrintStream;
                java.io.File f;
                """);

        assertThat(javaIoViolations(file)).hasSize(5);
    }

    @Test
    void filesNetworkAndConsoleGuardRejectsNioFilesNetworkAndConsole() {
        SourceFile file = source("""
                import java.nio.file.Files;
                Path p = java.nio.file.Path.of("x");
                java.net.URI u;
                System.out.println("x");
                System.err.println("x");
                """);

        assertThat(findAll(FILES_NETWORK_AND_CONSOLE, file)).hasSize(5);
    }

    @Test
    void randomnessGuardRejectsEveryForbiddenSource() {
        SourceFile file = source("""
                double a = Math.random();
                java.util.Random b = new Random(1);
                SecureRandom c;
                ThreadLocalRandom d;
                SplittableRandom e;
                RandomGenerator f = RandomGenerator.getDefault();
                """);

        assertThat(findAll(RANDOMNESS_SOURCES, file)).hasSize(7);
    }

    @Test
    void randomnessGuardAcceptsTheSeededGeneratorTypes() {
        SourceFile file = source("""
                MatchRandom random = new MatchRandom(42L);
                RandomGenerator generator = random.generator();
                """);

        assertThat(findAll(RANDOMNESS_SOURCES, file)).isEmpty();
    }

    @Test
    void generatorFactoryGuardRejectsTheFactoryEverywhere() {
        SourceFile file = source("""
                RandomGeneratorFactory.of("L64X128MixRandom");
                RandomGenerator.of("L64X128MixRandom");
                """);

        assertThat(findAll(GENERATOR_FACTORY, file)).hasSize(2);
    }

    @Test
    void guardsIgnoreCommentsAndStrings() {
        SourceFile file = source("""
                // java.io.File, java.nio.file.Files, Math.random and HashMap are not allowed here
                String text = "System.out.println(new Random()) java.io.File";
                """);

        assertThat(javaIoViolations(file)).isEmpty();
        assertThat(findAll(FILES_NETWORK_AND_CONSOLE, file)).isEmpty();
        assertThat(findAll(RANDOMNESS_SOURCES, file)).isEmpty();
        assertThat(unorderedCollectionViolations(file)).isEmpty();
    }

    @Test
    void orderGuardRejectsUnorderedStructures() {
        SourceFile file = source("""
                Map<String, Integer> a = new HashMap<>();
                Set<String> b = new HashSet<>();
                Map<String, Integer> c = Map.of("a", 1);
                Set<String> d = Set.of("a");
                Map<String, Integer> e = Map.copyOf(a);
                Set<String> f = Set.copyOf(b);
                Collectors.toMap(x, y);
                Collectors.toSet();
                Collectors.groupingBy(Foo::bar);
                """);

        assertThat(unorderedCollectionViolations(file)).hasSize(9);
    }

    @Test
    void orderGuardAcceptsStructuresWithGuaranteedOrder() {
        SourceFile file = source("""
                Map<Role, Integer> a = new EnumMap<>(Role.class);
                Set<Role> b = EnumSet.noneOf(Role.class);
                Map<String, Integer> c = new LinkedHashMap<>();
                Set<String> d = new LinkedHashSet<>();
                Map<String, Integer> e = new TreeMap<>();
                List<String> f = List.of("a");
                var g = items.stream().collect(Collectors.groupingBy(Foo::bar, LinkedHashMap::new, Collectors.toList()));
                """);

        assertThat(unorderedCollectionViolations(file)).isEmpty();
    }

    private List<String> violationsInLeague(Function<SourceFile, List<String>> rule) {
        return sources.mainSources().stream()
                .flatMap(file -> rule.apply(file).stream())
                .toList();
    }

    private List<String> findAll(List<Prohibition> prohibitions, SourceFile file) {
        return prohibitions.stream()
                .flatMap(prohibition -> prohibition.findIn(file).stream())
                .toList();
    }

    private List<String> importViolations(SourceFile file) {
        List<String> violations = new ArrayList<>();
        Matcher imports = IMPORT.matcher(file.code());
        while (imports.find()) {
            String imported = imports.group(1);
            if (!isAllowedImport(imported)) {
                int line = file.lineOf(imports.start(1));
                violations.add(file.path() + ":" + line
                        + " - import outside java.*, Jackson and the project modules: " + imported);
            }
        }
        return violations;
    }

    private boolean isAllowedImport(String imported) {
        return ALLOWED_IMPORT_PREFIXES.stream()
                .anyMatch(imported::startsWith);
    }

    private List<String> javaIoViolations(SourceFile file) {
        List<String> violations = new ArrayList<>();
        Matcher uses = JAVA_IO_USE.matcher(file.code());
        while (uses.find()) {
            String type = uses.group(1);
            if (!ALLOWED_JAVA_IO_TYPES.contains(type)) {
                int line = file.lineOf(uses.start());
                violations.add(file.path() + ":" + line + " - java.io type outside the stream types: " + type);
            }
        }
        return violations;
    }

    private List<String> unorderedCollectionViolations(SourceFile file) {
        List<String> violations = new ArrayList<>(findAll(UNORDERED_COLLECTIONS, file));
        violations.addAll(groupingByWithoutSupplier(file));
        return violations;
    }

    private List<String> groupingByWithoutSupplier(SourceFile file) {
        List<String> violations = new ArrayList<>();
        Matcher calls = GROUPING_BY.matcher(file.code());
        while (calls.find()) {
            int arguments = argumentCount(file.code(), calls.end());
            if (arguments < 3) {
                int line = file.lineOf(calls.start());
                violations.add(file.path() + ":" + line + " - Collectors.groupingBy needs a map supplier");
            }
        }
        return violations;
    }

    private int argumentCount(String code, int afterOpeningParenthesis) {
        int depth = 1;
        int separators = 0;
        for (int position = afterOpeningParenthesis; position < code.length() && depth > 0; position++) {
            char character = code.charAt(position);
            if (character == '(') {
                depth++;
            } else if (character == ')') {
                depth--;
            } else if (character == ',' && depth == 1) {
                separators++;
            }
        }
        return separators + 1;
    }

    private SourceFile source(String text) {
        return SourceFile.fromText("org/tasktelemetry/matchsimulator/league/Sample.java", text);
    }
}

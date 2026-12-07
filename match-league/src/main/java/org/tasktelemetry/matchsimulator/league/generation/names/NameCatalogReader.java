package org.tasktelemetry.matchsimulator.league.generation.names;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class NameCatalogReader {

    private static final String RESOURCE_DIRECTORY = "/league/names/";
    private static final String PLACES_FILE = "places.txt";
    private static final String CLUB_PATTERNS_FILE = "club-patterns.txt";
    private static final String FIRST_NAMES_FILE = "first-names.txt";
    private static final String LAST_NAMES_FILE = "last-names.txt";

    private NameCatalogReader() {
    }

    public static NameCatalogReader standard() {
        return new NameCatalogReader();
    }

    public NameCatalog read() {
        List<String> places = readEntries(PLACES_FILE);
        List<String> clubPatterns = readEntries(CLUB_PATTERNS_FILE);
        List<String> firstNames = readEntries(FIRST_NAMES_FILE);
        List<String> lastNames = readEntries(LAST_NAMES_FILE);
        return new NameCatalog(places, clubPatterns, firstNames, lastNames);
    }

    List<String> parse(String fileName, BufferedReader reader) {
        List<String> entries = reader.lines()
                .map(String::strip)
                .filter(line -> !line.isEmpty())
                .toList();
        if (entries.isEmpty()) {
            throw new IllegalStateException("Name catalog is empty: " + fileName);
        }
        Optional<String> duplicate = findDuplicate(entries);
        if (duplicate.isPresent()) {
            throw new IllegalStateException(
                    "Name catalog " + fileName + " contains a duplicate entry: " + duplicate.get());
        }
        return entries;
    }

    private List<String> readEntries(String fileName) {
        String resourceName = RESOURCE_DIRECTORY + fileName;
        try (InputStream stream = NameCatalogReader.class.getResourceAsStream(resourceName)) {
            if (stream == null) {
                throw new IllegalStateException("Name catalog resource not found: " + fileName);
            }
            InputStreamReader streamReader = new InputStreamReader(stream, StandardCharsets.UTF_8);
            BufferedReader reader = new BufferedReader(streamReader);
            return parse(fileName, reader);
        } catch (IOException | UncheckedIOException e) {
            throw new IllegalStateException("Name catalog cannot be read: " + fileName, e);
        }
    }

    private Optional<String> findDuplicate(List<String> entries) {
        List<String> seen = new ArrayList<>();
        for (String entry : entries) {
            if (seen.contains(entry)) {
                return Optional.of(entry);
            }
            seen.add(entry);
        }
        return Optional.empty();
    }
}

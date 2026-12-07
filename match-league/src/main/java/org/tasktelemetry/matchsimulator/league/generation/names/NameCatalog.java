package org.tasktelemetry.matchsimulator.league.generation.names;

import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

public record NameCatalog(
        List<String> cities,
        List<String> suffixes,
        List<String> firstNames,
        List<String> lastNames) {

    public static final int MAX_CITY_LENGTH = 13;
    public static final int MAX_SUFFIX_LENGTH = 10;

    private static final Pattern CITY_FORM = Pattern.compile("[A-Z][a-z]+( [A-Z][a-z]+)?");
    private static final Pattern SUFFIX_FORM = Pattern.compile("[A-Z][a-z]*s");

    public NameCatalog {
        Objects.requireNonNull(cities, "cities must not be null");
        Objects.requireNonNull(suffixes, "suffixes must not be null");
        Objects.requireNonNull(firstNames, "firstNames must not be null");
        Objects.requireNonNull(lastNames, "lastNames must not be null");
        cities = List.copyOf(cities);
        suffixes = List.copyOf(suffixes);
        firstNames = List.copyOf(firstNames);
        lastNames = List.copyOf(lastNames);
        requireValidCities(cities);
        requireValidSuffixes(suffixes);
    }

    private static void requireValidCities(List<String> cities) {
        for (String city : cities) {
            if (!isValidCity(city)) {
                throw new IllegalArgumentException(
                        "city must be one or two capitalized ASCII words of at most "
                                + MAX_CITY_LENGTH + " characters: " + city);
            }
        }
    }

    private static void requireValidSuffixes(List<String> suffixes) {
        for (String suffix : suffixes) {
            if (!isValidSuffix(suffix)) {
                throw new IllegalArgumentException(
                        "suffix must be one capitalized ASCII plural word ending with s, of at most "
                                + MAX_SUFFIX_LENGTH + " characters: " + suffix);
            }
        }
    }

    private static boolean isValidCity(String city) {
        boolean withinLength = city.length() <= MAX_CITY_LENGTH;
        boolean hasValidForm = CITY_FORM.matcher(city).matches();
        return withinLength && hasValidForm;
    }

    private static boolean isValidSuffix(String suffix) {
        boolean withinLength = suffix.length() <= MAX_SUFFIX_LENGTH;
        boolean hasValidForm = SUFFIX_FORM.matcher(suffix).matches();
        return withinLength && hasValidForm;
    }
}

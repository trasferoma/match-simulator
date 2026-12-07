package org.tasktelemetry.matchsimulator.league.generation.names;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.io.BufferedReader;
import java.io.StringReader;
import java.util.List;

import org.junit.jupiter.api.Test;

class NameCatalogReaderTest {

    private static final int MINIMUM_CITIES = 180;
    private static final int MINIMUM_SUFFIXES = 120;
    private static final int MINIMUM_FIRST_NAMES = 60;
    private static final int MINIMUM_LAST_NAMES = 60;

    private final NameCatalogReader reader = NameCatalogReader.standard();

    @Test
    void standardCatalogsHaveEnoughEntries() {
        NameCatalog catalog = reader.read();

        assertThat(catalog.cities()).hasSizeGreaterThanOrEqualTo(MINIMUM_CITIES);
        assertThat(catalog.suffixes()).hasSizeGreaterThanOrEqualTo(MINIMUM_SUFFIXES);
        assertThat(catalog.firstNames()).hasSizeGreaterThanOrEqualTo(MINIMUM_FIRST_NAMES);
        assertThat(catalog.lastNames()).hasSizeGreaterThanOrEqualTo(MINIMUM_LAST_NAMES);
    }

    @Test
    void standardCatalogsHaveNoBlankOrDuplicateEntries() {
        NameCatalog catalog = reader.read();

        for (List<String> entries : allEntries(catalog)) {
            assertThat(entries).doesNotHaveDuplicates();
            assertThat(entries).noneMatch(String::isBlank);
        }
    }

    @Test
    void everyStandardCityAndSuffixHasTheRequiredForm() {
        NameCatalog catalog = reader.read();

        assertThat(catalog.cities()).allMatch(city -> city.length() <= NameCatalog.MAX_CITY_LENGTH);
        assertThat(catalog.suffixes()).allMatch(suffix -> suffix.length() <= NameCatalog.MAX_SUFFIX_LENGTH);
        assertThat(catalog.suffixes()).allMatch(suffix -> suffix.endsWith("s"));
    }

    @Test
    void parseIgnoresBlankLinesAndSurroundingSpaces() {
        BufferedReader source = lines("Alpha\n\n  Beta  \n   \nGamma\n");

        List<String> entries = reader.parse("test.txt", source);

        assertThat(entries).containsExactly("Alpha", "Beta", "Gamma");
    }

    @Test
    void parseRejectsAnEmptyCatalogNamingTheFile() {
        BufferedReader source = lines("\n   \n");

        assertThatIllegalStateException()
                .isThrownBy(() -> reader.parse("empty.txt", source))
                .withMessageContaining("empty.txt");
    }

    @Test
    void parseRejectsADuplicateEntryNamingTheFileAndTheEntry() {
        BufferedReader source = lines("Alpha\nBeta\nAlpha\n");

        assertThatIllegalStateException()
                .isThrownBy(() -> reader.parse("duplicates.txt", source))
                .withMessageContaining("duplicates.txt")
                .withMessageContaining("Alpha");
    }

    @Test
    void catalogAcceptsOneWordAndTwoWordCities() {
        NameCatalog catalog = catalogWith(List.of("Lilliput", "Monte Cassino"), List.of("Dragons"));

        assertThat(catalog.cities()).containsExactly("Lilliput", "Monte Cassino");
    }

    @Test
    void catalogRejectsACityWithAnInvalidForm() {
        List<String> invalidCities = List.of(
                "lilliput", "Saint-Malo", "Citta2", "Città", "Monte Cassino Alto", "L", "Lilliput  Alto");

        for (String invalidCity : invalidCities) {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> catalogWith(List.of(invalidCity), List.of("Dragons")))
                    .withMessageContaining(invalidCity);
        }
    }

    @Test
    void catalogRejectsACityLongerThanTheLimit() {
        String longCity = "Abcdefghijklmn";

        assertThatIllegalArgumentException()
                .isThrownBy(() -> catalogWith(List.of(longCity), List.of("Dragons")))
                .withMessageContaining(longCity);
    }

    @Test
    void catalogAcceptsACityOfExactlyTheLimit() {
        String limitCity = "Abcdefghijklm";

        NameCatalog catalog = catalogWith(List.of(limitCity), List.of("Dragons"));

        assertThat(catalog.cities()).containsExactly(limitCity);
    }

    @Test
    void catalogRejectsASuffixWithAnInvalidForm() {
        List<String> invalidSuffixes = List.of("Dragon", "dragons", "Red Dragons", "Dragons2", "Drag-ons");

        for (String invalidSuffix : invalidSuffixes) {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> catalogWith(List.of("Lilliput"), List.of(invalidSuffix)))
                    .withMessageContaining(invalidSuffix);
        }
    }

    @Test
    void catalogRejectsASuffixLongerThanTheLimit() {
        String longSuffix = "Abcdefghijs";

        assertThatIllegalArgumentException()
                .isThrownBy(() -> catalogWith(List.of("Lilliput"), List.of(longSuffix)))
                .withMessageContaining(longSuffix);
    }

    @Test
    void catalogAcceptsASuffixOfExactlyTheLimit() {
        String limitSuffix = "Abcdefghis";

        NameCatalog catalog = catalogWith(List.of("Lilliput"), List.of(limitSuffix));

        assertThat(catalog.suffixes()).containsExactly(limitSuffix);
    }

    private static NameCatalog catalogWith(List<String> cities, List<String> suffixes) {
        List<String> names = List.of("Marco");
        return new NameCatalog(cities, suffixes, names, names);
    }

    private static BufferedReader lines(String text) {
        StringReader stringReader = new StringReader(text);
        return new BufferedReader(stringReader);
    }

    private static List<List<String>> allEntries(NameCatalog catalog) {
        return List.of(catalog.cities(), catalog.suffixes(), catalog.firstNames(), catalog.lastNames());
    }
}

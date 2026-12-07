package org.tasktelemetry.matchsimulator.league.generation.names;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.io.BufferedReader;
import java.io.StringReader;
import java.util.List;

import org.junit.jupiter.api.Test;

class NameCatalogReaderTest {

    private static final int MINIMUM_PLACES = 60;
    private static final int MINIMUM_CLUB_PATTERNS = 20;
    private static final int MINIMUM_FIRST_NAMES = 60;
    private static final int MINIMUM_LAST_NAMES = 60;

    private final NameCatalogReader reader = NameCatalogReader.standard();

    @Test
    void standardCatalogsHaveEnoughEntries() {
        NameCatalog catalog = reader.read();

        assertThat(catalog.places()).hasSizeGreaterThanOrEqualTo(MINIMUM_PLACES);
        assertThat(catalog.clubPatterns()).hasSizeGreaterThanOrEqualTo(MINIMUM_CLUB_PATTERNS);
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
    void everyStandardClubPatternContainsThePlacePlaceholder() {
        NameCatalog catalog = reader.read();

        assertThat(catalog.clubPatterns()).allMatch(pattern -> pattern.contains("{0}"));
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
    void catalogRejectsAClubPatternWithoutThePlacePlaceholder() {
        List<String> places = List.of("Valdoria");
        List<String> patterns = List.of("Atletico");
        List<String> names = List.of("Marco");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new NameCatalog(places, patterns, names, names))
                .withMessageContaining("Atletico");
    }

    private static BufferedReader lines(String text) {
        StringReader stringReader = new StringReader(text);
        return new BufferedReader(stringReader);
    }

    private static List<List<String>> allEntries(NameCatalog catalog) {
        return List.of(catalog.places(), catalog.clubPatterns(), catalog.firstNames(), catalog.lastNames());
    }
}

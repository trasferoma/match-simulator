package org.tasktelemetry.matchsimulator.calibration.league;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.generation.names.NameCatalog;
import org.tasktelemetry.matchsimulator.league.generation.names.NameCatalogReader;

class FictionalNamesTest {

    private static final String ACCENT_MARKS = "\\p{M}+";
    private static final String NON_ALPHANUMERIC = "[^a-z0-9]+";

    @Test
    void noGenerableTeamNameCoincidesWithARealClub() {
        NameCatalog catalog = NameCatalogReader.standard().read();
        List<String> generable = generableTeamNames(catalog);
        List<String> realClubs = new RealStandingsCurveReader().readClubNames(calibrationDirectory());

        List<String> coinciding = coincidingWithRealClubs(generable, realClubs);

        assertThat(realClubs).isNotEmpty();
        assertThat(generable).isNotEmpty();
        assertThat(coinciding).as("generable team names equal to a real club").isEmpty();
    }

    @Test
    void normalizationIgnoresCaseAccentsAndPunctuation() {
        assertThat(normalized("Atlético  Milano")).isEqualTo(normalized("ATLETICO-milano"));
    }

    @Test
    void aGenerableNameEqualToARealClubIsDetectedIgnoringCaseAndAccents() {
        List<String> generable = List.of("Unione Napoli", "ATLETICO roma");
        List<String> realClubs = List.of("Atlético Roma", "Juventus");

        List<String> coinciding = coincidingWithRealClubs(generable, realClubs);

        assertThat(coinciding).containsExactly("ATLETICO roma");
    }

    private static List<String> coincidingWithRealClubs(List<String> generable, List<String> realClubs) {
        List<String> normalizedRealClubs = realClubs.stream()
                .map(FictionalNamesTest::normalized)
                .toList();
        return generable.stream()
                .filter(name -> normalizedRealClubs.contains(normalized(name)))
                .toList();
    }

    private static List<String> generableTeamNames(NameCatalog catalog) {
        List<String> places = catalog.places();
        return catalog.clubPatterns().stream()
                .flatMap(pattern -> places.stream().map(place -> pattern.replace(NameCatalog.PLACE_PLACEHOLDER, place)))
                .toList();
    }

    private static String normalized(String name) {
        String decomposed = Normalizer.normalize(name, Normalizer.Form.NFD);
        String withoutAccents = decomposed.replaceAll(ACCENT_MARKS, "");
        String lowerCase = withoutAccents.toLowerCase(Locale.ROOT);
        return lowerCase.replaceAll(NON_ALPHANUMERIC, "");
    }

    private static Path calibrationDirectory() {
        String value = System.getProperty("calibration.dir");
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("system property calibration.dir is not set: Surefire of match-app"
                    + " sets it");
        }
        return Path.of(value);
    }
}

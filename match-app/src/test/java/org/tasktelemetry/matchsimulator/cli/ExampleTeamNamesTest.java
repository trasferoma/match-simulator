package org.tasktelemetry.matchsimulator.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.league.generation.names.NameCatalog;
import org.tasktelemetry.matchsimulator.league.generation.names.NameCatalogReader;
import org.tasktelemetry.matchsimulator.narration.TeamShortNameConverter;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileReader;

class ExampleTeamNamesTest {

    private static final String NAME_SEPARATOR = " ";

    private static NameCatalog catalog;

    private final TeamFileReader reader = TeamFileReader.italian();
    private final TeamShortNameConverter converter = new TeamShortNameConverter();

    @BeforeAll
    static void readCatalog() {
        catalog = NameCatalogReader.standard().read();
    }

    @Test
    void exampleTeamNamesAreCityAndSuffixWithDifferentInitials() {
        String homeName = nameOf(CliRun.homeFile());
        String awayName = nameOf(CliRun.awayFile());

        assertThat(homeName).satisfies(this::isCityAndSuffixFromTheLists);
        assertThat(awayName).satisfies(this::isCityAndSuffixFromTheLists);
        assertThat(converter.shortNameOf(homeName)).isNotEqualTo(converter.shortNameOf(awayName));
    }

    private String nameOf(Path file) {
        Squad squad = reader.read(file);
        return squad.name();
    }

    private void isCityAndSuffixFromTheLists(String fullName) {
        int separatorIndex = fullName.lastIndexOf(NAME_SEPARATOR);
        String city = fullName.substring(0, separatorIndex);
        String suffix = fullName.substring(separatorIndex + 1);

        assertThat(catalog.cities()).contains(city);
        assertThat(catalog.suffixes()).contains(suffix);
    }
}

package org.tasktelemetry.matchsimulator.league.generation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;

class GenerationReferenceTest {

    private static final String SEED_1_DIGEST =
            "60c47f36f817993bc454f77dd891623366dfdf839634773b26e7edb1f7b0ca5a";

    private static final List<String> SEED_1_FIRST_GROUP_TEAMS = List.of(
            "Wellbridge Horizons",
            "Reykjavik Pilots",
            "Kalevala Scorpions",
            "Buenos Ayres Yetis",
            "Chaseborough Vipers",
            "Ithaca Foxes",
            "Antenora Puffins",
            "Gaeta Xebecs",
            "Illyria Toucans",
            "Weatherbury Rapids",
            "Wintoncester Tigers",
            "Budmouth Tuskers",
            "Xanadu Harriers",
            "Atlantis Eclipses",
            "Kazeh Hawks",
            "Paraguay Monarchs",
            "Surinam Owls",
            "Stromboli Herons",
            "Sariola Cougars",
            "Corioli Lancers");

    private static final List<String> SEED_1_FIRST_TEAM_PLAYERS = List.of(
            "Enrico Mastrangeli GOALKEEPER 25 68,64,68,66,83,66,78,92,72",
            "Sergio Scaglietti DEFENDER 23 66,63,63,77,83,71,78,58,70",
            "Andrea Fiorsanti DEFENDER 34 68,61,63,77,78,72,77,55,70",
            "Michele Quintavalle DEFENDER 30 68,68,66,82,84,76,81,63,73",
            "Corrado Zambelloni DEFENDER 32 71,67,65,80,83,74,82,63,72",
            "Enrico Garbinelli MIDFIELDER 32 81,80,70,77,77,73,65,46,80",
            "Bruno Ferrandini MIDFIELDER 31 85,82,71,80,79,78,72,49,81",
            "Claudio Spadolini MIDFIELDER 30 87,80,76,75,74,74,72,47,81",
            "Mauro Landriani MIDFIELDER 18 77,74,67,71,67,68,59,39,73",
            "Diego Lanfrancoli FORWARD 19 67,78,78,52,66,76,69,44,62",
            "Damiano Dalmonte FORWARD 27 77,82,86,58,77,83,78,46,69",
            "Oscar Mezzanotti GOALKEEPER 33 70,67,63,66,78,66,78,86,71",
            "Ugo Grimaldesi DEFENDER 25 70,66,65,84,83,70,77,59,72",
            "Emanuele Sbarbaro DEFENDER 33 71,63,66,79,82,69,78,62,71",
            "Damiano Rossiglioni MIDFIELDER 24 83,75,68,76,74,76,64,45,79",
            "Nicola Lazzarotti MIDFIELDER 26 86,79,70,77,76,78,67,50,81",
            "Davide Sbarbaro FORWARD 19 68,74,75,55,65,71,70,40,62",
            "Leonardo Ercolasi FORWARD 33 71,80,82,58,73,80,75,50,67",
            "Renato Calvarano DEFENDER 31 73,69,68,80,84,72,81,62,73",
            "Gianni Bonfantini DEFENDER 32 72,63,67,80,85,74,82,60,72",
            "Vincenzo Dondoli MIDFIELDER 28 88,80,76,77,79,77,72,52,81");

    private static final List<String> SEED_1_FIRST_GROUP_ROUND_ONE = List.of(
            "Budmouth Tuskers-Paraguay Monarchs",
            "Gaeta Xebecs-Kalevala Scorpions",
            "Sariola Cougars-Kazeh Hawks",
            "Xanadu Harriers-Corioli Lancers",
            "Surinam Owls-Wintoncester Tigers",
            "Antenora Puffins-Illyria Toucans",
            "Reykjavik Pilots-Buenos Ayres Yetis",
            "Ithaca Foxes-Chaseborough Vipers",
            "Atlantis Eclipses-Weatherbury Rapids",
            "Wellbridge Horizons-Stromboli Herons");

    private static final String SEED_42_DIGEST =
            "1122a9511cb1852d2fb4cd0c154421c579bd04c24d0733b76ca24578e11081bb";

    private static final List<String> SEED_42_FIRST_GROUP_TEAMS = List.of(
            "Khanhiwara Tornadoes",
            "Wessex Orcas",
            "Sais Goblins",
            "Christminster Uhlans",
            "Nangasac Jesters",
            "Scheria Mustangs",
            "Pharos Tuskers",
            "Aulis Colts",
            "Cordova Yaks",
            "Corioli Raiders",
            "Trantridge Badgers",
            "Cambalu Whalers",
            "Delos Dragons",
            "Dunsinane Bulldogs",
            "Caina Engines",
            "Cameliard Swans",
            "Altona Gryphons",
            "Illyria Claws",
            "Tribnia Phoenixes",
            "Alba Longa Paladins");

    private static final List<String> SEED_42_FIRST_TEAM_PLAYERS = List.of(
            "Gianni Montecorvi GOALKEEPER 27 70,66,68,68,81,68,81,89,74",
            "Angelo Rossiglioni DEFENDER 34 70,66,64,81,84,68,79,58,71",
            "Marco Fiorsanti DEFENDER 31 75,69,66,83,86,77,80,59,74",
            "Guido Viscardesi DEFENDER 30 69,71,69,84,86,73,82,65,74",
            "Gaetano Capriotti DEFENDER 19 66,61,57,74,77,68,75,53,67",
            "Emanuele Valentinelli MIDFIELDER 36 81,75,68,74,75,74,62,46,77",
            "Raffaele Dellamora MIDFIELDER 25 88,80,74,79,78,78,69,52,81",
            "Leonardo Rossiglioni MIDFIELDER 26 88,83,76,77,80,78,71,50,82",
            "Paolo Brunamonti MIDFIELDER 26 86,77,72,77,77,79,73,48,82",
            "Elio Salvetrini FORWARD 18 65,75,81,55,69,76,67,44,62",
            "Luciano Lazzarotti FORWARD 34 73,81,80,60,70,77,77,49,67",
            "Ivan Orsatelli GOALKEEPER 32 72,66,67,69,81,68,74,87,73",
            "Corrado Manfredoni DEFENDER 18 62,58,56,77,75,67,75,57,66",
            "Cesare Cavallesi DEFENDER 18 65,62,55,74,79,69,71,52,66",
            "Alberto Vergaroli MIDFIELDER 22 79,74,70,71,74,75,67,45,78",
            "Claudio Aldrovani MIDFIELDER 32 86,76,70,77,78,74,72,51,81",
            "Mario Garbinelli FORWARD 17 67,77,80,48,65,76,66,39,61",
            "Leonardo Quintavalle FORWARD 21 72,79,84,52,71,76,76,48,65",
            "Aldo Pallavicci DEFENDER 33 68,63,61,82,84,69,80,63,72",
            "Fabio Rondanini DEFENDER 32 72,68,68,81,82,72,84,64,73",
            "Bruno Aldrovani MIDFIELDER 19 80,71,70,68,74,71,62,40,75");

    private static final List<String> SEED_42_FIRST_GROUP_ROUND_ONE = List.of(
            "Pharos Tuskers-Scheria Mustangs",
            "Tribnia Phoenixes-Dunsinane Bulldogs",
            "Delos Dragons-Alba Longa Paladins",
            "Altona Gryphons-Cambalu Whalers",
            "Christminster Uhlans-Cordova Yaks",
            "Cameliard Swans-Wessex Orcas",
            "Khanhiwara Tornadoes-Nangasac Jesters",
            "Illyria Claws-Aulis Colts",
            "Trantridge Badgers-Sais Goblins",
            "Corioli Raiders-Caina Engines");

    private static final String BUNDLED_SEED_DIGEST =
            "30fa168fd597d3215c65e3a366d09c83fb87afb22998fc230feaf36f083d590e";

    private static final List<String> BUNDLED_SEED_FIRST_GROUP_TEAMS = List.of(
            "Emminster Wasps",
            "Sariola Pumas",
            "Thrinacia Yachts",
            "Lyrnessus Kestrels",
            "Paraguay Beacons",
            "Bohemia Musketeers",
            "Agincourt Legends",
            "Surluse Terriers",
            "Marlott Quails",
            "Inverness Otters",
            "Wainola Monarchs",
            "Caerleon Rebels",
            "Budmouth Pelicans",
            "Spaceland Skippers",
            "Messina Centaurs",
            "Melchester Embers",
            "Cocytus Falcons",
            "Pandemonium Valkyries",
            "Mycenae Templars",
            "Antium Chiefs");

    private static final List<String> BUNDLED_SEED_FIRST_TEAM_PLAYERS = List.of(
            "Flavio Grimaldesi GOALKEEPER 25 66,65,66,63,77,63,76,91,72",
            "Daniele Fiorsanti DEFENDER 24 68,62,61,78,78,68,77,60,71",
            "Raffaele Valentinelli DEFENDER 26 71,67,65,81,82,71,78,63,73",
            "Cesare Cortesani DEFENDER 21 63,59,59,75,79,71,79,58,68",
            "Emanuele Spadolini DEFENDER 24 67,65,64,83,80,74,80,57,71",
            "Tommaso Lucarossi MIDFIELDER 31 88,79,76,77,79,73,66,48,81",
            "Damiano Viscardesi MIDFIELDER 33 82,75,68,74,78,72,65,45,79",
            "Lorenzo Pellegrinesi MIDFIELDER 26 85,80,76,77,77,74,70,50,81",
            "Arturo Tamburini MIDFIELDER 35 83,77,72,71,71,73,62,46,77",
            "Marco Valentinelli FORWARD 33 76,79,84,55,76,78,72,46,67",
            "Oscar Tamburini FORWARD 20 71,75,77,55,66,77,71,45,63",
            "Andrea Manfredoni GOALKEEPER 26 68,70,68,64,82,67,77,88,73",
            "Giulio Fioravesi DEFENDER 36 66,59,62,79,79,68,74,55,68",
            "Renato Nespolini DEFENDER 17 65,59,58,74,71,67,74,53,64",
            "Luca Rossiglioni MIDFIELDER 31 82,82,75,79,78,72,68,52,81",
            "Renato Aldrovani MIDFIELDER 25 85,76,71,77,73,73,68,45,80",
            "Oreste Salvetrini FORWARD 23 75,78,84,58,71,81,77,43,66",
            "Filippo Montecorvi FORWARD 24 71,82,81,54,70,81,73,49,67",
            "Daniele Viscardesi DEFENDER 34 68,67,59,79,77,72,79,57,70",
            "Ugo Dellamora DEFENDER 36 69,62,61,75,79,65,79,58,68",
            "Lorenzo Dalmonte MIDFIELDER 26 85,78,76,78,79,78,68,46,81");

    private static final List<String> BUNDLED_SEED_FIRST_GROUP_ROUND_ONE = List.of(
            "Caerleon Rebels-Budmouth Pelicans",
            "Agincourt Legends-Mycenae Templars",
            "Pandemonium Valkyries-Inverness Otters",
            "Messina Centaurs-Wainola Monarchs",
            "Marlott Quails-Melchester Embers",
            "Paraguay Beacons-Cocytus Falcons",
            "Spaceland Skippers-Thrinacia Yachts",
            "Surluse Terriers-Bohemia Musketeers",
            "Lyrnessus Kestrels-Sariola Pumas",
            "Emminster Wasps-Antium Chiefs");

    private final LeagueFactory factory = LeagueFactory.standard();

    @Test
    void seedOneKeepsItsNamesAgesValuesAndCalendars() {
        League league = factory.generated(1L);

        assertSameAsTheReference(league, SEED_1_FIRST_GROUP_TEAMS, SEED_1_FIRST_TEAM_PLAYERS,
                SEED_1_FIRST_GROUP_ROUND_ONE);
        assertThat(LeagueFingerprint.digestOf(league)).isEqualTo(SEED_1_DIGEST);
    }

    @Test
    void seedFortyTwoKeepsItsNamesAgesValuesAndCalendars() {
        League league = factory.generated(42L);

        assertSameAsTheReference(league, SEED_42_FIRST_GROUP_TEAMS, SEED_42_FIRST_TEAM_PLAYERS,
                SEED_42_FIRST_GROUP_ROUND_ONE);
        assertThat(LeagueFingerprint.digestOf(league)).isEqualTo(SEED_42_DIGEST);
    }

    @Test
    void theBundledLeagueKeepsItsNamesAgesValuesAndCalendars() {
        League league = factory.bundled();

        assertSameAsTheReference(league, BUNDLED_SEED_FIRST_GROUP_TEAMS, BUNDLED_SEED_FIRST_TEAM_PLAYERS,
                BUNDLED_SEED_FIRST_GROUP_ROUND_ONE);
        assertThat(LeagueFingerprint.digestOf(league)).isEqualTo(BUNDLED_SEED_DIGEST);
    }

    private void assertSameAsTheReference(League league, List<String> teams, List<String> players,
            List<String> roundOne) {
        LeagueGroup firstGroup = league.groups().get(0);
        List<String> firstTeamPlayers = LeagueFingerprint.playerLinesOf(firstGroup.teams().get(0).squad());
        List<String> firstRound = firstGroup.calendar().fixturesOf(1).stream()
                .map(this::describe)
                .toList();

        assertThat(firstGroup.teamNames()).containsExactlyElementsOf(teams);
        assertThat(firstTeamPlayers).containsExactlyElementsOf(players);
        assertThat(firstRound).containsExactlyElementsOf(roundOne);
    }

    private String describe(Fixture fixture) {
        return fixture.home() + "-" + fixture.away();
    }
}

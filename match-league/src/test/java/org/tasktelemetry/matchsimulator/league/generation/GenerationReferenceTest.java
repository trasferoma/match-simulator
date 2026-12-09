package org.tasktelemetry.matchsimulator.league.generation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;

class GenerationReferenceTest {

    private static final String SEED_1_DIGEST =
            "a59b3515f7ac90cff4529d6554c3364f8e66e26efe5267bfd075ad03d2114f56";

    private static final List<String> SEED_1_FIRST_GROUP_TEAMS = List.of(
            "Wellbridge Horizons",
            "Altona Mammoths",
            "Granite House Paladins",
            "Atlantis Nymphs",
            "Montesinos Kestrels",
            "Kazeh Elks",
            "Orkney Toucans",
            "Paraguay Eagles",
            "Aulis Engines",
            "Xanadu Eclipses",
            "Mycenae Meteors",
            "Khanhiwara Wasps",
            "Agincourt Icebergs",
            "Camelot Skippers",
            "Lyonnesse Crows",
            "Ophir Hawks",
            "Benwick Swans",
            "Argamasilla Ferrets",
            "Lonazep Vipers",
            "Argos Yetis");

    private static final List<String> SEED_1_FIRST_TEAM_PLAYERS = List.of(
            "Enrico Mastrangeli GOALKEEPER 25 67,67,68,66,78,69,76,92,72",
            "Sergio Scaglietti DEFENDER 23 68,66,65,78,79,71,75,61,70",
            "Andrea Fiorsanti DEFENDER 34 69,64,62,80,77,71,75,56,70",
            "Michele Quintavalle DEFENDER 30 73,66,62,80,84,74,80,62,73",
            "Corrado Zambelloni DEFENDER 32 73,66,66,83,83,73,78,61,72",
            "Enrico Garbinelli MIDFIELDER 32 86,80,75,73,78,72,69,49,80",
            "Bruno Ferrandini MIDFIELDER 31 84,76,71,77,80,73,72,51,81",
            "Claudio Spadolini MIDFIELDER 30 88,82,73,79,78,78,67,46,81",
            "Mauro Landriani MIDFIELDER 18 76,74,63,69,72,69,63,39,73",
            "Diego Lanfrancoli FORWARD 19 69,74,76,51,70,74,70,40,62",
            "Damiano Dalmonte FORWARD 27 77,82,87,61,74,82,76,51,69",
            "Oscar Mezzanotti GOALKEEPER 33 69,66,61,68,81,64,76,87,71",
            "Ugo Grimaldesi DEFENDER 25 71,69,62,82,82,73,82,61,72",
            "Emanuele Sbarbaro DEFENDER 33 67,62,62,83,79,74,77,60,71",
            "Damiano Rossiglioni MIDFIELDER 24 81,76,74,75,73,70,68,46,79",
            "Nicola Lazzarotti MIDFIELDER 26 88,76,71,78,77,72,69,48,81",
            "Davide Sbarbaro FORWARD 19 71,74,79,52,66,71,73,39,62",
            "Leonardo Ercolasi FORWARD 33 70,81,81,55,72,78,76,47,67");

    private static final List<String> SEED_1_FIRST_GROUP_ROUND_ONE = List.of(
            "Khanhiwara Wasps-Ophir Hawks",
            "Paraguay Eagles-Granite House Paladins",
            "Lonazep Vipers-Lyonnesse Crows",
            "Agincourt Icebergs-Argos Yetis",
            "Benwick Swans-Mycenae Meteors",
            "Orkney Toucans-Aulis Engines",
            "Altona Mammoths-Atlantis Nymphs",
            "Kazeh Elks-Montesinos Kestrels",
            "Camelot Skippers-Xanadu Eclipses",
            "Wellbridge Horizons-Argamasilla Ferrets");

    private static final String SEED_42_DIGEST =
            "14616c9dd8de9e09bf497ebca442a1664f0aa20bbaed9e50fae97005467bb89e";

    private static final List<String> SEED_42_FIRST_GROUP_TEAMS = List.of(
            "Khanhiwara Tornadoes",
            "Theleme Zephyrs",
            "Bosworth Oracles",
            "Maldonada Cranes",
            "Thrinacia Musketeers",
            "Runnymede Owls",
            "Zion Beacons",
            "Paraguay Rogues",
            "Gaeta Centaurs",
            "Entelechy Kodiaks",
            "Arden Claws",
            "Pylos Vanguards",
            "Lonazep Sabres",
            "Tuonela Emperors",
            "Brobdingnag Meteors",
            "Agincourt Puffins",
            "Dardania Vandals",
            "Argamasilla Dingoes",
            "Buenos Ayres Mammoths",
            "Tenedos Bulls");

    private static final List<String> SEED_42_FIRST_TEAM_PLAYERS = List.of(
            "Gianni Montecorvi GOALKEEPER 27 73,68,68,69,81,70,79,91,75",
            "Angelo Rossiglioni DEFENDER 34 70,69,62,83,83,73,80,63,72",
            "Marco Fiorsanti DEFENDER 31 70,69,66,88,86,75,82,65,75",
            "Guido Viscardesi DEFENDER 30 76,67,64,82,88,78,83,65,75",
            "Gaetano Capriotti DEFENDER 19 65,62,63,79,78,66,73,56,68",
            "Emanuele Valentinelli MIDFIELDER 36 83,76,68,74,74,71,67,48,78",
            "Raffaele Dellamora MIDFIELDER 25 89,77,75,81,79,77,72,51,82",
            "Leonardo Rossiglioni MIDFIELDER 26 90,81,78,81,82,79,70,53,83",
            "Paolo Brunamonti MIDFIELDER 26 89,82,75,79,76,75,70,50,83",
            "Elio Salvetrini FORWARD 18 72,80,77,50,68,78,74,44,63",
            "Luciano Lazzarotti FORWARD 34 76,79,86,58,74,77,79,45,68",
            "Ivan Orsatelli GOALKEEPER 32 68,70,69,71,81,69,80,91,74",
            "Corrado Manfredoni DEFENDER 18 66,58,56,75,75,65,76,54,67",
            "Cesare Cavallesi DEFENDER 18 66,62,62,78,79,64,73,58,67",
            "Alberto Vergaroli MIDFIELDER 22 86,74,69,72,73,73,64,47,79",
            "Claudio Aldrovani MIDFIELDER 32 89,81,73,79,75,73,70,51,82",
            "Mario Garbinelli FORWARD 17 67,79,80,52,70,77,67,40,62",
            "Leonardo Quintavalle FORWARD 21 75,77,80,57,72,81,71,46,66");

    private static final List<String> SEED_42_FIRST_GROUP_ROUND_ONE = List.of(
            "Zion Beacons-Runnymede Owls",
            "Buenos Ayres Mammoths-Tuonela Emperors",
            "Lonazep Sabres-Tenedos Bulls",
            "Dardania Vandals-Pylos Vanguards",
            "Maldonada Cranes-Gaeta Centaurs",
            "Agincourt Puffins-Theleme Zephyrs",
            "Khanhiwara Tornadoes-Thrinacia Musketeers",
            "Argamasilla Dingoes-Paraguay Rogues",
            "Arden Claws-Bosworth Oracles",
            "Entelechy Kodiaks-Brobdingnag Meteors");

    private static final String BUNDLED_SEED_DIGEST =
            "d9e5c749267c3e3d073daca2043cd48061c8c55a9696df97e8316fbcbf80a4c7";

    private static final List<String> BUNDLED_SEED_FIRST_GROUP_TEAMS = List.of(
            "Emminster Wasps",
            "Talbothays Corsairs",
            "Sicilia Kestrels",
            "Logres Travelers",
            "Wellbridge Tempests",
            "Elsinore Vipers",
            "Blefuscu Quasars",
            "Pharos Fusiliers",
            "Laputa Strikers",
            "Ennasin Arrows",
            "Lagado Zeppelins",
            "Sariola Miners",
            "Forres Navigators",
            "Overcombe Jackdaws",
            "Benwick Gulls",
            "Maldonada Weasels",
            "Lyrnessus Mammoths",
            "Dulichium Rebels",
            "Delos Scouts",
            "Ardea Bulls");

    private static final List<String> BUNDLED_SEED_FIRST_TEAM_PLAYERS = List.of(
            "Flavio Grimaldesi GOALKEEPER 25 65,67,62,64,79,67,73,86,72",
            "Daniele Fiorsanti DEFENDER 24 66,65,65,80,78,69,76,56,71",
            "Raffaele Valentinelli DEFENDER 26 68,65,66,83,83,73,79,60,73",
            "Cesare Cortesani DEFENDER 21 64,59,62,75,75,67,73,57,68",
            "Emanuele Spadolini DEFENDER 24 72,68,65,79,81,72,81,58,71",
            "Tommaso Lucarossi MIDFIELDER 31 88,80,71,80,77,78,69,51,81",
            "Damiano Viscardesi MIDFIELDER 33 81,74,70,74,73,70,66,50,79",
            "Lorenzo Pellegrinesi MIDFIELDER 26 84,77,71,77,78,78,69,49,81",
            "Arturo Tamburini MIDFIELDER 35 80,76,70,75,75,74,63,43,77",
            "Marco Valentinelli FORWARD 33 75,78,84,60,71,80,73,50,67",
            "Oscar Tamburini FORWARD 20 68,74,78,55,67,73,73,40,63",
            "Andrea Manfredoni GOALKEEPER 26 71,67,68,66,84,69,74,91,73",
            "Giulio Fioravesi DEFENDER 36 66,62,58,78,75,70,77,57,68",
            "Renato Nespolini DEFENDER 17 62,56,55,77,75,66,72,49,64",
            "Luca Rossiglioni MIDFIELDER 31 88,81,74,74,80,77,71,50,81",
            "Renato Aldrovani MIDFIELDER 25 81,77,75,77,74,73,69,45,80",
            "Oreste Salvetrini FORWARD 23 71,80,79,59,70,80,76,45,66",
            "Filippo Montecorvi FORWARD 24 76,84,80,55,74,77,72,44,67");

    private static final List<String> BUNDLED_SEED_FIRST_GROUP_ROUND_ONE = List.of(
            "Sariola Miners-Forres Navigators",
            "Blefuscu Quasars-Delos Scouts",
            "Dulichium Rebels-Ennasin Arrows",
            "Benwick Gulls-Lagado Zeppelins",
            "Laputa Strikers-Maldonada Weasels",
            "Wellbridge Tempests-Lyrnessus Mammoths",
            "Overcombe Jackdaws-Sicilia Kestrels",
            "Pharos Fusiliers-Elsinore Vipers",
            "Logres Travelers-Talbothays Corsairs",
            "Emminster Wasps-Ardea Bulls");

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

package org.tasktelemetry.matchsimulator.teamfile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

class TeamFileReaderTest {

    private static final String ROLES = "portiere, difensore, centrocampista, attaccante";
    private static final String CATALOG = "5-3-2, 4-5-1, 4-4-2, 3-5-2, 4-3-3, 4-2-4, 2-3-5, 3-4-3, 5-4-1";
    private static final String TACTICAL_READING = "coach.attributes.tacticalReading";

    @TempDir
    Path directory;

    private final TeamFileReader reader = TeamFileReader.italian();

    @Test
    void theHomeExampleIsReadAsASquadWithItsCoachAndThePlayersInFileOrder() {
        Squad squad = reader.read(TeamFileFixture.homeExample());

        assertThat(squad.name()).isEqualTo("Lilliput Dragons");
        assertThat(squad.coach().name()).isEqualTo("Giorgio Parodi");
        assertThat(squad.coach().attributes().tacticalReading()).isEqualTo(65);
        assertThat(squad.players()).hasSize(18);
        assertThat(squad.players().get(0).name()).isEqualTo("Marco Bianchi");
        assertThat(squad.players().get(0).role()).isEqualTo(Role.GOALKEEPER);
        assertThat(squad.players().get(0).attributes().goalkeeping()).isEqualTo(84);
        assertThat(squad.players().get(0).attributes().stamina()).isEqualTo(60);
        assertThat(squad.players().get(11).role()).isEqualTo(Role.GOALKEEPER);
        assertThat(squad.players().get(17).name()).isEqualTo("Emanuele Sala");
    }

    @Test
    void bothExamplesHaveSomePlayersThatTireEarlyAndSomeThatTireLate() {
        for (Path example : List.of(TeamFileFixture.homeExample(), TeamFileFixture.awayExample())) {
            Squad squad = reader.read(example);

            List<Integer> staminas = squad.players().stream().map(player -> player.attributes().stamina()).toList();

            assertThat(staminas).anyMatch(stamina -> stamina < 35);
            assertThat(staminas).anyMatch(stamina -> stamina > 80);
            assertThat(staminas.stream().distinct().count()).isGreaterThan(1);
        }
    }

    @Test
    void theAwayExampleIsReadWithItsOwnCoach() {
        Squad squad = reader.read(TeamFileFixture.awayExample());

        assertThat(squad.name()).isEqualTo("Utopia Titans");
        assertThat(squad.coach().name()).isEqualTo("Roberto Basile");
        assertThat(squad.coach().attributes().tacticalReading()).isEqualTo(40);
    }

    @Test
    void aContentAlreadyReadIsReadAsTheSameSquadAsTheFile() throws IOException {
        Path file = TeamFileFixture.homeExample();
        String content = Files.readString(file);

        Squad fromContent = reader.read(content, Path.of("teams", "esempio-casa.json"));

        assertThat(fromContent).isEqualTo(reader.read(file));
    }

    @Test
    void anInvalidContentIsRefusedNamingTheSourceGivenAsName() {
        ObjectNode team = TeamFileFixture.validTeam();
        team.remove("coach");
        Path source = Path.of("teams", "squadra-rotta.json");

        assertThatThrownBy(() -> reader.read(team.toString(), source))
                .isInstanceOfSatisfying(InvalidTeamFileException.class, exception -> {
                    assertThat(exception.file()).isEqualTo(source);
                    assertThat(exception.field()).contains("coach");
                })
                .hasMessageContaining(source.toString())
                .hasMessageContaining("campo coach");
    }

    @Test
    void aContentThatIsNotJsonIsRefusedNamingTheSourceGivenAsName() {
        Path source = Path.of("teams", "non-json.json");

        assertThatThrownBy(() -> reader.read("{ non json", source))
                .isInstanceOf(InvalidTeamFileException.class)
                .hasMessageContaining(source.toString());
    }

    @Test
    void aTextReadWithALabelGivesTheSameSquadAsTheFileWithTheSameContent() throws IOException {
        Path file = TeamFileFixture.homeExample();
        String content = Files.readString(file);

        Squad fromText = reader.readText(content, "campionato, squadra 1");

        assertThat(fromText).isEqualTo(reader.read(file));
    }

    @Test
    void aTextRefusedBySquadRulesGivesTheSameMessageAsTheFileWithTheLabelInPlaceOfThePath() {
        ObjectNode team = TeamFileFixture.validTeam();
        playerOf(team, 12).put("name", "Marco Bianchi");
        Path file = TeamFileFixture.write(directory, team);
        String label = "campionato, squadra 7";

        String fromFile = messageOf(() -> reader.read(file));
        String fromText = messageOf(() -> reader.readText(team.toString(), label));

        assertThat(fromText).isEqualTo(fromFile.replace(file.toString(), label));
        assertThat(fromText).contains(label).contains("i nomi dei giocatori devono essere unici");
    }

    @Test
    void aTextWithAnUnknownFieldIsRefusedNamingTheLabelAndTheField() {
        ObjectNode team = TeamFileFixture.validTeam();
        team.put("tier", "STRONG");
        String label = "campionato, squadra 2";

        assertThatThrownBy(() -> reader.readText(team.toString(), label))
                .isInstanceOfSatisfying(InvalidTeamFileException.class, exception -> {
                    assertThat(exception.file()).isNull();
                    assertThat(exception.source()).isEqualTo(label);
                    assertThat(exception.field()).contains("tier");
                })
                .hasMessageContaining(label)
                .hasMessageContaining("campo tier")
                .hasMessageContaining("il campo non è previsto");
    }

    @Test
    void aTextThatIsNotJsonIsRefusedNamingTheLabelWithoutAFile() {
        String label = "campionato, squadra 3";

        assertThatThrownBy(() -> reader.readText("{ non json", label))
                .isInstanceOfSatisfying(InvalidTeamFileException.class, exception -> {
                    assertThat(exception.file()).isNull();
                    assertThat(exception.source()).isEqualTo(label);
                    assertThat(exception.field()).isEmpty();
                })
                .hasMessageContaining(label)
                .hasMessageContaining("non è un JSON valido");
    }

    @Test
    void aFileReadRefusalKeepsThePathAndExposesItAsTheSource() {
        Path file = directory.resolve("does-not-exist.json");

        assertThatThrownBy(() -> reader.read(file))
                .isInstanceOfSatisfying(InvalidTeamFileException.class, exception -> {
                    assertThat(exception.file()).isEqualTo(file);
                    assertThat(exception.source()).isEqualTo(file.toString());
                });
    }

    @Test
    void aStreamThatIsNotValidUtf8IsRefusedAsNotReadableLikeTheSameFileOnDisk() throws IOException {
        byte[] content = {'{', '"', 'n', (byte) 0xC3, (byte) 0x28, '"', '}'};
        Path file = directory.resolve("non-utf8.json");
        Files.write(file, content);
        Path source = Path.of("teams", "non-utf8.json");

        String fromDisk = messageOf(() -> reader.read(file));
        String fromStream = messageOf(() -> reader.read(() -> new ByteArrayInputStream(content), source));

        assertThat(fromStream).isEqualTo(fromDisk.replace(file.toString(), source.toString()));
        assertThat(fromStream).contains(source.toString()).contains("non può essere letto");
    }

    @Test
    void aStreamThatFailsWhileReadingIsRefusedAsNotReadableNamingTheSource() {
        InputStream failing = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("disk failure");
            }
        };
        Path source = Path.of("teams", "guasta.json");

        assertThatThrownBy(() -> reader.read(() -> failing, source))
                .isInstanceOfSatisfying(InvalidTeamFileException.class,
                        exception -> assertThat(exception.file()).isEqualTo(source))
                .hasMessageContaining(source.toString())
                .hasMessageContaining("non può essere letto");
    }

    @Test
    void aStreamThatCannotBeOpenedIsRefusedAsNotReadableNamingTheSource() {
        TeamFileOpening failing = () -> {
            throw new FileNotFoundException("teams/sottocartella");
        };
        Path source = Path.of("teams", "sottocartella");

        assertThat(messageOf(() -> reader.read(failing, source)))
                .contains(source.toString())
                .contains("non può essere letto");
    }

    @Test
    void aStreamThatFailsWhileClosingIsRefusedAsNotReadableNamingTheSource() {
        InputStream failingOnClose = new ByteArrayInputStream(new byte[0]) {
            @Override
            public void close() throws IOException {
                throw new IOException("close failure");
            }
        };
        Path source = Path.of("teams", "chiusura.json");

        assertThat(messageOf(() -> reader.read(() -> failingOnClose, source)))
                .contains(source.toString())
                .contains("non può essere letto");
    }

    @ParameterizedTest
    @ValueSource(strings = {"name", "coach", "players"})
    void aMissingTopLevelFieldIsRefusedNamingFileAndField(String field) {
        ObjectNode team = TeamFileFixture.validTeam();
        team.remove(field);
        Path file = TeamFileFixture.write(directory, team);

        assertThatThrownBy(() -> reader.read(file))
                .isInstanceOfSatisfying(InvalidTeamFileException.class, exception -> {
                    assertThat(exception.file()).isEqualTo(file);
                    assertThat(exception.field()).contains(field);
                })
                .hasMessageContaining(file.toString())
                .hasMessageContaining("campo " + field)
                .hasMessageContaining("il campo manca");
    }

    @Test
    void aMissingCoachNameIsRefusedNamingTheField() {
        ObjectNode team = TeamFileFixture.validTeam();
        coachOf(team).remove("name");

        assertRefused(team, "coach.name", "il campo manca");
    }

    @Test
    void aBlankCoachNameIsRefusedNamingTheField() {
        ObjectNode team = TeamFileFixture.validTeam();
        coachOf(team).put("name", " ");

        assertRefused(team, "coach.name", "non può essere vuoto");
    }

    @Test
    void missingCoachAttributesAreRefusedNamingTheField() {
        ObjectNode team = TeamFileFixture.validTeam();
        coachOf(team).remove("attributes");

        assertRefused(team, "coach.attributes", "il campo manca");
    }

    @Test
    void aMissingTacticalReadingIsRefusedNamingTheField() {
        ObjectNode team = TeamFileFixture.validTeam();
        coachAttributesOf(team).remove("tacticalReading");

        assertRefused(team, TACTICAL_READING, "il campo manca");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 101, -5})
    void aTacticalReadingOutOfScaleIsRefusedNamingTheFieldAndTheValue(int value) {
        ObjectNode team = TeamFileFixture.validTeam();
        coachAttributesOf(team).put("tacticalReading", value);

        assertRefused(team, TACTICAL_READING, "la lettura tattica deve essere compresa tra 1 e 100",
                "vale " + value);
    }

    @Test
    void aTacticalReadingThatIsNotAnIntegerIsRefusedNamingTheField() {
        ObjectNode team = TeamFileFixture.validTeam();
        coachAttributesOf(team).put("tacticalReading", 70.5);

        assertRefused(team, TACTICAL_READING, "il tipo atteso");
    }

    @Test
    void aTacticalReadingOnTheEdgesOfTheScaleIsAccepted() {
        ObjectNode lowest = TeamFileFixture.validTeam();
        coachAttributesOf(lowest).put("tacticalReading", 1);
        ObjectNode highest = TeamFileFixture.validTeam();
        coachAttributesOf(highest).put("tacticalReading", 100);

        Squad lowestSquad = reader.read(TeamFileFixture.write(directory, lowest));
        Squad highestSquad = reader.read(TeamFileFixture.write(directory, highest));

        assertThat(lowestSquad.coach().attributes().tacticalReading()).isEqualTo(1);
        assertThat(highestSquad.coach().attributes().tacticalReading()).isEqualTo(100);
    }

    @Test
    void aMissingPlayerNameIsRefusedNamingThePlayerField() {
        ObjectNode team = TeamFileFixture.validTeam();
        playerOf(team, 14).remove("name");

        assertRefused(team, "players[14].name", "il campo manca");
    }

    @Test
    void anUnknownRoleIsRefusedListingTheAllowedRoles() {
        ObjectNode team = TeamFileFixture.validTeam();
        playerOf(team, 3).put("role", "ala");

        assertRefused(team, "players[3].role", "\"ala\"", ROLES);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Portiere", "goalkeeper", "GOALKEEPER"})
    void aRoleThatIsNotAnItalianLowercaseTermIsRefusedListingTheAllowedRoles(String role) {
        ObjectNode team = TeamFileFixture.validTeam();
        playerOf(team, 0).put("role", role);

        assertRefused(team, "players[0].role", "\"" + role + "\"", ROLES);
    }

    @Test
    void twoPlayersWithTheSameNameAreRefusedNamingThePlayer() {
        ObjectNode team = TeamFileFixture.validTeam();
        playerOf(team, 12).put("name", "Marco Bianchi");

        assertRefused(team, "players", "i nomi dei giocatori devono essere unici", "ripetuto: Marco Bianchi");
    }

    @Test
    void aSquadWithoutGoalkeepersIsRefusedWithTheViolatedRule() {
        ObjectNode team = TeamFileFixture.validTeam();
        playerOf(team, 0).put("role", "difensore");
        playerOf(team, 11).put("role", "difensore");

        assertRefused(team, "players", "almeno un portiere");
    }

    @Test
    void aSquadWithoutPlayersIsRefusedAsWithoutGoalkeepers() {
        ObjectNode team = TeamFileFixture.validTeam();
        team.putArray("players");

        assertRefused(team, "players", "almeno un portiere");
    }

    @Test
    void aSquadWithoutAFeasibleFormationIsRefusedListingTheFormationsOfTheCatalog() {
        ObjectNode team = TeamFileFixture.validTeam();
        ArrayNode players = (ArrayNode) team.get("players");
        keepOnlyTheFirstTwelvePlayers(players);
        String[] roles = {"portiere", "difensore", "difensore", "centrocampista", "centrocampista", "centrocampista",
            "centrocampista", "centrocampista", "centrocampista", "centrocampista", "attaccante", "portiere"};
        for (int index = 0; index < roles.length; index++) {
            ((ObjectNode) players.get(index)).put("role", roles[index]);
        }

        assertRefused(team, "players", "nessun modulo del catalogo", CATALOG);
    }

    @Test
    void aSquadThatAllowsOnlyOneFormationOfTheCatalogIsAccepted() {
        ObjectNode team = TeamFileFixture.validTeam();
        ArrayNode players = (ArrayNode) team.get("players");
        keepOnlyTheFirstTwelvePlayers(players);
        String[] roles = {"portiere", "difensore", "difensore", "difensore", "difensore", "centrocampista",
            "centrocampista", "centrocampista", "attaccante", "attaccante", "attaccante", "portiere"};
        for (int index = 0; index < roles.length; index++) {
            ((ObjectNode) players.get(index)).put("role", roles[index]);
        }

        Squad squad = reader.read(TeamFileFixture.write(directory, team));

        assertThat(squad.players()).hasSize(12);
    }

    @Test
    void aMissingAttributeIsRefusedNamingThePlayerAndTheAttribute() {
        ObjectNode team = TeamFileFixture.validTeam();
        attributesOf(team, 4).remove("pace");

        assertRefused(team, "players[4].attributes.pace", "il campo manca");
    }

    @Test
    void aMissingStaminaIsRefusedNamingThePlayerAndTheAttribute() {
        ObjectNode team = TeamFileFixture.validTeam();
        attributesOf(team, 3).remove("stamina");

        assertRefused(team, "players[3].attributes.stamina", "il campo manca");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 101})
    void aStaminaOutOfScaleIsRefusedNamingThePlayerAndTheAttribute(int value) {
        ObjectNode team = TeamFileFixture.validTeam();
        attributesOf(team, 3).put("stamina", value);

        assertRefused(team, "players[3].attributes", "l'attributo stamina", "compreso tra 1 e 100", "vale " + value);
    }

    @Test
    void aStaminaThatIsNotAnIntegerIsRefusedNamingThePlayerAndTheAttribute() {
        ObjectNode team = TeamFileFixture.validTeam();
        attributesOf(team, 3).put("stamina", 70.5);

        assertRefused(team, "players[3].attributes.stamina", "il tipo atteso");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 101, -5})
    void anAttributeOutOfScaleIsRefusedNamingThePlayerAndTheAttribute(int value) {
        ObjectNode team = TeamFileFixture.validTeam();
        attributesOf(team, 12).put("passing", value);

        assertRefused(team, "players[12].attributes", "l'attributo passing", "compreso tra 1 e 100",
                "vale " + value);
    }

    @Test
    void anAttributeThatIsNotAnIntegerIsRefusedNamingThePlayerAndTheAttribute() {
        ObjectNode team = TeamFileFixture.validTeam();
        attributesOf(team, 2).put("shooting", 70.5);

        assertRefused(team, "players[2].attributes.shooting", "il tipo atteso");
    }

    @Test
    void anAttributeTooBigForAnIntegerIsRefusedNamingThePlayerAndTheAttribute() {
        ObjectNode team = TeamFileFixture.validTeam();
        attributesOf(team, 0).put("passing", 99_999_999_999L);

        assertRefused(team, "players[0].attributes.passing", "il tipo atteso");
    }

    @Test
    void anAttributeWrittenAsTextIsRefusedNamingThePlayerAndTheAttribute() {
        ObjectNode team = TeamFileFixture.validTeam();
        attributesOf(team, 2).put("shooting", "alto");

        assertRefused(team, "players[2].attributes.shooting", "il tipo atteso");
    }

    @Test
    void anAgeIsReadAsTheAgeOfThePlayer() {
        ObjectNode team = TeamFileFixture.validTeam();
        playerOf(team, 5).put("age", 33);

        Squad squad = reader.read(TeamFileFixture.write(directory, team));

        assertThat(squad.players().get(5).age()).isEqualTo(33);
        assertThat(squad.players().get(4).age()).isEqualTo(Player.DEFAULT_AGE);
    }

    @Test
    void aFileWithoutAnyAgeGivesEveryPlayerTheDefaultAge() {
        Squad squad = reader.read(TeamFileFixture.homeExample());

        assertThat(squad.players()).allMatch(player -> player.age() == Player.DEFAULT_AGE);
    }

    @ParameterizedTest
    @ValueSource(ints = {Player.MIN_AGE, Player.MAX_AGE})
    void anAgeOnTheEdgesOfTheValidRangeIsAccepted(int age) {
        ObjectNode team = TeamFileFixture.validTeam();
        playerOf(team, 0).put("age", age);

        Squad squad = reader.read(TeamFileFixture.write(directory, team));

        assertThat(squad.players().get(0).age()).isEqualTo(age);
    }

    @ParameterizedTest
    @ValueSource(ints = {Player.MIN_AGE - 1, Player.MAX_AGE + 1, 3000, 0, -27})
    void anAgeOutOfRangeIsRefusedNamingThePlayerAndTheRule(int age) {
        ObjectNode team = TeamFileFixture.validTeam();
        playerOf(team, 7).put("age", age);

        assertRefused(team, "players[7].age", "l'età di un giocatore deve essere compresa tra "
                + Player.MIN_AGE + " e " + Player.MAX_AGE, "vale " + age);
    }

    @Test
    void anAgeWithADecimalPartIsRefusedAsOfTheWrongType() {
        ObjectNode team = TeamFileFixture.validTeam();
        playerOf(team, 2).put("age", 27.5);

        assertRefused(team, "players[2].age", "il tipo atteso");
    }

    @Test
    void anAgeWrittenAsNonNumericTextIsRefusedAsOfTheWrongType() {
        ObjectNode team = TeamFileFixture.validTeam();
        playerOf(team, 2).put("age", "ventisette");

        assertRefused(team, "players[2].age", "il tipo atteso");
    }

    @Test
    void anExplicitNullAgeIsRefusedAsOfTheWrongTypeNotReadAsAbsent() {
        ObjectNode team = TeamFileFixture.validTeam();
        playerOf(team, 9).putNull("age");

        assertRefused(team, "players[9].age", "il tipo atteso");
    }

    @Test
    void anAgeTooBigForAnIntegerIsRefusedAsOfTheWrongTypeNotAsOutOfRange() {
        ObjectNode team = TeamFileFixture.validTeam();
        playerOf(team, 0).put("age", 3_000_000_000L);

        assertThatThrownBy(() -> reader.read(TeamFileFixture.write(directory, team)))
                .isInstanceOfSatisfying(InvalidTeamFileException.class,
                        exception -> assertThat(exception.field()).contains("players[0].age"))
                .hasMessageContaining("il tipo atteso")
                .message().doesNotContain("deve essere compresa");
    }

    @Test
    void anAgeWrittenAsNumericTextIsTreatedLikeAnAttributeWrittenAsNumericText() {
        ObjectNode ageAsText = TeamFileFixture.validTeam();
        playerOf(ageAsText, 1).put("age", "27");
        ObjectNode attributeAsText = TeamFileFixture.validTeam();
        attributesOf(attributeAsText, 1).put("passing", "70");

        boolean ageAccepted = isAccepted(ageAsText);
        boolean attributeAccepted = isAccepted(attributeAsText);

        assertThat(ageAccepted).isEqualTo(attributeAccepted);
    }

    @Test
    void growthAndResilienceAreReadAsTheTraitsOfThePlayer() {
        ObjectNode team = TeamFileFixture.validTeam();
        playerOf(team, 5).put("growth", 80).put("resilience", 20);

        Squad squad = reader.read(TeamFileFixture.write(directory, team));

        assertThat(squad.players().get(5).traits()).isEqualTo(new DevelopmentTraits(80, 20));
        assertThat(squad.players().get(4).traits()).isEqualTo(DevelopmentTraits.NEUTRAL);
    }

    @Test
    void aMissingTraitIsReadAsNeutralWhileTheOtherIsKept() {
        ObjectNode onlyGrowth = TeamFileFixture.validTeam();
        playerOf(onlyGrowth, 0).put("growth", 90);
        ObjectNode onlyResilience = TeamFileFixture.validTeam();
        playerOf(onlyResilience, 0).put("resilience", 10);

        Squad growthSquad = reader.read(TeamFileFixture.write(directory, onlyGrowth));
        Squad resilienceSquad = reader.read(TeamFileFixture.write(directory, onlyResilience));

        assertThat(growthSquad.players().get(0).traits())
                .isEqualTo(new DevelopmentTraits(90, DevelopmentTraits.NEUTRAL_VALUE));
        assertThat(resilienceSquad.players().get(0).traits())
                .isEqualTo(new DevelopmentTraits(DevelopmentTraits.NEUTRAL_VALUE, 10));
    }

    @Test
    void aFileWithoutAnyTraitGivesEveryPlayerNeutralTraits() {
        Squad squad = reader.read(TeamFileFixture.homeExample());

        assertThat(squad.players()).allMatch(player -> player.traits().equals(DevelopmentTraits.NEUTRAL));
    }

    @ParameterizedTest
    @ValueSource(ints = {DevelopmentTraits.MIN_VALUE, DevelopmentTraits.MAX_VALUE})
    void aTraitOnTheEdgesOfTheScaleIsAccepted(int value) {
        ObjectNode team = TeamFileFixture.validTeam();
        playerOf(team, 0).put("growth", value).put("resilience", value);

        Squad squad = reader.read(TeamFileFixture.write(directory, team));

        assertThat(squad.players().get(0).traits()).isEqualTo(new DevelopmentTraits(value, value));
    }

    @ParameterizedTest
    @CsvSource({"growth,0", "growth,101", "growth,-5", "resilience,0", "resilience,101", "resilience,-5"})
    void aTraitOutOfScaleIsRefusedNamingThePlayerAndTheTrait(String trait, int value) {
        ObjectNode team = TeamFileFixture.validTeam();
        playerOf(team, 7).put(trait, value);

        assertRefused(team, "players[7]." + trait, "il tratto " + trait + " deve essere compreso tra 1 e 100",
                "vale " + value);
    }

    @ParameterizedTest
    @ValueSource(strings = {"growth", "resilience"})
    void aTraitWithADecimalPartIsRefusedAsOfTheWrongType(String trait) {
        ObjectNode team = TeamFileFixture.validTeam();
        playerOf(team, 2).put(trait, 50.5);

        assertRefused(team, "players[2]." + trait, "il tipo atteso");
    }

    @ParameterizedTest
    @ValueSource(strings = {"growth", "resilience"})
    void aTraitWrittenAsNonNumericTextIsRefusedAsOfTheWrongType(String trait) {
        ObjectNode team = TeamFileFixture.validTeam();
        playerOf(team, 2).put(trait, "alto");

        assertRefused(team, "players[2]." + trait, "il tipo atteso");
    }

    @ParameterizedTest
    @ValueSource(strings = {"growth", "resilience"})
    void anExplicitNullTraitIsRefusedAsOfTheWrongTypeNotReadAsAbsent(String trait) {
        ObjectNode team = TeamFileFixture.validTeam();
        playerOf(team, 9).putNull(trait);

        assertRefused(team, "players[9]." + trait, "il tipo atteso");
    }

    @ParameterizedTest
    @ValueSource(strings = {"growth", "resilience"})
    void aTraitTooBigForAnIntegerIsRefusedAsOfTheWrongTypeNotAsOutOfScale(String trait) {
        ObjectNode team = TeamFileFixture.validTeam();
        playerOf(team, 0).put(trait, 3_000_000_000L);

        assertThatThrownBy(() -> reader.read(TeamFileFixture.write(directory, team)))
                .isInstanceOfSatisfying(InvalidTeamFileException.class,
                        exception -> assertThat(exception.field()).contains("players[0]." + trait))
                .hasMessageContaining("il tipo atteso")
                .message().doesNotContain("deve essere compreso");
    }

    @Test
    void aBlankSquadNameIsRefusedNamingTheField() {
        ObjectNode team = TeamFileFixture.validTeam();
        team.put("name", "  ");

        assertRefused(team, "name", "non può essere vuoto");
    }

    @Test
    void aMalformedJsonFileIsRefusedNamingTheFile() {
        Path file = TeamFileFixture.writeText(directory, "{\"name\": \"Atletico\", \"coach\": ");

        assertThatThrownBy(() -> reader.read(file))
                .isInstanceOfSatisfying(InvalidTeamFileException.class, exception -> {
                    assertThat(exception.file()).isEqualTo(file);
                    assertThat(exception.field()).isEmpty();
                })
                .hasMessageContaining(file.toString())
                .hasMessageContaining("non è un JSON valido")
                .hasMessageContaining("riga 1");
    }

    @Test
    void aMissingFileIsRefusedNamingTheFile() {
        Path file = directory.resolve("does-not-exist.json");

        assertThatThrownBy(() -> reader.read(file))
                .isInstanceOf(InvalidTeamFileException.class)
                .hasMessageContaining(file.toString())
                .hasMessageContaining("il file non esiste");
    }

    @Test
    void aFileThatIsNotATeamObjectIsRefusedNamingTheFile() {
        Path file = TeamFileFixture.writeText(directory, "null");

        assertThatThrownBy(() -> reader.read(file))
                .isInstanceOf(InvalidTeamFileException.class)
                .hasMessageContaining(file.toString())
                .hasMessageContaining("oggetto squadra");
    }

    @Test
    void aListOfPlayersWrittenAsAnObjectIsRefusedNamingTheField() {
        ObjectNode team = TeamFileFixture.validTeam();
        team.putObject("players");

        assertRefused(team, "players", "il valore non ha il tipo atteso");
    }

    @Test
    void aFileWhoseRootIsAnArrayIsRefusedAsNotATeamObject() {
        Path file = TeamFileFixture.writeText(directory, "[1, 2]");

        assertThatThrownBy(() -> reader.read(file))
                .isInstanceOf(InvalidTeamFileException.class)
                .hasMessageContaining(file.toString())
                .hasMessageContaining("oggetto squadra");
    }

    @ParameterizedTest
    @ValueSource(strings = {"style", "starters", "bench"})
    void theFieldsOfTheOldFormatAreRefusedAsUnknown(String field) {
        ObjectNode team = TeamFileFixture.validTeam();
        team.put(field, "offensivo");

        assertRefused(team, field, "il campo non è previsto");
    }

    @Test
    void anUnknownTeamFieldIsRefusedNamingIt() {
        ObjectNode team = TeamFileFixture.validTeam();
        team.put("stile", "offensivo");

        assertRefused(team, "stile", "il campo non è previsto");
    }

    @Test
    void anUnknownCoachFieldIsRefusedNamingItWithItsPath() {
        ObjectNode team = TeamFileFixture.validTeam();
        coachOf(team).put("nickname", "Mister");

        assertRefused(team, "coach.nickname", "il campo non è previsto");
    }

    @Test
    void anUnknownCoachAttributeIsRefusedNamingItWithItsPath() {
        ObjectNode team = TeamFileFixture.validTeam();
        coachAttributesOf(team).put("charisma", 70);

        assertRefused(team, "coach.attributes.charisma", "il campo non è previsto");
    }

    @Test
    void anUnknownPlayerFieldIsRefusedNamingItWithItsPath() {
        ObjectNode team = TeamFileFixture.validTeam();
        playerOf(team, 3).put("ruolo", "ala");

        assertRefused(team, "players[3].ruolo", "il campo non è previsto");
    }

    @Test
    void anUnknownAttributeIsRefusedNamingItWithItsPath() {
        ObjectNode team = TeamFileFixture.validTeam();
        attributesOf(team, 0).put("speed", 70);

        assertRefused(team, "players[0].attributes.speed", "il campo non è previsto");
    }

    private boolean isAccepted(ObjectNode team) {
        Path file = TeamFileFixture.write(directory, team);
        try {
            reader.read(file);
            return true;
        } catch (InvalidTeamFileException exception) {
            return false;
        }
    }

    private String messageOf(Runnable action) {
        return assertThatThrownBy(action::run).actual().getMessage();
    }

    private ObjectNode coachOf(ObjectNode team) {
        return (ObjectNode) team.get("coach");
    }

    private ObjectNode coachAttributesOf(ObjectNode team) {
        return (ObjectNode) coachOf(team).get("attributes");
    }

    private ObjectNode playerOf(ObjectNode team, int index) {
        return (ObjectNode) team.get("players").get(index);
    }

    private ObjectNode attributesOf(ObjectNode team, int index) {
        return (ObjectNode) playerOf(team, index).get("attributes");
    }

    private void keepOnlyTheFirstTwelvePlayers(ArrayNode players) {
        for (int index = players.size() - 1; index >= 12; index--) {
            players.remove(index);
        }
    }

    private void assertRefused(ObjectNode team, String field, String... expectedFragments) {
        Path file = TeamFileFixture.write(directory, (JsonNode) team);

        assertThatThrownBy(() -> reader.read(file))
                .isInstanceOfSatisfying(InvalidTeamFileException.class, exception -> {
                    assertThat(exception.file()).isEqualTo(file);
                    assertThat(exception.field()).contains(field);
                })
                .hasMessageContaining(file.toString())
                .hasMessageContaining("campo " + field)
                .satisfies(exception -> {
                    for (String fragment : expectedFragments) {
                        assertThat(exception.getMessage()).contains(fragment);
                    }
                });
    }
}

package org.tasktelemetry.matchsimulator.teamfile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.coach.lineup.FeasibleFormations;
import org.tasktelemetry.matchsimulator.coach.squad.CoachAttributes;
import org.tasktelemetry.matchsimulator.coach.squad.CoachProfile;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.coach.squad.SquadRuleViolation;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.TeamRuleViolation;
import org.tasktelemetry.matchsimulator.message.UserMessages;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileDocument.AttributesEntry;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileDocument.CoachAttributesEntry;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileDocument.CoachEntry;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileDocument.PlayerEntry;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileErrors.Origin;

import tools.jackson.core.JacksonException;
import tools.jackson.core.TokenStreamLocation;
import tools.jackson.core.exc.InputCoercionException;
import tools.jackson.core.exc.StreamReadException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.exc.UnrecognizedPropertyException;
import tools.jackson.databind.json.JsonMapper;

public final class TeamFileReader {

    private static final String NAME_FIELD = "name";
    private static final String ROLE_FIELD = "role";
    private static final String AGE_FIELD = "age";
    private static final String GROWTH_FIELD = "growth";
    private static final String RESILIENCE_FIELD = "resilience";
    private static final List<String> OPTIONAL_PLAYER_FIELDS = List.of(AGE_FIELD, GROWTH_FIELD, RESILIENCE_FIELD);
    private static final String ATTRIBUTES_FIELD = "attributes";
    private static final String COACH_FIELD = "coach";
    private static final String COACH_ATTRIBUTES_FIELD = COACH_FIELD + "." + ATTRIBUTES_FIELD;
    private static final String PASSING_FIELD = "passing";
    private static final String DRIBBLING_FIELD = "dribbling";
    private static final String SHOOTING_FIELD = "shooting";
    private static final String TACKLING_FIELD = "tackling";
    private static final String POSITIONING_FIELD = "positioning";
    private static final String PACE_FIELD = "pace";
    private static final String AERIAL_FIELD = "aerial";
    private static final String GOALKEEPING_FIELD = "goalkeeping";
    private static final String STAMINA_FIELD = "stamina";

    private final TeamFileTerms terms;
    private final TeamFileErrors errors;
    private final SquadRuleFields ruleFields;
    private final FeasibleFormations feasibleFormations;
    private final JsonMapper mapper = JsonMapper.builder()
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    TeamFileReader(TeamFileTerms terms, TeamFileErrors errors, SquadRuleFields ruleFields,
            FeasibleFormations feasibleFormations) {
        this.terms = terms;
        this.errors = errors;
        this.ruleFields = ruleFields;
        this.feasibleFormations = feasibleFormations;
    }

    public static TeamFileReader italian() {
        TeamFileTerms terms = new TeamFileTerms();
        UserMessages messages = UserMessages.italian();
        TeamFileErrors errors = new TeamFileErrors(messages);
        SquadRuleFields ruleFields = new SquadRuleFields();
        CoachConfig coachConfig = CoachConfig.defaults();
        FeasibleFormations feasibleFormations = new FeasibleFormations(coachConfig.formations());
        return new TeamFileReader(terms, errors, ruleFields, feasibleFormations);
    }

    public Squad read(Path file) {
        Objects.requireNonNull(file, "team file must not be null");
        Origin origin = Origin.ofFile(file);
        requireRegularFile(file, origin);
        String content = readContent(() -> Files.newInputStream(file), origin);
        return translate(content, origin);
    }

    public Squad read(String content, Path source) {
        Objects.requireNonNull(content, "team file content must not be null");
        Objects.requireNonNull(source, "team file source must not be null");
        Origin origin = Origin.ofFile(source);
        return translate(content, origin);
    }

    public Squad read(TeamFileOpening opening, Path source) {
        Objects.requireNonNull(opening, "team file opening must not be null");
        Objects.requireNonNull(source, "team file source must not be null");
        Origin origin = Origin.ofFile(source);
        String content = readContent(opening, origin);
        return translate(content, origin);
    }

    public Squad readText(String content, String sourceLabel) {
        Objects.requireNonNull(content, "team file content must not be null");
        Objects.requireNonNull(sourceLabel, "team file source label must not be null");
        Origin origin = Origin.ofText(sourceLabel);
        return translate(content, origin);
    }

    private Squad translate(String content, Origin origin) {
        TeamFileDocument document = parse(content, origin);
        requireNoExplicitNullOptionalFields(content, origin);
        String name = requireText(document.name(), SquadRuleFields.SQUAD_NAME_FIELD, origin);
        CoachProfile coach = translateCoach(document.coach(), origin);
        List<Player> players = translatePlayers(document.players(), SquadRuleFields.PLAYERS_FIELD, origin);
        return createSquad(name, coach, players, origin);
    }

    private TeamFileDocument parse(String content, Origin origin) {
        try {
            TeamFileDocument document = mapper.readValue(content, TeamFileDocument.class);
            if (document == null) {
                throw errors.inFile(origin, TeamFileProblem.NOT_A_TEAM_OBJECT);
            }
            return document;
        } catch (JacksonException exception) {
            throw translateParsingFailure(exception, origin);
        }
    }

    private void requireNoExplicitNullOptionalFields(String content, Origin origin) {
        JsonNode players = mapper.readTree(content).path(SquadRuleFields.PLAYERS_FIELD);
        for (int index = 0; index < players.size(); index++) {
            JsonNode player = players.get(index);
            String playerField = playerFieldAt(SquadRuleFields.PLAYERS_FIELD, index);
            requireNoExplicitNullOptionalFields(player, playerField, origin);
        }
    }

    private void requireNoExplicitNullOptionalFields(JsonNode player, String playerField, Origin origin) {
        for (String optionalField : OPTIONAL_PLAYER_FIELDS) {
            JsonNode value = player.path(optionalField);
            if (value.isNull()) {
                String field = playerField + "." + optionalField;
                throw errors.inField(origin, field, TeamFileProblem.WRONG_VALUE_TYPE);
            }
        }
    }

    private void requireRegularFile(Path file, Origin origin) {
        if (!Files.isRegularFile(file)) {
            throw errors.inFile(origin, TeamFileProblem.NOT_FOUND);
        }
    }

    private String readContent(TeamFileOpening opening, Origin origin) {
        try (InputStream input = opening.open()) {
            return decodeStrictUtf8(input);
        } catch (IOException exception) {
            throw errors.inFileCausedBy(origin, exception, TeamFileProblem.NOT_READABLE);
        }
    }

    private String decodeStrictUtf8(InputStream input) throws IOException {
        CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        ByteBuffer bytes = ByteBuffer.wrap(input.readAllBytes());
        return decoder.decode(bytes).toString();
    }

    private InvalidTeamFileException translateParsingFailure(JacksonException exception, Origin origin) {
        if (isSyntaxError(exception)) {
            return describeSyntaxError(exception, origin);
        }
        String field = describePath(exception);
        if (field.isEmpty()) {
            return errors.inFileCausedBy(origin, exception, TeamFileProblem.NOT_A_TEAM_OBJECT);
        }
        if (exception instanceof UnrecognizedPropertyException) {
            return errors.inField(origin, field, TeamFileProblem.UNKNOWN_FIELD);
        }
        return errors.inField(origin, field, TeamFileProblem.WRONG_VALUE_TYPE);
    }

    private boolean isSyntaxError(JacksonException exception) {
        return exception instanceof StreamReadException && !(exception instanceof InputCoercionException);
    }

    private InvalidTeamFileException describeSyntaxError(JacksonException exception, Origin origin) {
        TokenStreamLocation location = exception.getLocation();
        return errors.inFileCausedBy(origin, exception, TeamFileProblem.NOT_JSON, location.getLineNr(),
                location.getColumnNr());
    }

    private String describePath(JacksonException exception) {
        StringBuilder path = new StringBuilder();
        for (JacksonException.Reference reference : exception.getPath()) {
            if (reference.getIndex() >= 0) {
                path.append('[').append(reference.getIndex()).append(']');
                continue;
            }
            if (!path.isEmpty()) {
                path.append('.');
            }
            path.append(reference.getPropertyName());
        }
        return path.toString();
    }

    private CoachProfile translateCoach(CoachEntry entry, Origin origin) {
        requirePresent(entry, COACH_FIELD, origin);
        String name = requireText(entry.name(), SquadRuleFields.COACH_NAME_FIELD, origin);
        CoachAttributes attributes = translateCoachAttributes(entry.attributes(), origin);
        return new CoachProfile(name, attributes);
    }

    private CoachAttributes translateCoachAttributes(CoachAttributesEntry entry, Origin origin) {
        requirePresent(entry, COACH_ATTRIBUTES_FIELD, origin);
        Integer tacticalReading = entry.tacticalReading();
        requirePresent(tacticalReading, SquadRuleFields.TACTICAL_READING_FIELD, origin);
        try {
            return new CoachAttributes(tacticalReading);
        } catch (SquadRuleViolation violation) {
            throw errorOf(violation, origin);
        }
    }

    private Role translateRole(String term, String field, Origin origin) {
        String text = requireText(term, field, origin);
        String allowedValues = terms.allowedRoles();
        return terms.role(text).orElseThrow(
                () -> errors.inField(origin, field, TeamFileProblem.UNKNOWN_VALUE, text, allowedValues));
    }

    private List<Player> translatePlayers(List<PlayerEntry> entries, String listField, Origin origin) {
        requirePresent(entries, listField, origin);
        List<Player> players = new ArrayList<>();
        for (int index = 0; index < entries.size(); index++) {
            String playerField = playerFieldAt(listField, index);
            Player player = translatePlayer(entries.get(index), playerField, origin);
            players.add(player);
        }
        return players;
    }

    private String playerFieldAt(String listField, int index) {
        return listField + "[" + index + "]";
    }

    private Player translatePlayer(PlayerEntry entry, String playerField, Origin origin) {
        requirePresent(entry, playerField, origin);
        String nameField = playerField + "." + NAME_FIELD;
        String roleField = playerField + "." + ROLE_FIELD;
        String ageField = playerField + "." + AGE_FIELD;
        String attributesField = playerField + "." + ATTRIBUTES_FIELD;
        String name = requireText(entry.name(), nameField, origin);
        Role role = translateRole(entry.role(), roleField, origin);
        int age = ageOrDefault(entry.age());
        DevelopmentTraits traits = translateTraits(entry, playerField, origin);
        PlayerAttributes attributes = translateAttributes(entry.attributes(), attributesField, origin);
        Player player = createPlayer(name, role, age, attributes, ageField, origin);
        return player.withTraits(traits);
    }

    private int ageOrDefault(Integer age) {
        if (age == null) {
            return Player.DEFAULT_AGE;
        }
        return age;
    }

    private DevelopmentTraits translateTraits(PlayerEntry entry, String playerField, Origin origin) {
        int growth = traitOrNeutral(entry.growth());
        int resilience = traitOrNeutral(entry.resilience());
        try {
            return new DevelopmentTraits(growth, resilience);
        } catch (TeamRuleViolation violation) {
            String trait = violatedTrait(violation);
            throw errors.inField(origin, playerField + "." + trait, violation);
        }
    }

    private int traitOrNeutral(Integer trait) {
        if (trait == null) {
            return DevelopmentTraits.NEUTRAL_VALUE;
        }
        return trait;
    }

    private String violatedTrait(TeamRuleViolation violation) {
        Object trait = violation.arguments().get(0);
        return String.valueOf(trait);
    }

    private Player createPlayer(String name, Role role, int age, PlayerAttributes attributes, String ageField,
            Origin origin) {
        try {
            return new Player(name, role, age, attributes);
        } catch (TeamRuleViolation violation) {
            throw errors.inField(origin, ageField, violation);
        }
    }

    private PlayerAttributes translateAttributes(AttributesEntry entry, String attributesField, Origin origin) {
        requirePresent(entry, attributesField, origin);
        int passing = requireInteger(entry.passing(), attributesField, PASSING_FIELD, origin);
        int dribbling = requireInteger(entry.dribbling(), attributesField, DRIBBLING_FIELD, origin);
        int shooting = requireInteger(entry.shooting(), attributesField, SHOOTING_FIELD, origin);
        int tackling = requireInteger(entry.tackling(), attributesField, TACKLING_FIELD, origin);
        int positioning = requireInteger(entry.positioning(), attributesField, POSITIONING_FIELD, origin);
        int pace = requireInteger(entry.pace(), attributesField, PACE_FIELD, origin);
        int aerial = requireInteger(entry.aerial(), attributesField, AERIAL_FIELD, origin);
        int goalkeeping = requireInteger(entry.goalkeeping(), attributesField, GOALKEEPING_FIELD, origin);
        int stamina = requireInteger(entry.stamina(), attributesField, STAMINA_FIELD, origin);
        try {
            return new PlayerAttributes(passing, dribbling, shooting, tackling, positioning, pace, aerial,
                    goalkeeping, stamina);
        } catch (TeamRuleViolation violation) {
            throw errors.inField(origin, attributesField, violation);
        }
    }

    private Squad createSquad(String name, CoachProfile coach, List<Player> players, Origin origin) {
        try {
            Squad squad = new Squad(name, coach, players);
            feasibleFormations.requireAtLeastOne(squad.players());
            return squad;
        } catch (SquadRuleViolation violation) {
            throw errorOf(violation, origin);
        }
    }

    private InvalidTeamFileException errorOf(SquadRuleViolation violation, Origin origin) {
        String field = ruleFields.fieldOf(violation.rule());
        return errors.inField(origin, field, violation);
    }

    private void requirePresent(Object value, String field, Origin origin) {
        if (value == null) {
            throw errors.inField(origin, field, TeamFileProblem.MISSING);
        }
    }

    private String requireText(String value, String field, Origin origin) {
        requirePresent(value, field, origin);
        if (value.isBlank()) {
            throw errors.inField(origin, field, TeamFileProblem.BLANK);
        }
        return value;
    }

    private int requireInteger(Integer value, String attributesField, String attribute, Origin origin) {
        String field = attributesField + "." + attribute;
        requirePresent(value, field, origin);
        return value;
    }
}

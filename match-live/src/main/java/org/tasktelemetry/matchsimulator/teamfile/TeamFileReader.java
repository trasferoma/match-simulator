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
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.TeamRuleViolation;
import org.tasktelemetry.matchsimulator.message.UserMessages;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileDocument.AttributesEntry;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileDocument.CoachAttributesEntry;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileDocument.CoachEntry;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileDocument.PlayerEntry;

import tools.jackson.core.JacksonException;
import tools.jackson.core.TokenStreamLocation;
import tools.jackson.core.exc.InputCoercionException;
import tools.jackson.core.exc.StreamReadException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.exc.UnrecognizedPropertyException;
import tools.jackson.databind.json.JsonMapper;

public final class TeamFileReader {

    private static final String NAME_FIELD = "name";
    private static final String ROLE_FIELD = "role";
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
        requireRegularFile(file);
        String content = readContent(() -> Files.newInputStream(file), file);
        return translate(content, file);
    }

    public Squad read(String content, Path source) {
        Objects.requireNonNull(content, "team file content must not be null");
        Objects.requireNonNull(source, "team file source must not be null");
        return translate(content, source);
    }

    public Squad read(TeamFileOpening opening, Path source) {
        Objects.requireNonNull(opening, "team file opening must not be null");
        Objects.requireNonNull(source, "team file source must not be null");
        String content = readContent(opening, source);
        return translate(content, source);
    }

    private Squad translate(String content, Path source) {
        TeamFileDocument document = parse(content, source);
        String name = requireText(document.name(), SquadRuleFields.SQUAD_NAME_FIELD, source);
        CoachProfile coach = translateCoach(document.coach(), source);
        List<Player> players = translatePlayers(document.players(), SquadRuleFields.PLAYERS_FIELD, source);
        return createSquad(name, coach, players, source);
    }

    private TeamFileDocument parse(String content, Path file) {
        try {
            TeamFileDocument document = mapper.readValue(content, TeamFileDocument.class);
            if (document == null) {
                throw errors.inFile(file, TeamFileProblem.NOT_A_TEAM_OBJECT);
            }
            return document;
        } catch (JacksonException exception) {
            throw translateParsingFailure(exception, file);
        }
    }

    private void requireRegularFile(Path file) {
        if (!Files.isRegularFile(file)) {
            throw errors.inFile(file, TeamFileProblem.NOT_FOUND);
        }
    }

    private String readContent(TeamFileOpening opening, Path source) {
        try (InputStream input = opening.open()) {
            return decodeStrictUtf8(input);
        } catch (IOException exception) {
            throw errors.inFileCausedBy(source, exception, TeamFileProblem.NOT_READABLE);
        }
    }

    private String decodeStrictUtf8(InputStream input) throws IOException {
        CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        ByteBuffer bytes = ByteBuffer.wrap(input.readAllBytes());
        return decoder.decode(bytes).toString();
    }

    private InvalidTeamFileException translateParsingFailure(JacksonException exception, Path file) {
        if (isSyntaxError(exception)) {
            return describeSyntaxError(exception, file);
        }
        String field = describePath(exception);
        if (field.isEmpty()) {
            return errors.inFileCausedBy(file, exception, TeamFileProblem.NOT_A_TEAM_OBJECT);
        }
        if (exception instanceof UnrecognizedPropertyException) {
            return errors.inField(file, field, TeamFileProblem.UNKNOWN_FIELD);
        }
        return errors.inField(file, field, TeamFileProblem.WRONG_VALUE_TYPE);
    }

    private boolean isSyntaxError(JacksonException exception) {
        return exception instanceof StreamReadException && !(exception instanceof InputCoercionException);
    }

    private InvalidTeamFileException describeSyntaxError(JacksonException exception, Path file) {
        TokenStreamLocation location = exception.getLocation();
        return errors.inFileCausedBy(file, exception, TeamFileProblem.NOT_JSON, location.getLineNr(),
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

    private CoachProfile translateCoach(CoachEntry entry, Path file) {
        requirePresent(entry, COACH_FIELD, file);
        String name = requireText(entry.name(), SquadRuleFields.COACH_NAME_FIELD, file);
        CoachAttributes attributes = translateCoachAttributes(entry.attributes(), file);
        return new CoachProfile(name, attributes);
    }

    private CoachAttributes translateCoachAttributes(CoachAttributesEntry entry, Path file) {
        requirePresent(entry, COACH_ATTRIBUTES_FIELD, file);
        Integer tacticalReading = entry.tacticalReading();
        requirePresent(tacticalReading, SquadRuleFields.TACTICAL_READING_FIELD, file);
        try {
            return new CoachAttributes(tacticalReading);
        } catch (SquadRuleViolation violation) {
            throw errorOf(violation, file);
        }
    }

    private Role translateRole(String term, String field, Path file) {
        String text = requireText(term, field, file);
        String allowedValues = terms.allowedRoles();
        return terms.role(text).orElseThrow(
                () -> errors.inField(file, field, TeamFileProblem.UNKNOWN_VALUE, text, allowedValues));
    }

    private List<Player> translatePlayers(List<PlayerEntry> entries, String listField, Path file) {
        requirePresent(entries, listField, file);
        List<Player> players = new ArrayList<>();
        for (int index = 0; index < entries.size(); index++) {
            String playerField = listField + "[" + index + "]";
            Player player = translatePlayer(entries.get(index), playerField, file);
            players.add(player);
        }
        return players;
    }

    private Player translatePlayer(PlayerEntry entry, String playerField, Path file) {
        requirePresent(entry, playerField, file);
        String nameField = playerField + "." + NAME_FIELD;
        String roleField = playerField + "." + ROLE_FIELD;
        String attributesField = playerField + "." + ATTRIBUTES_FIELD;
        String name = requireText(entry.name(), nameField, file);
        Role role = translateRole(entry.role(), roleField, file);
        PlayerAttributes attributes = translateAttributes(entry.attributes(), attributesField, file);
        return new Player(name, role, attributes);
    }

    private PlayerAttributes translateAttributes(AttributesEntry entry, String attributesField, Path file) {
        requirePresent(entry, attributesField, file);
        int passing = requireInteger(entry.passing(), attributesField, PASSING_FIELD, file);
        int dribbling = requireInteger(entry.dribbling(), attributesField, DRIBBLING_FIELD, file);
        int shooting = requireInteger(entry.shooting(), attributesField, SHOOTING_FIELD, file);
        int tackling = requireInteger(entry.tackling(), attributesField, TACKLING_FIELD, file);
        int positioning = requireInteger(entry.positioning(), attributesField, POSITIONING_FIELD, file);
        int pace = requireInteger(entry.pace(), attributesField, PACE_FIELD, file);
        int aerial = requireInteger(entry.aerial(), attributesField, AERIAL_FIELD, file);
        int goalkeeping = requireInteger(entry.goalkeeping(), attributesField, GOALKEEPING_FIELD, file);
        int stamina = requireInteger(entry.stamina(), attributesField, STAMINA_FIELD, file);
        try {
            return new PlayerAttributes(passing, dribbling, shooting, tackling, positioning, pace, aerial,
                    goalkeeping, stamina);
        } catch (TeamRuleViolation violation) {
            throw errors.inField(file, attributesField, violation);
        }
    }

    private Squad createSquad(String name, CoachProfile coach, List<Player> players, Path file) {
        try {
            Squad squad = new Squad(name, coach, players);
            feasibleFormations.requireAtLeastOne(squad.players());
            return squad;
        } catch (SquadRuleViolation violation) {
            throw errorOf(violation, file);
        }
    }

    private InvalidTeamFileException errorOf(SquadRuleViolation violation, Path file) {
        String field = ruleFields.fieldOf(violation.rule());
        return errors.inField(file, field, violation);
    }

    private void requirePresent(Object value, String field, Path file) {
        if (value == null) {
            throw errors.inField(file, field, TeamFileProblem.MISSING);
        }
    }

    private String requireText(String value, String field, Path file) {
        requirePresent(value, field, file);
        if (value.isBlank()) {
            throw errors.inField(file, field, TeamFileProblem.BLANK);
        }
        return value;
    }

    private int requireInteger(Integer value, String attributesField, String attribute, Path file) {
        String field = attributesField + "." + attribute;
        requirePresent(value, field, file);
        return value;
    }
}

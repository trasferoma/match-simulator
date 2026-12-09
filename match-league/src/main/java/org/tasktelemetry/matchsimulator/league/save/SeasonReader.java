package org.tasktelemetry.matchsimulator.league.save;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.Season;

import tools.jackson.core.JacksonException;
import tools.jackson.core.TokenStreamLocation;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

public final class SeasonReader {

    private static final String FORMAT_VERSION_FIELD = "formatVersion";
    private static final String DOCUMENT_FIELD = "(document)";

    private final SaveFileErrors errors;
    private final SeasonDocumentMapper documentMapper;
    private final JsonMapper mapper = JsonMapper.builder()
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    public SeasonReader() {
        this.errors = SaveFileErrors.italian();
        this.documentMapper = SeasonDocumentMapper.italian();
    }

    public Season read(InputStream in) {
        Objects.requireNonNull(in, "input stream must not be null");
        String content = readContent(in);
        JsonNode root = parseJson(content);
        SeasonDocument document = bindDocument(root);
        return translateDocument(document);
    }

    private Season translateDocument(SeasonDocument document) {
        return documentMapper.toSeason(document);
    }

    private String readContent(InputStream in) {
        try {
            byte[] bytes = in.readAllBytes();
            return decodeStrictUtf8(bytes);
        } catch (IOException exception) {
            throw errors.notReadable(exception);
        }
    }

    private String decodeStrictUtf8(byte[] bytes) throws CharacterCodingException {
        CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        ByteBuffer buffer = ByteBuffer.wrap(bytes);
        return decoder.decode(buffer).toString();
    }

    private JsonNode parseJson(String content) {
        if (content.isBlank()) {
            throw errors.notJson(null, 1, 1);
        }
        JsonNode root = readTree(content);
        if (!root.isObject()) {
            throw errors.wrongValueType(DOCUMENT_FIELD, null);
        }
        return root;
    }

    private JsonNode readTree(String content) {
        try {
            return mapper.readTree(content);
        } catch (JacksonException exception) {
            TokenStreamLocation location = exception.getLocation();
            if (location == null) {
                throw errors.notJson(exception, 1, 1);
            }
            throw errors.notJson(exception, location.getLineNr(), location.getColumnNr());
        }
    }

    private SeasonDocument bindDocument(JsonNode root) {
        requireSupportedVersion(root);
        try {
            return mapper.treeToValue(root, SeasonDocument.class);
        } catch (JacksonException exception) {
            String field = describePath(exception);
            throw errors.wrongValueType(field, exception);
        }
    }

    private void requireSupportedVersion(JsonNode root) {
        JsonNode version = root.get(FORMAT_VERSION_FIELD);
        if (version == null || version.isNull()) {
            throw errors.missingField(FORMAT_VERSION_FIELD);
        }
        if (!version.isIntegralNumber()) {
            throw errors.wrongValueType(FORMAT_VERSION_FIELD, null);
        }
        if (!isReadableVersion(version)) {
            String versionText = version.toString();
            throw errors.unknownVersion(versionText, SeasonDocument.FORMAT_VERSION);
        }
    }

    private boolean isReadableVersion(JsonNode version) {
        if (!version.canConvertToInt()) {
            return false;
        }
        int number = version.intValue();
        return number >= SeasonDocument.OLDEST_READABLE_VERSION && number <= SeasonDocument.FORMAT_VERSION;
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
        if (path.isEmpty()) {
            return DOCUMENT_FIELD;
        }
        return path.toString();
    }
}

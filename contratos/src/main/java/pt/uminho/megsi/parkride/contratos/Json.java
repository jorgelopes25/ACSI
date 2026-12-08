package pt.uminho.megsi.parkride.contratos;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

/** ObjectMapper partilhado: horas ISO 8601 em UTC, campos nulos omitidos. */
public final class Json {
    public static final ObjectMapper MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .setSerializationInclusion(JsonInclude.Include.NON_NULL);

    private Json() {}

    public static String escrever(Object o) {
        try {
            return MAPPER.writeValueAsString(o);
        } catch (Exception e) {
            throw new IllegalStateException("Falha a serializar " + o, e);
        }
    }

    public static <T> T ler(String s, Class<T> tipo) {
        if (s == null) return null;
        try {
            return MAPPER.readValue(s, tipo);
        } catch (Exception e) {
            throw new IllegalArgumentException("JSON inválido para " + tipo.getSimpleName() + ": " + s, e);
        }
    }

    public static JsonNode arvore(String s) {
        try {
            return MAPPER.readTree(s);
        } catch (Exception e) {
            throw new IllegalArgumentException("JSON inválido: " + s, e);
        }
    }

    public static <T> T converter(Object o, Class<T> tipo) {
        return MAPPER.convertValue(o, tipo);
    }

    public static ObjectNode objeto() {
        return MAPPER.createObjectNode();
    }
}

package pt.uminho.megsi.parkride.contratos.util;

import org.apache.kafka.common.serialization.Deserializer;
import org.apache.kafka.common.serialization.Serde;
import org.apache.kafka.common.serialization.Serializer;
import pt.uminho.megsi.parkride.contratos.Json;

import java.nio.charset.StandardCharsets;

/** Serde JSON simples (sem cabeçalhos de tipo); null ↔ tombstone. */
public class JsonSerde<T> implements Serde<T> {
    private final Class<T> tipo;

    public JsonSerde(Class<T> tipo) {
        this.tipo = tipo;
    }

    @Override
    public Serializer<T> serializer() {
        return (topic, data) -> data == null ? null : Json.escrever(data).getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public Deserializer<T> deserializer() {
        return (topic, data) -> data == null ? null : Json.ler(new String(data, StandardCharsets.UTF_8), tipo);
    }
}

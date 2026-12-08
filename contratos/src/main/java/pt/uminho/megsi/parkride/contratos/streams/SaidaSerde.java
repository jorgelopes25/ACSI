package pt.uminho.megsi.parkride.contratos.streams;

import org.apache.kafka.common.serialization.Deserializer;
import org.apache.kafka.common.serialization.Serde;
import org.apache.kafka.common.serialization.Serializer;
import org.apache.kafka.streams.processor.TopicNameExtractor;
import pt.uminho.megsi.parkride.contratos.Json;

import java.nio.charset.StandardCharsets;

/** Serializa só o valor da {@link Saida}; o tópico vem do {@link #EXTRATOR}. */
public class SaidaSerde implements Serde<Saida> {
    public static final TopicNameExtractor<String, Saida> EXTRATOR = (k, v, ctx) -> v.topico();

    @Override
    public Serializer<Saida> serializer() {
        return (t, s) -> s == null || s.valor() == null ? null : Json.escrever(s.valor()).getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public Deserializer<Saida> deserializer() {
        return (t, d) -> {
            throw new UnsupportedOperationException("Saida só é escrita");
        };
    }
}

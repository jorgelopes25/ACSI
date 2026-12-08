package pt.uminho.megsi.parkride.contratos.streams;

import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.kstream.Consumed;
import org.apache.kafka.streams.processor.api.Processor;
import org.apache.kafka.streams.processor.api.ProcessorContext;
import org.apache.kafka.streams.processor.api.Record;
import org.apache.kafka.streams.state.KeyValueIterator;
import org.apache.kafka.streams.state.KeyValueStore;
import org.apache.kafka.streams.state.Stores;
import pt.uminho.megsi.parkride.contratos.util.JsonSerde;

import java.util.ArrayList;
import java.util.List;

/**
 * Tabelas de referência materializadas localmente em cada réplica (DA3, DA9): uma store
 * global em memória, reconstruída a partir do tópico compactado no arranque. Nenhum filter
 * a escreve; só o tópico a atualiza (propriedade 2 do Pipes and Filters).
 */
public final class TabelasGlobais {
    private TabelasGlobais() {}

    public static <V> void registar(StreamsBuilder b, String topico, String store, Class<V> tipo) {
        JsonSerde<V> serde = new JsonSerde<>(tipo);
        b.addGlobalStore(
                Stores.keyValueStoreBuilder(Stores.inMemoryKeyValueStore(store), Serdes.String(), serde).withLoggingDisabled(),
                topico, Consumed.with(Serdes.String(), serde),
                () -> new Processor<String, V, Void, Void>() {
                    private KeyValueStore<String, V> kv;

                    @Override
                    public void init(ProcessorContext<Void, Void> ctx) {
                        kv = ctx.getStateStore(store);
                    }

                    @Override
                    public void process(Record<String, V> r) {
                        if (r.key() == null) return;
                        if (r.value() == null) kv.delete(r.key());
                        else kv.put(r.key(), r.value());
                    }
                });
    }

    public static <V> List<V> todos(KeyValueStore<String, V> kv) {
        List<V> out = new ArrayList<>();
        try (KeyValueIterator<String, V> it = kv.all()) {
            it.forEachRemaining(e -> out.add(e.value));
        }
        return out;
    }
}

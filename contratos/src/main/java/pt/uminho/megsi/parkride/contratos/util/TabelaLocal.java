package pt.uminho.megsi.parkride.contratos.util;

import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.errors.WakeupException;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import pt.uminho.megsi.parkride.contratos.Json;

import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Materialização local de uma tabela compactada (DA9) para os serviços que não usam
 * Kafka Streams. Cada réplica lê o tópico desde o início, sem grupo de consumidores,
 * e mantém em memória o último valor de cada chave. Um tombstone remove a chave.
 */
public class TabelaLocal<T> implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(TabelaLocal.class);

    private final String topico;
    private final Class<T> tipo;
    private final Map<String, T> valores = new ConcurrentHashMap<>();
    private final KafkaConsumer<String, String> consumer;
    private final Thread thread;
    private volatile boolean ativo = true;

    public TabelaLocal(String bootstrap, String topico, Class<T> tipo) {
        this.topico = topico;
        this.tipo = tipo;
        Properties p = new Properties();
        p.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrap);
        p.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        p.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        p.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, "false");
        p.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        this.consumer = new KafkaConsumer<>(p);
        this.thread = new Thread(this::correr, "tabela-" + topico);
        this.thread.setDaemon(true);
        this.thread.start();
    }

    private void correr() {
        try {
            List<TopicPartition> particoes = List.of();
            while (ativo && particoes.isEmpty()) {
                particoes = consumer.partitionsFor(topico, Duration.ofSeconds(10)).stream()
                        .map(i -> new TopicPartition(i.topic(), i.partition())).toList();
                if (particoes.isEmpty()) Thread.sleep(2000);
            }
            consumer.assign(particoes);
            consumer.seekToBeginning(particoes);
            while (ativo) {
                for (ConsumerRecord<String, String> r : consumer.poll(Duration.ofMillis(500))) {
                    if (r.key() == null) continue;
                    if (r.value() == null) valores.remove(r.key());
                    else valores.put(r.key(), Json.ler(r.value(), tipo));
                }
            }
        } catch (WakeupException | InterruptedException e) {
            // a terminar
        } catch (Exception e) {
            log.error("Tabela local {} parou", topico, e);
        } finally {
            consumer.close();
        }
    }

    public Optional<T> obter(String chave) {
        return Optional.ofNullable(valores.get(chave));
    }

    public Collection<T> todos() {
        return valores.values();
    }

    @Override
    public void close() {
        ativo = false;
        consumer.wakeup();
    }
}

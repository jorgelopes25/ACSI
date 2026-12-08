package pt.uminho.megsi.parkride.pedidos;

import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.kstream.Consumed;
import org.apache.kafka.streams.kstream.KStream;
import org.apache.kafka.streams.kstream.Produced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pt.uminho.megsi.parkride.contratos.Topicos;
import pt.uminho.megsi.parkride.contratos.pipes.Pedido;
import pt.uminho.megsi.parkride.contratos.streams.SaidaSerde;
import pt.uminho.megsi.parkride.contratos.streams.TabelasGlobais;
import pt.uminho.megsi.parkride.contratos.tabelas.Zona;
import pt.uminho.megsi.parkride.contratos.util.JsonSerde;
import pt.uminho.megsi.parkride.googlemaps.GoogleMapsCliente;

/** Filters F1 e F2 do pipeline (Kafka Streams, DA8). Os filters só se ligam por pipes. */
@Configuration
public class Topologia {
    public static final String STORE_ZONAS = "zonas-store";

    @Bean
    public KStream<String, Pedido> pipelinePedidos(StreamsBuilder b, PedidosRepositorio repo, GoogleMapsCliente maps) {
        JsonSerde<Pedido> serde = new JsonSerde<>(Pedido.class);
        Produced<String, pt.uminho.megsi.parkride.contratos.streams.Saida> saida = Produced.with(Serdes.String(), new SaidaSerde());

        TabelasGlobais.registar(b, Topicos.ZONAS, STORE_ZONAS, Zona.class);

        KStream<String, Pedido> pedidos = b.stream(Topicos.PEDIDO, Consumed.with(Serdes.String(), serde));
        pedidos.processValues(() -> new FiltroValidacao(repo)).to(SaidaSerde.EXTRATOR, saida);

        b.stream(Topicos.PEDIDO_VALIDADO, Consumed.with(Serdes.String(), serde))
                .processValues(() -> new FiltroGeocodificacao(maps, repo)).to(SaidaSerde.EXTRATOR, saida);
        return pedidos;
    }
}

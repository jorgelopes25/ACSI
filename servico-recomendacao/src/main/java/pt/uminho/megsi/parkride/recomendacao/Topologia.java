package pt.uminho.megsi.parkride.recomendacao;

import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.kstream.Consumed;
import org.apache.kafka.streams.kstream.KStream;
import org.apache.kafka.streams.kstream.Produced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pt.uminho.megsi.parkride.contratos.Topicos;
import pt.uminho.megsi.parkride.contratos.pipes.Combinacoes;
import pt.uminho.megsi.parkride.contratos.pipes.ParquesCandidatos;
import pt.uminho.megsi.parkride.contratos.pipes.Pedido;
import pt.uminho.megsi.parkride.contratos.pipes.SemProposta;
import pt.uminho.megsi.parkride.contratos.streams.Saida;
import pt.uminho.megsi.parkride.contratos.streams.SaidaSerde;
import pt.uminho.megsi.parkride.contratos.streams.TabelasGlobais;
import pt.uminho.megsi.parkride.contratos.tabelas.Bloqueio;
import pt.uminho.megsi.parkride.contratos.tabelas.Carreira;
import pt.uminho.megsi.parkride.contratos.tabelas.Parque;
import pt.uminho.megsi.parkride.contratos.util.JsonSerde;

/**
 * Filters F3, F4, F6 e F7 (Kafka Streams, DA8). F5 corre no Conector Google Maps (Servidor de
 * Integração): o pipeline atravessa os dois servidores apenas por tópicos.
 */
@Configuration
public class Topologia {
    public static final String STORE_OCUPACAO = "ocupacao-store";
    public static final String STORE_HORARIOS = "horarios-store";
    public static final String STORE_BLOQUEIOS = "bloqueios-store";

    @Bean
    public KStream<String, Pedido> pipelineRecomendacao(StreamsBuilder b, Parametros par) {
        Produced<String, Saida> saida = Produced.with(Serdes.String(), new SaidaSerde());

        TabelasGlobais.registar(b, Topicos.OCUPACAO, STORE_OCUPACAO, Parque.class);
        TabelasGlobais.registar(b, Topicos.HORARIOS, STORE_HORARIOS, Carreira.class);
        TabelasGlobais.registar(b, Topicos.BLOQUEIOS, STORE_BLOQUEIOS, Bloqueio.class);

        KStream<String, Pedido> entrada = b.stream(Topicos.PEDIDO_GEOCODIFICADO,
                Consumed.with(Serdes.String(), new JsonSerde<>(Pedido.class)));
        entrada.processValues(() -> new FiltroParques(par))
                .to(Topicos.PARQUES_CANDIDATOS, Produced.with(Serdes.String(), new JsonSerde<>(ParquesCandidatos.class)));

        b.stream(Topicos.PARQUES_CANDIDATOS, Consumed.with(Serdes.String(), new JsonSerde<>(ParquesCandidatos.class)))
                .processValues(() -> new FiltroCarreiras(par))
                .to(Topicos.COMBINACOES, Produced.with(Serdes.String(), new JsonSerde<>(Combinacoes.class)));

        b.stream(Topicos.COMBINACOES_COM_TEMPOS, Consumed.with(Serdes.String(), new JsonSerde<>(Combinacoes.class)))
                .processValues(() -> new MotorRecomendacao(par)).to(SaidaSerde.EXTRATOR, saida);

        b.stream(Topicos.SEM_PROPOSTA, Consumed.with(Serdes.String(), new JsonSerde<>(SemProposta.class)))
                .processValues(() -> new ControloAlternativas(par)).to(SaidaSerde.EXTRATOR, saida);
        return entrada;
    }
}

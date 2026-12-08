package pt.uminho.megsi.parkride.recomendacao;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import pt.uminho.megsi.parkride.contratos.Json;
import pt.uminho.megsi.parkride.contratos.Topicos;
import pt.uminho.megsi.parkride.contratos.pipes.Proposta;

import java.sql.Timestamp;

/** {O2.3.d} Propostas – data sink do pipeline: só recebe dados pelo pipe «propostas». */
@Component
public class DataSinkPropostas {
    private final JdbcTemplate jdbc;

    public DataSinkPropostas(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @KafkaListener(topics = Topicos.PROPOSTAS, groupId = "recomendacao-data-sink")
    public void guardar(String json) {
        Proposta p = Json.ler(json, Proposta.class);
        jdbc.update("""
                INSERT INTO recomendacao.propostas (id_proposta, id_pedido, conteudo, valida_ate, estimada, alternativa)
                VALUES (?,?,?,?,?,?) ON CONFLICT (id_proposta) DO NOTHING""",
                p.idProposta, p.idPedido, json, Timestamp.from(p.validaAte), Boolean.TRUE.equals(p.estimada),
                Boolean.TRUE.equals(p.alternativa));
    }
}

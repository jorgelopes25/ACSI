package pt.uminho.megsi.parkride.pedidos;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import com.fasterxml.jackson.databind.JsonNode;
import pt.uminho.megsi.parkride.contratos.Coordenadas;
import pt.uminho.megsi.parkride.contratos.Envelope;
import pt.uminho.megsi.parkride.contratos.Produtores;
import pt.uminho.megsi.parkride.contratos.Topicos;
import pt.uminho.megsi.parkride.contratos.pipes.OpcaoProposta;
import pt.uminho.megsi.parkride.contratos.pipes.Pedido;
import pt.uminho.megsi.parkride.contratos.pipes.Proposta;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Comandos sobre o pedido («comandos-pedido»): aceitar (UC1.1), editar ({O1.2.c}, UC1.2),
 * eliminar ({O1.3.c}, UC1.3), consultar, e a localização do dispositivo ({O1.4.c}, UC1.4).
 */
@Component
public class ComandosPedido {
    private static final Logger log = LoggerFactory.getLogger(ComandosPedido.class);
    private static final Set<String> ENCERRADOS = Set.of(Estados.CONCLUIDO, Estados.CANCELADO);

    private final PedidosRepositorio repo;
    private final Publicador pub;

    public ComandosPedido(PedidosRepositorio repo, Publicador pub) {
        this.repo = repo;
        this.pub = pub;
    }

    @KafkaListener(topics = Topicos.COMANDOS_PEDIDO, groupId = "servico-pedidos")
    public void receber(String json) {
        Envelope c = Envelope.ler(json);
        log.info("comandos-pedido {} {}", c.tipo(), c.idPedido());
        switch (c.tipo()) {
            case "aceitar" -> aceitar(c);
            case "editar" -> editar(c);
            case "eliminar" -> eliminar(c);
            case "consultar" -> consultar(c.idPedido());
            case "obterLocalizacao" -> pub.notificar("pedirLocalizacao", c.idPedido(), Produtores.O1_4_C,
                    Map.of("motivo", Optional.ofNullable(c.texto("motivo")).orElse("confirmacaoPresenca")));
            case "localizacao" -> localizacao(c);
            default -> log.warn("Comando desconhecido: {}", c.tipo());
        }
    }

    private void aceitar(Envelope c) {
        String id = c.idPedido();
        Optional<Map<String, Object>> row = repo.obter(id);
        if (row.isEmpty() || ENCERRADOS.contains((String) row.get().get("estado"))) {
            recusar(id, "aceitacaoRecusada", "O pedido não existe ou já está encerrado.");
            return;
        }
        Optional<Proposta> prop = Optional.ofNullable(c.texto("idProposta")).flatMap(ip -> repo.propostaComEspera(id, ip));
        if (prop.isEmpty() || !id.equals(prop.get().idPedido)) {
            recusar(id, "aceitacaoRecusada", "Proposta desconhecida.");
            return;
        }
        Proposta p = prop.get();
        if (p.validaAte != null && p.validaAte.isBefore(Instant.now())) { // RN04 – FA8
            pub.notificar("propostaExpirada", id, Produtores.O1_1_C, Map.of("mensagem", "A proposta expirou. A recalcular…"));
            Pedido pedido = PedidosRepositorio.paraPipe(row.get());
            pedido.origemPedido = Estados.ACEITE.equals(row.get().get("estado")) ? "recalculo" : "novo";
            if ("novo".equals(pedido.origemPedido)) repo.definirEstado(id, Estados.SUBMETIDO);
            pub.pipe(Topicos.PEDIDO, id, pedido);
            return;
        }
        int opcao = c.dados().path("opcao").asInt(0);
        OpcaoProposta o = p.opcao(opcao);
        if (o == null) {
            recusar(id, "aceitacaoRecusada", "Opção inválida.");
            return;
        }
        repo.aceitar(id, p, opcao, o);
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("estado", Estados.ACEITE);
        d.put("idProposta", p.idProposta);
        d.put("opcao", opcao);
        d.put("parque", o);
        pub.notificar("pedidoAceite", id, Produtores.O1_1_C, d);
    }

    private void editar(Envelope c) {
        String id = c.idPedido();
        Optional<Map<String, Object>> row = repo.obter(id);
        if (row.isEmpty() || !Estados.ACEITE.equals(row.get().get("estado"))) {
            recusar(id, "edicaoRecusada", "Só é possível editar um pedido Aceite, antes da compra dos títulos.");
            return;
        }
        Pedido p = PedidosRepositorio.paraPipe(row.get());
        if (p.origem == null) {
            recusar(id, "edicaoRecusada", "O pedido já não tem origem registada.");
            return;
        }
        if (c.dados().hasNonNull("destino") && !c.texto("destino").isBlank() && !c.texto("destino").equals(p.destino)) {
            p.destino = c.texto("destino");
            p.destinoCoordenadas = null; // destino novo escrito à mão: volta a ser geocodificado
        }
        JsonNode dc = c.dados().get("destinoCoordenadas");
        if (dc != null && dc.has("lat")) p.destinoCoordenadas = new Coordenadas(dc.get("lat").asDouble(), dc.get("lon").asDouble());
        if (c.dados().hasNonNull("ocupantes")) p.ocupantes = c.dados().get("ocupantes").asInt();
        if (p.ocupantes < 1 || p.ocupantes > 9) {
            recusar(id, "edicaoRecusada", "O número de ocupantes deve estar entre 1 e 9 (RN01).");
            return;
        }
        p.origemPedido = "edicao";
        pub.pipe(Topicos.PEDIDO, id, p); // republicação: volta a passar por todos os filters
    }

    private void eliminar(Envelope c) {
        String id = c.idPedido();
        Optional<Map<String, Object>> row = repo.obter(id);
        if (row.isEmpty()) {
            recusar(id, "eliminacaoRecusada", "Pedido desconhecido.");
        } else if (Estados.CONCLUIDO.equals(row.get().get("estado"))) {
            recusar(id, "eliminacaoRecusada", "Já existem títulos comprados para este pedido (FA1 do UC1.3).");
        } else if (Boolean.TRUE.equals(row.get().get("pagamento_confirmado"))) {
            // o pagamento já foi cobrado e a emissão está em curso: o estado Concluído pode ainda não ter chegado
            recusar(id, "eliminacaoRecusada", "Há uma compra de títulos paga para este pedido (FA1 do UC1.3).");
        } else {
            repo.encerrar(id, Estados.CANCELADO, null);
            pub.notificar("pedidoCancelado", id, Produtores.O1_3_C, Map.of("estado", Estados.CANCELADO));
        }
    }

    private void consultar(String id) {
        repo.obter(id).ifPresentOrElse(r -> {
            Map<String, Object> d = new LinkedHashMap<>();
            r.forEach((k, v) -> d.put(k, v instanceof java.sql.Timestamp ts ? ts.toInstant().toString() : v));
            d.remove("ultima_proposta");
            d.remove("edicao_pendente");
            Optional.ofNullable((String) r.get("id_proposta")).flatMap(repo::proposta).ifPresent(p -> d.put("proposta", p));
            pub.notificar("estadoPedido", id, Produtores.O1_1_C, d);
        }, () -> recusar(id, "pedidoDesconhecido", "Pedido desconhecido."));
    }

    /** {O1.4.c}: a posição é usada no momento e não é guardada (RNF06). */
    private void localizacao(Envelope c) {
        Map<String, Object> d = new LinkedHashMap<>();
        boolean disponivel = c.dados().path("disponivel").asBoolean(false) && c.dados().path("consentimento").asBoolean(false);
        d.put("disponivel", disponivel);
        d.put("consentimento", c.dados().path("consentimento").asBoolean(false));
        if (disponivel) {
            d.put("posicao", Map.of("lat", c.dados().path("lat").asDouble(), "lon", c.dados().path("lon").asDouble()));
            d.put("precisaoM", c.dados().path("precisaoM").asInt(0));
        }
        pub.enviar(Topicos.EVENTOS_COMPRA, Envelope.de("localizacao", c.idPedido(), Produtores.O1_4_C, d));
    }

    private void recusar(String id, String tipo, String motivo) {
        pub.notificar(tipo, id, Produtores.O1_1_C, Map.of("motivo", motivo));
    }
}

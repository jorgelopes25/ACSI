package pt.uminho.megsi.parkride.gateway;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import pt.uminho.megsi.parkride.contratos.Json;
import pt.uminho.megsi.parkride.contratos.Topicos;

/**
 * Entrega por push: subscreve «propostas», «erro» e «notificacoes» e entrega cada mensagem à
 * sessão a que pertence o idPedido (DA2, DA6). Cada réplica usa o seu próprio grupo de
 * consumidores (todas recebem tudo) e só entrega às sessões que tem ligadas.
 */
@Component
public class EntregaPush {
    private final Sessoes sessoes;

    public EntregaPush(Sessoes sessoes) {
        this.sessoes = sessoes;
    }

    @KafkaListener(topics = {Topicos.PROPOSTAS, Topicos.ERRO, Topicos.NOTIFICACOES},
            groupId = "gateway-#{T(java.util.UUID).randomUUID().toString()}",
            properties = {"auto.offset.reset=latest"})
    public void entregar(ConsumerRecord<String, String> r) {
        if (r.value() == null) return;
        JsonNode v = Json.arvore(r.value());
        ObjectNode out = Json.objeto();
        String idPedido;
        switch (r.topic()) {
            case Topicos.PROPOSTAS -> {
                out.put("tipo", "proposta");
                idPedido = v.path("idPedido").asText();
                out.set("dados", v);
            }
            case Topicos.ERRO -> {
                out.put("tipo", "erro");
                idPedido = v.path("idPedido").asText();
                out.set("dados", v);
            }
            default -> {
                out.put("tipo", v.path("tipo").asText());
                idPedido = v.hasNonNull("idPedido") ? v.get("idPedido").asText() : null;
                out.set("dados", v.path("dados"));
                out.put("produtor", v.path("produtor").asText());
                out.put("dataHora", v.path("dataHora").asText());
            }
        }
        if (idPedido != null && !idPedido.isBlank()) {
            out.put("idPedido", idPedido);
            sessoes.enviarPedido(idPedido, out.toString());
        } else if ("municipal".equals(v.path("dados").path("canal").asText())) {
            sessoes.enviarMunicipais(out.toString());
        }
    }
}

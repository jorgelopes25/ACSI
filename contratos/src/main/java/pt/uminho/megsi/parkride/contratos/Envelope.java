package pt.uminho.megsi.parkride.contratos;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.UUID;

/**
 * Envelope comum dos comandos, eventos e notificações.
 * O {@code tipo} diz ao consumidor o que fazer, porque um tópico leva vários tipos.
 */
public record Envelope(String idMensagem, String tipo, String idPedido, String produtor,
                       Instant dataHora, JsonNode dados) {

    public static Envelope de(String tipo, String idPedido, String produtor, Object dados) {
        JsonNode d = dados == null ? Json.objeto() : Json.MAPPER.valueToTree(dados);
        return new Envelope(UUID.randomUUID().toString(), tipo, idPedido, produtor, Instant.now(), d);
    }

    public String texto(String campo) {
        JsonNode n = dados == null ? null : dados.get(campo);
        return n == null || n.isNull() ? null : n.asText();
    }

    public String json() {
        return Json.escrever(this);
    }

    public static Envelope ler(String json) {
        return Json.ler(json, Envelope.class);
    }
}

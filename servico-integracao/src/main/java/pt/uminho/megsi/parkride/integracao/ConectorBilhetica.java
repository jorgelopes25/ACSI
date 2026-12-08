package pt.uminho.megsi.parkride.integracao;

import com.fasterxml.jackson.databind.JsonNode;
import org.apache.camel.builder.RouteBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import pt.uminho.megsi.parkride.contratos.Envelope;
import pt.uminho.megsi.parkride.contratos.Json;
import pt.uminho.megsi.parkride.contratos.Produtores;
import pt.uminho.megsi.parkride.contratos.Topicos;

import java.io.IOException;
import java.net.http.HttpResponse;
import java.util.Map;

/**
 * Conector Bilhética {O3.3.i}: consome «pedidos-bilhetica», chama o Sistema de Compra de
 * Bilhetes com tempo máximo e retentativas, e publica em «respostas-bilhetica». As retentativas
 * de pagamento reutilizam a chave de idempotência idPedido (RNF08, DA2).
 */
@Component
public class ConectorBilhetica extends RouteBuilder {
    private static final Logger log = LoggerFactory.getLogger(ConectorBilhetica.class);
    private final Parametros p;

    public ConectorBilhetica(Parametros p) {
        this.p = p;
    }

    @Override
    public void configure() {
        from("kafka:" + Topicos.PEDIDOS_BILHETICA + "?groupId=conector-bilhetica&autoOffsetReset=earliest").routeId("conector-bilhetica")
                .process(e -> {
                    Envelope pedido = Envelope.ler(e.getMessage().getBody(String.class));
                    e.getMessage().setBody(tratar(pedido).json());
                })
                .to("kafka:" + Topicos.RESPOSTAS_BILHETICA);
    }

    Envelope tratar(Envelope pedido) {
        String id = pedido.idPedido();
        JsonNode d = pedido.dados();
        try {
            return switch (pedido.tipo()) {
                case "pedirCodigoPromocional" -> {
                    JsonNode r = chamar("/codigos", Map.of("idPedido", id), id + "-codigo");
                    yield Envelope.de("codigoPromocional", id, Produtores.O3_3_I, r);
                }
                case "pedirPreco" -> Envelope.de("preco", id, Produtores.O3_3_I, chamar("/precos", d, id + "-preco"));
                case "processarPagamento" -> pagamento(pedido);
                case "emitirTitulos" -> Envelope.de("titulosEmitidos", id, Produtores.O3_3_I, chamar("/emissoes", d, id + "-emissao"));
                case "anularCompra" -> Envelope.de("anulacaoConfirmada", id, Produtores.O3_3_I, chamar("/anulacoes", d, id + "-anulacao"));
                default -> throw new IllegalArgumentException("tipo desconhecido: " + pedido.tipo());
            };
        } catch (Exception ex) {
            log.warn("Bilhética {} {}: {}", id, pedido.tipo(), ex.getMessage());
            return Envelope.de("falhaBilhetica", id, Produtores.O3_3_I,
                    Map.of("operacao", pedido.tipo(), "motivo", "O Sistema de Compra de Bilhetes não respondeu"));
        }
    }

    private Envelope pagamento(Envelope pedido) throws IOException {
        String chave = pedido.texto("chaveIdempotencia");
        HttpResponse<String> r = comRetentativas("/pagamentos", pedido.dados(), chave);
        JsonNode corpo = Json.arvore(r.body());
        if (r.statusCode() == 200)
            return Envelope.de("pagamentoAceite", pedido.idPedido(), Produtores.O3_3_I, corpo);
        return Envelope.de("pagamentoRecusado", pedido.idPedido(), Produtores.O3_3_I,
                Map.of("motivo", corpo.path("motivo").asText("Pagamento recusado")));
    }

    private JsonNode chamar(String caminho, Object corpo, String chave) throws IOException {
        HttpResponse<String> r = comRetentativas(caminho, corpo, chave);
        if (r.statusCode() != 200) throw new IOException("HTTP " + r.statusCode());
        return Json.arvore(r.body());
    }

    /** Retentativas com a mesma chave de idempotência; 4xx não se repete. */
    private HttpResponse<String> comRetentativas(String caminho, Object corpo, String chave) throws IOException {
        String json = corpo instanceof JsonNode n ? n.toString() : Json.escrever(corpo);
        IOException ultima = null;
        for (int t = 1; t <= p.tentativasBilhetica(); t++) {
            try {
                HttpResponse<String> r = Http.post(p.bilheticaUrl() + "/bilhetica" + caminho, json,
                        Map.of("Idempotency-Key", chave), p.tempoMaximoBilheticaMs());
                if (r.statusCode() < 500) return r;
                ultima = new IOException("HTTP " + r.statusCode());
            } catch (IOException ex) {
                ultima = ex;
            }
            log.info("Bilhética {}: tentativa {} falhou ({}); repete com Idempotency-Key={}", caminho, t, ultima.getMessage(), chave);
            try {
                Thread.sleep(400L * t);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        throw ultima == null ? new IOException("sem resposta") : ultima;
    }
}

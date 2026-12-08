package pt.uminho.megsi.parkride.compra;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import pt.uminho.megsi.parkride.contratos.Coordenadas;
import pt.uminho.megsi.parkride.contratos.Envelope;
import pt.uminho.megsi.parkride.contratos.Topicos;
import pt.uminho.megsi.parkride.contratos.tabelas.Parque;
import pt.uminho.megsi.parkride.contratos.util.Geo;
import pt.uminho.megsi.parkride.contratos.util.TabelaLocal;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static pt.uminho.megsi.parkride.contratos.Produtores.*;

/**
 * Cenário C3 – compra de títulos no parque. Cada controlo reage a mensagens e publica a
 * seguinte; nenhum fica bloqueado à espera de outro nem do operador (DA1). As chamadas ao
 * Sistema de Compra de Bilhetes ficam no conector {O3.3.i} (DA4).
 */
@Component
public class SagaCompra {
    private static final Logger log = LoggerFactory.getLogger(SagaCompra.class);

    private final CompraRepositorio repo;
    private final Publicador pub;
    private final TabelaLocal<Parque> ocupacao;
    private final int raioDM;

    public SagaCompra(CompraRepositorio repo, Publicador pub, TabelaLocal<Parque> ocupacao,
                      @Value("${parkride.parametros.raio-d-m:150}") int raioDM) {
        this.repo = repo;
        this.pub = pub;
        this.ocupacao = ocupacao;
        this.raioDM = raioDM;
    }

    // ───────────────────────── «comandos-compra» ─────────────────────────

    @KafkaListener(topics = Topicos.COMANDOS_COMPRA, groupId = "servico-compra")
    public void comando(String json) {
        Envelope c = Envelope.ler(json);
        log.info("comandos-compra {} {}", c.tipo(), c.idPedido());
        switch (c.tipo()) {
            case "comprarTitulos" -> comprarTitulos(c.idPedido());
            case "confirmarPresenca" -> pub.enviar(Topicos.COMANDOS_PEDIDO, "obterLocalizacao", c.idPedido(), O4_1_C,
                    Map.of("motivo", "confirmacaoPresenca"));
            case "lerQR" -> lerQr(c.idPedido(), c.texto("codigo"));
            case "obterCodigo" -> obterCodigo(c.idPedido());
            case "confirmarPagamento" -> confirmarPagamento(c);
            case "cancelarCompra" -> {
                repo.estado(c.idPedido(), Estados.CANCELADA);
                pub.notificar("compraCancelada", c.idPedido(), O3_1_C, Map.of("motivo", "O Viajante desistiu da compra."));
            }
            default -> log.warn("comando desconhecido {}", c.tipo());
        }
    }

    /** {O3.1.c} – inicia a compra; a presença no parque é obrigatória (RN07). */
    private void comprarTitulos(String id) {
        Optional<Map<String, Object>> p = repo.pedido(id);
        if (p.isEmpty() || !"Aceite".equals(p.get().get("estado"))) {
            pub.notificar("compraRecusada", id, O3_1_C, Map.of("motivo", "Só é possível comprar títulos de um pedido Aceite."));
            return;
        }
        if (repo.estado(id).filter(Estados.CONCLUIDA::equals).isPresent()) {
            pub.notificar("compraRecusada", id, O3_1_C, Map.of("motivo", "Os títulos deste pedido já foram comprados."));
            return;
        }
        Map<String, Object> r = p.get();
        String idParque = (String) r.get("id_parque");
        repo.iniciar(id, (Integer) r.get("ocupantes"), idParque, (String) r.get("carreira"), (String) r.get("paragem_embarque"));
        pub.enviar(Topicos.COMANDOS_COMPRA, "confirmarPresenca", id, O3_1_C, mapa("idParque", idParque));
    }

    /** {O4.2.c} – leitura do QR code da paragem (UC4.2, extensão do UC4.1). */
    private void lerQr(String id, String codigo) {
        Optional<Map<String, Object>> compra = repo.compra(id);
        if (compra.isEmpty()) return;
        String idParque = (String) compra.get().get("id_parque");
        Optional<Map<String, Object>> pg = codigo == null ? Optional.empty() : repo.paragemPorQr(codigo.trim());
        if (pg.isPresent() && idParque.equals(pg.get().get("id_parque"))) {
            pub.enviar(Topicos.EVENTOS_COMPRA, "presencaConfirmada", id, O4_2_C,
                    Map.of("idParque", idParque, "metodo", "QR", "idParagem", pg.get().get("id_paragem")));
        } else {
            repo.estado(id, Estados.SEM_PRESENCA);
            pub.notificar("presencaNaoConfirmada", id, O4_2_C, Map.of("motivo", pg.isPresent()
                    ? "O QR code pertence a outra paragem. Os títulos só podem ser comprados no parque escolhido (RN07)."
                    : "QR code inválido. Os títulos só podem ser comprados no parque escolhido (RN07)."));
        }
    }

    /** {O3.4.c} – código promocional de utilização única, só depois da presença (RN07, RN08). */
    private void obterCodigo(String id) {
        Optional<Map<String, Object>> compra = repo.compra(id);
        String codigo = compra.map(r -> (String) r.get("codigo")).orElse(null);
        if (codigo != null) { // FA: o pedido já tem código → reutiliza
            pub.enviar(Topicos.EVENTOS_COMPRA, "codigoAssociado", id, O3_4_C,
                    mapa("codigo", codigo, "descontoPercent", compra.get().get("desconto_percent")));
            return;
        }
        pub.enviar(Topicos.PEDIDOS_BILHETICA, "pedirCodigoPromocional", id, O3_4_C,
                Map.of("idParque", compra.map(r -> r.get("id_parque")).orElse("")));
    }

    /** {O3.2.c} – pagamento com chave de idempotência idPedido (RNF08, DA2). */
    private void confirmarPagamento(Envelope c) {
        String id = c.idPedido();
        Optional<Map<String, Object>> compra = repo.compra(id);
        if (compra.isEmpty() || !Estados.RESUMO_APRESENTADO.equals(compra.get().get("estado"))) {
            pub.notificar("compraRecusada", id, O3_2_C, Map.of("motivo", "Não há resumo de compra por confirmar."));
            return;
        }
        Map<String, Object> r = compra.get();
        repo.estado(id, Estados.PAGAMENTO_EM_CURSO);
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("chaveIdempotencia", id);
        d.put("nTitulos", r.get("n_titulos"));
        d.put("codigo", r.get("codigo"));
        d.put("valor", r.get("preco_total"));
        d.put("moeda", "EUR");
        d.put("meioPagamento", Optional.ofNullable(c.texto("meioPagamento")).orElse("MBWAY"));
        pub.enviar(Topicos.PEDIDOS_BILHETICA, "processarPagamento", id, O3_2_C, d);
    }

    // ───────────────────────── «eventos-compra» ─────────────────────────

    @KafkaListener(topics = Topicos.EVENTOS_COMPRA, groupId = "servico-compra")
    public void evento(String json) {
        Envelope e = Envelope.ler(json);
        String id = e.idPedido();
        switch (e.tipo()) {
            case "localizacao" -> localizacao(e);
            case "presencaConfirmada" -> {
                repo.presenca(id, e.texto("metodo"));
                pub.notificar("presencaConfirmada", id, O3_1_C, e.dados());
                pub.enviar(Topicos.COMANDOS_COMPRA, "obterCodigo", id, O3_1_C, mapa("idParque", e.texto("idParque")));
            }
            case "codigoAssociado" -> {
                Integer desc = e.dados().hasNonNull("descontoPercent") ? e.dados().get("descontoPercent").asInt() : 0;
                repo.codigo(id, e.texto("codigo"), desc);
                repo.compra(id).ifPresent(r -> pub.enviar(Topicos.PEDIDOS_BILHETICA, "pedirPreco", id, O3_1_C,
                        mapa("nTitulos", r.get("n_titulos"), "codigo", e.texto("codigo"), "carreira", r.get("carreira"))));
            }
            case "pagamentoConfirmado" -> repo.compra(id).ifPresent(r ->
                    pub.enviar(Topicos.PEDIDOS_BILHETICA, "emitirTitulos", id, O3_3_C,
                            mapa("idTransacao", e.texto("idTransacao"), "nTitulos", r.get("n_titulos"), "carreira", r.get("carreira"))));
            case "titulosEmitidos" -> repo.compra(id).ifPresent(r -> pub.notificar("titulosEmitidos", id, O3_2_C,
                    mapa("titulos", repo.titulos(id), "carreira", r.get("carreira"), "paragemEmbarque", r.get("paragem_embarque"))));
            case "compraAnulada" -> pub.notificar("compraAnulada", id, O3_2_C, mapa(
                    "mensagem", "Não foi possível emitir todos os títulos. A compra foi anulada e o reembolso está em curso.",
                    "reembolso", e.dados().get("reembolso"), "moeda", "EUR"));
            default -> { }
        }
    }

    /** {O4.1.c} – compara a posição com o parque do pedido e o raio D (RN07). */
    private void localizacao(Envelope e) {
        String id = e.idPedido();
        Optional<Map<String, Object>> compra = repo.compra(id);
        if (compra.isEmpty() || !Estados.A_CONFIRMAR_PRESENCA.equals(compra.get().get("estado"))) return;
        String idParque = (String) compra.get().get("id_parque");
        if (!e.dados().path("disponivel").asBoolean(false)) {
            pub.notificar("pedirLeituraQR", id, O4_1_C, Map.of("motivo", "Localização indisponível ou sem consentimento."));
            return;
        }
        JsonNode pos = e.dados().path("posicao");
        Optional<Parque> parque = ocupacao.obter(idParque);
        if (parque.isEmpty()) {
            pub.notificar("pedirLeituraQR", id, O4_1_C, Map.of("motivo", "Posição do parque desconhecida."));
            return;
        }
        long dist = Math.round(Geo.distanciaM(new Coordenadas(pos.path("lat").asDouble(), pos.path("lon").asDouble()),
                parque.get().posicao));
        if (dist <= raioDM) {
            pub.enviar(Topicos.EVENTOS_COMPRA, "presencaConfirmada", id, O4_1_C,
                    mapa("idParque", idParque, "distanciaM", dist, "raioDM", raioDM, "metodo", "GPS"));
        } else {
            pub.notificar("pedirLeituraQR", id, O4_1_C, mapa("motivo",
                    "Está a " + dist + " m do parque (raio de " + raioDM + " m). Leia o QR code da paragem.", "distanciaM", dist));
        }
    }

    // ───────────────────────── «respostas-bilhetica» ─────────────────────────

    @KafkaListener(topics = Topicos.RESPOSTAS_BILHETICA, groupId = "servico-compra")
    public void resposta(String json) {
        Envelope e = Envelope.ler(json);
        String id = e.idPedido();
        JsonNode d = e.dados();
        log.info("respostas-bilhetica {} {}", e.tipo(), id);
        switch (e.tipo()) {
            case "codigoPromocional" -> pub.enviar(Topicos.EVENTOS_COMPRA, "codigoAssociado", id, O3_4_C,
                    mapa("codigo", d.path("codigo").asText(), "descontoPercent", d.path("descontoPercent").asInt()));
            case "preco" -> repo.compra(id).ifPresent(r -> {
                BigDecimal total = d.path("precoTotal").decimalValue(), desconto = d.path("desconto").decimalValue();
                repo.preco(id, total, desconto);
                pub.notificar("resumoCompra", id, O3_1_C, mapa("nTitulos", r.get("n_titulos"), "carreira", r.get("carreira"),
                        "idParque", r.get("id_parque"), "codigo", r.get("codigo"), "descontoPercent", r.get("desconto_percent"),
                        "precoUnitario", d.path("precoUnitario").decimalValue(), "desconto", desconto,
                        "precoTotal", total, "moeda", "EUR"));
            });
            case "pagamentoAceite" -> {
                repo.transacao(id, d.path("idTransacao").asText());
                repo.compra(id).ifPresent(r -> pub.enviar(Topicos.EVENTOS_COMPRA, "pagamentoConfirmado", id, O3_2_C,
                        mapa("idTransacao", d.path("idTransacao").asText(), "nTitulos", r.get("n_titulos"))));
            }
            case "pagamentoRecusado" -> pagamentoRecusado(id, d.path("motivo").asText());
            case "titulosEmitidos" -> emissao(id, d);
            case "anulacaoConfirmada" -> log.info("Compra {} anulada no operador; reembolso {}", id, d.path("reembolso"));
            case "falhaBilhetica" -> falha(id, d.path("operacao").asText());
            default -> { }
        }
    }

    private void pagamentoRecusado(String id, String motivo) {
        if ("CODIGO_JA_UTILIZADO".equals(motivo)) { // RN08: recalcula o preço sem desconto
            repo.codigo(id, null, 0);
            pub.notificar("avisoCompra", id, O3_2_C, Map.of("mensagem", "O código promocional já foi utilizado. Preço recalculado sem desconto."));
            repo.compra(id).ifPresent(r -> pub.enviar(Topicos.PEDIDOS_BILHETICA, "pedirPreco", id, O3_2_C,
                    mapa("nTitulos", r.get("n_titulos"), "carreira", r.get("carreira"))));
            return;
        }
        repo.estado(id, Estados.RESUMO_APRESENTADO);
        pub.notificar("pagamentoRecusado", id, O3_2_C, Map.of("motivo", motivo));
    }

    /** {O3.3.c} – emissão tudo-ou-nada: se k < n, anula e reembolsa (RNF07). */
    private void emissao(String id, JsonNode d) {
        Optional<Map<String, Object>> compra = repo.compra(id);
        if (compra.isEmpty()) return;
        int n = (Integer) compra.get().get("n_titulos");
        int k = d.path("emitidos").asInt(0);
        List<String> ids = new ArrayList<>();
        d.path("titulos").forEach(t -> ids.add(t.path("idTitulo").asText()));
        if (k == n) {
            d.path("titulos").forEach(t -> repo.guardarTitulo(id, t.path("idTitulo").asText(), t.path("qrCode").asText()));
            repo.estado(id, Estados.CONCLUIDA);
            pub.enviar(Topicos.EVENTOS_COMPRA, "titulosEmitidos", id, O3_3_C, Map.of("estado", "Concluído", "idsTitulos", ids));
        } else {
            anular(id, compra.get(), ids, "EMISSAO_PARCIAL");
        }
    }

    private void anular(String id, Map<String, Object> compra, List<String> ids, String motivo) {
        Object reembolso = compra.get("preco_total");
        log.warn("Compra {}: {} – anular {} e reembolsar {}", id, motivo, ids, reembolso);
        pub.enviar(Topicos.PEDIDOS_BILHETICA, "anularCompra", id, O3_3_C, mapa("idTransacao", compra.get("id_transacao"),
                "titulosAAnular", ids, "reembolso", reembolso, "moeda", "EUR", "motivo", motivo));
        repo.estado(id, Estados.ANULADA);
        pub.enviar(Topicos.EVENTOS_COMPRA, "compraAnulada", id, O3_3_C,
                mapa("estado", "Compra anulada", "motivo", motivo, "reembolso", reembolso, "moeda", "EUR"));
    }

    private void falha(String id, String operacao) {
        switch (operacao) {
            case "pedirCodigoPromocional" -> { // UC3.4 FA: a compra continua sem desconto
                pub.notificar("avisoCompra", id, O3_4_C, Map.of("mensagem", "Código promocional indisponível: a compra continua sem desconto."));
                pub.enviar(Topicos.EVENTOS_COMPRA, "codigoAssociado", id, O3_4_C, mapa("codigo", null, "descontoPercent", 0));
            }
            case "emitirTitulos" -> repo.compra(id).ifPresent(r -> anular(id, r, List.of(), "EMISSAO_SEM_RESPOSTA"));
            default -> {
                repo.estado(id, Estados.FALHADA);
                pub.notificar("compraFalhou", id, O3_1_C, Map.of("motivo", "processarPagamento".equals(operacao)
                        ? "O operador não respondeu ao pagamento. Nenhuma cobrança foi duplicada (RNF08); tente mais tarde."
                        : "O preço não está disponível. Tente mais tarde."));
            }
        }
    }

    private static Map<String, Object> mapa(Object... kv) {
        Map<String, Object> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return m;
    }
}

package pt.uminho.megsi.parkride.simuladores;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Simulador do Sistema de Compra de Bilhetes dos operadores: define preços, gera códigos
 * promocionais de utilização única (RN08), cobra com chave de idempotência (RNF08) e emite
 * títulos com QR code assinado (RNF09).
 */
@RestController
@RequestMapping("/bilhetica")
public class BilheticaSimulador {
    private static final BigDecimal PRECO_UNITARIO = new BigDecimal("2.00");
    private static final int DESCONTO_PERCENT = 20;

    private final Falhas falhas;
    private final Map<String, String> codigoPorPedido = new ConcurrentHashMap<>();
    private final Map<String, String> codigoUsadoPor = new ConcurrentHashMap<>();
    private final Map<String, Map<String, Object>> pagamentos = new ConcurrentHashMap<>();
    private final Map<String, AtomicInteger> cobrancas = new ConcurrentHashMap<>();
    private final Map<String, Integer> tentativasPerdidas = new ConcurrentHashMap<>();
    private final AtomicInteger seqTitulo = new AtomicInteger(55100);
    /** Distingue os arranques do simulador: a numeração recomeça, mas os títulos já emitidos ficam na BD. */
    private final String arranque = Long.toString(System.currentTimeMillis() / 1000, 36).toUpperCase();
    private final AtomicInteger seqTransacao = new AtomicInteger(88200);

    public BilheticaSimulador(Falhas falhas) {
        this.falhas = falhas;
    }

    public Map<String, Integer> cobrancasPorChave() {
        Map<String, Integer> m = new LinkedHashMap<>();
        cobrancas.forEach((k, v) -> m.put(k, v.get()));
        return m;
    }

    private void talvezFalhar() {
        falhas.latencia();
        if (falhas.ativa("bilheticaIndisponivel")) {
            Falhas.dormir(6_000);
            throw new IllegalStateException("Bilhética indisponível (simulado)");
        }
    }

    @PostMapping("/codigos")
    public Map<String, Object> codigo(@RequestBody JsonNode body) {
        talvezFalhar();
        String idPedido = body.path("idPedido").asText();
        String codigo = codigoPorPedido.computeIfAbsent(idPedido,
                k -> "PPR-" + Integer.toString(Math.abs(k.hashCode()) % 46656 + 10000, 36).toUpperCase());
        return Map.of("codigo", codigo, "descontoPercent", DESCONTO_PERCENT,
                "validoAte", Instant.now().truncatedTo(ChronoUnit.DAYS).plus(1, ChronoUnit.DAYS).minusSeconds(1).toString());
    }

    @PostMapping("/precos")
    public Map<String, Object> preco(@RequestBody JsonNode body) {
        talvezFalhar();
        int n = body.path("nTitulos").asInt(1);
        String codigo = body.path("codigo").asText(null);
        BigDecimal bruto = PRECO_UNITARIO.multiply(BigDecimal.valueOf(n));
        boolean codigoValido = codigo != null && codigoPorPedido.containsValue(codigo) && !codigoUsadoPor.containsKey(codigo);
        BigDecimal desconto = codigoValido
                ? bruto.multiply(BigDecimal.valueOf(DESCONTO_PERCENT)).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2);
        return Map.of("precoUnitario", PRECO_UNITARIO, "nTitulos", n, "desconto", desconto,
                "precoTotal", bruto.subtract(desconto), "moeda", "EUR");
    }

    @PostMapping("/pagamentos")
    public ResponseEntity<Map<String, Object>> pagamento(@RequestHeader("Idempotency-Key") String chave,
                                                         @RequestBody JsonNode body) {
        talvezFalhar();
        Map<String, Object> anterior = pagamentos.get(chave);
        if (anterior != null) return ResponseEntity.ok(anterior); // retentativa: devolve o resultado, não cobra
        if (falhas.ativa("recusarPagamento"))
            return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED).body(Map.of("estado", "recusado", "motivo", "Pagamento recusado pela entidade emissora"));
        String codigo = body.path("codigo").asText(null);
        if (codigo != null && !codigo.isBlank() && codigoUsadoPor.containsKey(codigo) && !chave.equals(codigoUsadoPor.get(codigo)))
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("estado", "recusado", "motivo", "CODIGO_JA_UTILIZADO"));
        if (codigo != null && !codigo.isBlank()) codigoUsadoPor.put(codigo, chave);
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("estado", "aceite");
        r.put("idTransacao", "TRX-" + arranque + "-" + seqTransacao.incrementAndGet());
        r.put("valor", body.path("valor").decimalValue());
        r.put("moeda", "EUR");
        pagamentos.put(chave, r);
        cobrancas.computeIfAbsent(chave, k -> new AtomicInteger()).incrementAndGet();
        if (falhas.ativa("respostaPagamentoPerdida") && tentativasPerdidas.merge(chave, 1, Integer::sum) == 1)
            return ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT).build(); // cobrou, mas a resposta perdeu-se
        return ResponseEntity.ok(r);
    }

    @PostMapping("/emissoes")
    public Map<String, Object> emissao(@RequestBody JsonNode body) {
        talvezFalhar();
        int n = body.path("nTitulos").asInt(1);
        int k = falhas.ativa("emissaoParcial") ? Math.max(0, n - 1) : n;
        List<Map<String, Object>> titulos = new ArrayList<>();
        for (int i = 0; i < k; i++) {
            String id = "TT-" + arranque + "-" + seqTitulo.incrementAndGet();
            titulos.add(Map.of("idTitulo", id, "qrCode", "PPR1:" + id + ":" + body.path("carreira").asText("") + ":sig=" + assinar(id)));
        }
        return Map.of("pedidos", n, "emitidos", k, "titulos", titulos);
    }

    @PostMapping("/anulacoes")
    public Map<String, Object> anulacao(@RequestBody JsonNode body) {
        talvezFalhar();
        return Map.of("estado", "anulada", "idTransacao", body.path("idTransacao").asText(),
                "reembolso", body.path("reembolso").decimalValue());
    }

    private static String assinar(String id) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec("operador-demo".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(id.getBytes(StandardCharsets.UTF_8))).substring(0, 16);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}

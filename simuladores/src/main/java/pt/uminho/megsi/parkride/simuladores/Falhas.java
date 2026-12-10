package pt.uminho.megsi.parkride.simuladores;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Interruptores de falha usados para demonstrar os cenários C2 e C3, e a latência simulada:
 * cada pedido aos sistemas externos espera um tempo aleatório entre latenciaMinMs e latenciaMaxMs,
 * como um servidor real a responder pela rede.
 */
@Component
public class Falhas {
    public static final Map<String, String> DESCRICOES = new TreeMap<>(Map.of(
            "mapIndisponivel", "C2 – O MAP deixa de responder (o conector esgota o tempo máximo)",
            "parquesProximosCheios", "F7 – Todos os parques no raio normal ficam sem vagas",
            "googleIndisponivel", "DA4 – A API Google Maps não responde (F2: «tente mais tarde»; F5: estimativa pela distância)",
            "bilheticaIndisponivel", "O Sistema de Compra de Bilhetes não responde",
            "emissaoParcial", "C3 – O operador emite menos um título do que os pedidos (k < n)",
            "recusarPagamento", "O operador recusa o pagamento",
            "respostaPagamentoPerdida", "RNF08 – A 1.ª resposta de pagamento perde-se depois de cobrar; a retentativa não cobra outra vez"));

    private final Map<String, Boolean> estado = new ConcurrentHashMap<>();
    private volatile int latenciaMinMs;
    private volatile int latenciaMaxMs;

    public Falhas(@Value("${parkride.simuladores.latencia-min-ms:1000}") int minMs,
                  @Value("${parkride.simuladores.latencia-max-ms:2000}") int maxMs) {
        definirLatencia(minMs, maxMs);
    }

    /** Espera o tempo de resposta simulado do servidor externo. */
    public void latencia() {
        if (latenciaMaxMs <= 0) return;
        dormir(ThreadLocalRandom.current().nextInt(latenciaMinMs, latenciaMaxMs + 1));
    }

    public void definirLatencia(int minMs, int maxMs) {
        if (minMs < 0 || maxMs < minMs || maxMs > 10_000)
            throw new IllegalArgumentException("Latência inválida: use 0 ≤ mínimo ≤ máximo ≤ 10000 ms");
        this.latenciaMinMs = minMs;
        this.latenciaMaxMs = maxMs;
    }

    public Map<String, Integer> latenciaAtual() {
        return Map.of("minMs", latenciaMinMs, "maxMs", latenciaMaxMs);
    }

    public boolean ativa(String chave) {
        return estado.getOrDefault(chave, false);
    }

    public void definir(String chave, boolean ativa) {
        if (!DESCRICOES.containsKey(chave)) throw new IllegalArgumentException("Falha desconhecida: " + chave);
        estado.put(chave, ativa);
    }

    public Map<String, Boolean> todas() {
        Map<String, Boolean> m = new TreeMap<>();
        DESCRICOES.keySet().forEach(k -> m.put(k, ativa(k)));
        return m;
    }

    static void dormir(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

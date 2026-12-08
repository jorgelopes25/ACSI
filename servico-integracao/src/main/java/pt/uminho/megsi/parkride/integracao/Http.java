package pt.uminho.megsi.parkride.integracao;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

/** Pedido HTTP com tempo máximo (DA4). */
final class Http {
    private static final HttpClient CLIENTE = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();

    private Http() {}

    static HttpResponse<String> get(String url, long tempoMaximoMs) throws IOException {
        return enviar(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMillis(tempoMaximoMs)).GET().build());
    }

    static HttpResponse<String> post(String url, String json, Map<String, String> cabecalhos, long tempoMaximoMs) throws IOException {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMillis(tempoMaximoMs))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(json));
        cabecalhos.forEach(b::header);
        return enviar(b.build());
    }

    private static HttpResponse<String> enviar(HttpRequest r) throws IOException {
        try {
            return CLIENTE.send(r, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrompido", e);
        }
    }
}

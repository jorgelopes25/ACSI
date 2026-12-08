package pt.uminho.megsi.parkride.googlemaps;

import com.fasterxml.jackson.databind.JsonNode;
import pt.uminho.megsi.parkride.contratos.Coordenadas;
import pt.uminho.megsi.parkride.contratos.Json;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Biblioteca cliente do Conector Google Maps ({O2.3.i}). É usada pelo F5 no Servidor de
 * Integração e, por limitação assumida (DA4, DA11), pelo F2 no Servidor de Pedidos.
 * Todas as chamadas têm tempo máximo; quem chama decide a alternativa.
 */
public class GoogleMapsCliente {

    public enum Modo { driving, walking }

    public record Geocodificacao(String estado, Coordenadas coordenadas, String moradaFormatada,
                                 List<String> sugestoes) {
        public boolean ok() { return "OK".equals(estado); }
    }

    private final String baseUrl;
    private final Duration tempoMaximo;
    private final HttpClient http;

    public GoogleMapsCliente(String baseUrl, Duration tempoMaximo) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.tempoMaximo = tempoMaximo;
        this.http = HttpClient.newBuilder().connectTimeout(tempoMaximo).build();
    }

    /** @throws IOException se a API não responder dentro do tempo máximo ou falhar. */
    public Geocodificacao geocodificar(String morada) throws IOException {
        JsonNode r = get("/maps/geocode?address=" + URLEncoder.encode(morada, StandardCharsets.UTF_8));
        String estado = r.path("status").asText();
        List<String> sugestoes = new ArrayList<>();
        r.path("results").forEach(n -> sugestoes.add(n.path("formatted_address").asText()));
        if ("OK".equals(estado)) {
            JsonNode res = r.path("results").get(0);
            Coordenadas c = new Coordenadas(res.path("location").path("lat").asDouble(),
                    res.path("location").path("lng").asDouble());
            return new Geocodificacao("OK", c, res.path("formatted_address").asText(), List.of());
        }
        r.path("suggestions").forEach(n -> sugestoes.add(n.asText()));
        return new Geocodificacao(estado, null, null, sugestoes);
    }

    /** Matriz de tempos em minutos [origem][destino]. */
    public int[][] matrizTempos(List<Coordenadas> origens, List<Coordenadas> destinos, Modo modo) throws IOException {
        String o = origens.stream().map(GoogleMapsCliente::fmt).collect(Collectors.joining("|"));
        String d = destinos.stream().map(GoogleMapsCliente::fmt).collect(Collectors.joining("|"));
        JsonNode r = get("/maps/distancematrix?mode=" + modo + "&origins=" + URLEncoder.encode(o, StandardCharsets.UTF_8)
                + "&destinations=" + URLEncoder.encode(d, StandardCharsets.UTF_8));
        if (!"OK".equals(r.path("status").asText())) throw new IOException("distancematrix: " + r.path("status").asText());
        int[][] m = new int[origens.size()][destinos.size()];
        for (int i = 0; i < origens.size(); i++)
            for (int j = 0; j < destinos.size(); j++)
                m[i][j] = (int) Math.max(1, Math.round(r.path("rows").get(i).path("elements").get(j)
                        .path("duration").path("value").asDouble() / 60.0));
        return m;
    }

    private JsonNode get(String caminho) throws IOException {
        HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl + caminho)).timeout(tempoMaximo).GET().build();
        try {
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 300) throw new IOException("Google Maps HTTP " + resp.statusCode());
            return Json.arvore(resp.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrompido", e);
        }
    }

    private static String fmt(Coordenadas c) {
        return c.lat() + "," + c.lon();
    }
}

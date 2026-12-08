package pt.uminho.megsi.parkride.integracao;

import com.fasterxml.jackson.databind.JsonNode;
import org.apache.camel.LoggingLevel;
import org.apache.camel.builder.RouteBuilder;
import org.apache.camel.component.kafka.KafkaConstants;
import org.springframework.stereotype.Component;
import pt.uminho.megsi.parkride.contratos.Coordenadas;
import pt.uminho.megsi.parkride.contratos.Json;
import pt.uminho.megsi.parkride.contratos.Topicos;
import pt.uminho.megsi.parkride.contratos.tabelas.Carreira;
import pt.uminho.megsi.parkride.contratos.tabelas.Paragem;
import pt.uminho.megsi.parkride.contratos.tabelas.Parque;
import pt.uminho.megsi.parkride.contratos.tabelas.Partida;

import java.io.IOException;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Conector MAP {O2.1.i}: lê o MAP por pull a cada 60 s ou menos, com tempo máximo, e publica
 * as leituras nas tabelas compactadas «ocupacao» e «horarios» (DA3). Se o MAP falhar, a falha
 * fica contida aqui: não publica nada e volta a tentar no ciclo seguinte (relançarLigação, C2).
 */
@Component
public class ConectorMap extends RouteBuilder {
    public record Registo(String topico, String chave, String json) {}

    private final Parametros p;

    public ConectorMap(Parametros p) {
        this.p = p;
    }

    @Override
    public void configure() {
        onException(Exception.class).handled(true)
                .log(LoggingLevel.WARN, "Conector MAP: ${exception.message}. Nada publicado; relançarLigação() no próximo ciclo (C2).");

        from("timer:leitura-map?delay=2000&period=" + p.periodoMapMs()).routeId("conector-map")
                .process(e -> e.getMessage().setBody(ler()))
                .log("Conector MAP: ${body.size()} registos publicados em «ocupacao» e «horarios»")
                .split(body())
                    .setHeader(KafkaConstants.KEY, simple("${body.chave}"))
                    .setHeader("topico", simple("${body.topico}"))
                    .setBody(simple("${body.json}"))
                    .toD("kafka:${header.topico}")
                .end();
    }

    List<Registo> ler() throws IOException {
        List<Registo> out = new ArrayList<>();
        JsonNode parques = obter("/map/api/parques");
        JsonNode horarios = obter("/map/api/horarios");
        for (JsonNode n : parques) {
            Parque pq = new Parque();
            pq.idParque = n.path("parkingSiteId").asText();
            pq.nome = n.path("name").asText();
            pq.municipio = n.path("municipality").asText();
            pq.posicao = new Coordenadas(n.path("latitude").asDouble(), n.path("longitude").asDouble());
            pq.capacidade = n.path("totalCapacity").asInt();
            pq.vagasLivres = n.path("availableSpaces").asInt();
            pq.paragemAssociada = n.path("associatedStopId").asText();
            pq.horaLeitura = Instant.parse(n.path("measurementTime").asText());
            out.add(new Registo(Topicos.OCUPACAO, pq.idParque, Json.escrever(pq)));
        }
        for (JsonNode n : horarios) {
            Carreira c = new Carreira();
            c.carreira = n.path("routeId").asText();
            c.nome = n.path("routeName").asText();
            c.operador = n.path("agency").asText();
            c.horaLeitura = Instant.parse(n.path("measurementTime").asText());
            for (JsonNode s : n.path("stops")) {
                Paragem pg = new Paragem();
                pg.id = s.path("stopId").asText();
                pg.nome = s.path("name").asText();
                pg.posicao = new Coordenadas(s.path("lat").asDouble(), s.path("lon").asDouble());
                pg.offsetMin = s.path("offsetMin").asInt();
                c.paragens.add(pg);
            }
            for (JsonNode d : n.path("departures")) {
                Partida pt = new Partida();
                pt.prevista = Instant.parse(d.path("scheduled").asText());
                if (d.hasNonNull("realtime")) pt.tempoReal = Instant.parse(d.path("realtime").asText());
                c.partidas.add(pt);
            }
            out.add(new Registo(Topicos.HORARIOS, c.carreira, Json.escrever(c)));
        }
        return out;
    }

    private JsonNode obter(String caminho) throws IOException {
        HttpResponse<String> r = Http.get(p.mapUrl() + caminho, p.tempoMaximoMapMs());
        if (r.statusCode() != 200) throw new IOException("MAP respondeu HTTP " + r.statusCode());
        return Json.arvore(r.body());
    }
}

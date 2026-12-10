package pt.uminho.megsi.parkride.simuladores;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simulador do Minho Access Point: ocupação dos parques (DATEX II simplificado) e horários
 * das carreiras (GTFS + GTFS-Realtime simplificados). Formato JSON próprio do simulador.
 */
@RestController
@RequestMapping("/map/api")
public class MapSimulador {
    private final Falhas falhas;
    private final Random random = new Random();
    private final Map<String, Integer> vagas = new ConcurrentHashMap<>();

    public MapSimulador(Falhas falhas) {
        this.falhas = falhas;
        Dados.PARQUES.forEach(p -> vagas.put(p.id(), p.capacidade() / 3));
    }

    private void talvezFalhar() {
        falhas.latencia();
        if (falhas.ativa("mapIndisponivel")) {
            Falhas.dormir(10_000);
            throw new IllegalStateException("MAP indisponível (simulado)");
        }
    }

    @GetMapping("/parques")
    public ResponseEntity<List<Map<String, Object>>> parques() {
        talvezFalhar();
        Instant agora = Instant.now();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Dados.ParqueSim p : Dados.PARQUES) {
            int v = vagas.merge(p.id(), random.nextInt(11) - 5, Integer::sum);
            v = Math.max(0, Math.min(p.capacidade(), v));
            vagas.put(p.id(), v);
            if (falhas.ativa("parquesProximosCheios") && p.proximo()) v = 0;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("parkingSiteId", p.id());
            m.put("name", p.nome());
            m.put("municipality", p.municipio());
            m.put("latitude", p.posicao().lat());
            m.put("longitude", p.posicao().lon());
            m.put("totalCapacity", p.capacidade());
            m.put("availableSpaces", v);
            m.put("associatedStopId", p.paragem());
            m.put("measurementTime", agora.toString());
            out.add(m);
        }
        return ResponseEntity.ok(out);
    }

    @GetMapping("/horarios")
    public ResponseEntity<List<Map<String, Object>>> horarios() {
        talvezFalhar();
        Instant agora = Instant.now();
        Instant inicioDia = agora.truncatedTo(ChronoUnit.DAYS);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Dados.CarreiraSim c : Dados.CARREIRAS) {
            List<Map<String, Object>> paragens = new ArrayList<>();
            for (int i = 0; i < c.paragens().size(); i++) {
                Dados.ParagemSim pg = Dados.paragem(c.paragens().get(i));
                paragens.add(Map.of("stopId", pg.id(), "name", pg.nome(), "lat", pg.posicao().lat(),
                        "lon", pg.posicao().lon(), "offsetMin", c.offsets().get(i)));
            }
            List<Map<String, Object>> partidas = new ArrayList<>();
            long minAgora = ChronoUnit.MINUTES.between(inicioDia, agora);
            long primeiro = ((minAgora - 30 - c.desfasamentoMin()) / c.periodoMin()) * c.periodoMin() + c.desfasamentoMin();
            for (long m = primeiro; m <= minAgora + 180; m += c.periodoMin()) {
                Instant prevista = inicioDia.plus(m, ChronoUnit.MINUTES);
                Map<String, Object> pt = new LinkedHashMap<>();
                pt.put("scheduled", prevista.toString());
                // GTFS-Realtime só para as partidas da próxima hora
                if (prevista.isAfter(agora.minus(30, ChronoUnit.MINUTES)) && prevista.isBefore(agora.plus(60, ChronoUnit.MINUTES)))
                    pt.put("realtime", prevista.plus((m * 7) % 4, ChronoUnit.MINUTES).toString());
                partidas.add(pt);
            }
            out.add(Map.of("routeId", c.id(), "routeName", c.nome(), "agency", c.operador(),
                    "stops", paragens, "departures", partidas, "measurementTime", agora.toString()));
        }
        return ResponseEntity.ok(out);
    }
}

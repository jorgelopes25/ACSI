package pt.uminho.megsi.parkride.simuladores;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pt.uminho.megsi.parkride.contratos.Coordenadas;
import pt.uminho.megsi.parkride.contratos.util.Geo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Simulador da API Google Maps: geocodificação e matriz de tempos, no formato da API real. */
@RestController
@RequestMapping("/maps")
public class GoogleMapsSimulador {
    private static final Set<String> IGNORAR = Set.of("de", "da", "do", "das", "dos", "rua", "largo");
    private static final List<String> MUNICIPIOS = List.of("viana do castelo", "vila nova de famalicao", "guimaraes",
            "braga", "barcelos");
    private final Falhas falhas;

    public GoogleMapsSimulador(Falhas falhas) {
        this.falhas = falhas;
    }

    private void talvezFalhar() {
        falhas.latencia();
        if (falhas.ativa("googleIndisponivel")) {
            Falhas.dormir(5_000);
            throw new IllegalStateException("Google Maps indisponível (simulado)");
        }
    }

    @GetMapping("/geocode")
    public Map<String, Object> geocode(@RequestParam String address) {
        talvezFalhar();
        String q = Geo.normalizar(address);
        String municipio = Arrays.stream(new String[]{"guimaraes", "braga"}).filter(q::contains).findFirst().orElse(null);
        String semMunicipio = q;
        for (String m : MUNICIPIOS) semMunicipio = semMunicipio.replace(m, " ");
        List<String> palavras = Arrays.stream(semMunicipio.split("[^a-z0-9]+"))
                .filter(w -> w.length() > 1 && !IGNORAR.contains(w)).toList();
        List<Dados.Local> encontrados = new ArrayList<>();
        for (Dados.Local l : Dados.LOCAIS) {
            String texto = Geo.normalizar(l.morada() + " " + String.join(" ", l.aliases()));
            boolean mesmoMunicipio = municipio == null || Geo.normalizar(l.morada()).contains(municipio);
            boolean casa = !palavras.isEmpty() && palavras.stream().allMatch(texto::contains);
            if (mesmoMunicipio && casa) encontrados.add(l);
        }
        if (encontrados.size() == 1) {
            Dados.Local l = encontrados.get(0);
            return Map.of("status", "OK", "results", List.of(Map.of("formatted_address", l.morada(),
                    "location", Map.of("lat", l.posicao().lat(), "lng", l.posicao().lon()))));
        }
        if (encontrados.size() > 1)
            return Map.of("status", "AMBIGUOUS", "results", List.of(),
                    "suggestions", encontrados.stream().map(Dados.Local::morada).toList());
        List<String> sugestoes = Dados.LOCAIS.stream().map(Dados.Local::morada)
                .filter(m -> municipio == null || Geo.normalizar(m).contains(municipio)).limit(5).toList();
        return Map.of("status", "ZERO_RESULTS", "results", List.of(), "suggestions", sugestoes);
    }

    @GetMapping("/distancematrix")
    public Map<String, Object> distancematrix(@RequestParam String origins, @RequestParam String destinations,
                                              @RequestParam(defaultValue = "driving") String mode) {
        talvezFalhar();
        List<Coordenadas> o = coords(origins), d = coords(destinations);
        double kmh = "walking".equals(mode) ? 4.8 : 32;
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Coordenadas a : o) {
            List<Map<String, Object>> el = new ArrayList<>();
            for (Coordenadas b : d) {
                double km = Geo.distanciaKm(a, b) * 1.25;
                long seg = Math.max(60, Math.round(km / kmh * 3600) + ("driving".equals(mode) ? 120 : 0));
                el.add(Map.of("status", "OK", "duration", Map.of("value", seg),
                        "distance", Map.of("value", Math.round(km * 1000))));
            }
            rows.add(Map.of("elements", el));
        }
        return Map.of("status", "OK", "rows", rows);
    }

    private static List<Coordenadas> coords(String s) {
        return Arrays.stream(s.split("\\|")).map(p -> {
            String[] x = p.split(",");
            return new Coordenadas(Double.parseDouble(x[0]), Double.parseDouble(x[1]));
        }).toList();
    }
}

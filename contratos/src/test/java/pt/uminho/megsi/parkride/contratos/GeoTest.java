package pt.uminho.megsi.parkride.contratos;

import org.junit.jupiter.api.Test;
import pt.uminho.megsi.parkride.contratos.util.Geo;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GeoTest {
    private static final List<List<Double>> CENTRO_HISTORICO = List.of(
            List.of(41.4475, -8.2985), List.of(41.4475, -8.2905),
            List.of(41.4405, -8.2905), List.of(41.4405, -8.2985));

    @Test
    void largoDaOliveiraEstaNaZonaRestrita() {
        assertTrue(Geo.dentroDoPoligono(new Coordenadas(41.4433, -8.2950), CENTRO_HISTORICO));
    }

    @Test
    void caldasDasTaipasNaoEstaNaZonaRestrita() {
        assertFalse(Geo.dentroDoPoligono(new Coordenadas(41.4836, -8.3496), CENTRO_HISTORICO));
    }

    @Test
    void distanciaTaipasCentroCercaDe6Km() {
        double km = Geo.distanciaKm(new Coordenadas(41.4836, -8.3496), new Coordenadas(41.4433, -8.2950));
        assertTrue(km > 5.5 && km < 7, "km=" + km);
    }

    @Test
    void envelopeIdaEVolta() {
        Envelope e = Envelope.de("aceitar", "PED-1", Produtores.O1_1_I, java.util.Map.of("opcao", 0));
        Envelope lido = Envelope.ler(e.json());
        assertEquals("aceitar", lido.tipo());
        assertEquals(0, lido.dados().get("opcao").asInt());
    }
}

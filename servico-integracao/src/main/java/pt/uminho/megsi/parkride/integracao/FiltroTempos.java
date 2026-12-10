package pt.uminho.megsi.parkride.integracao;

import org.apache.camel.builder.RouteBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import pt.uminho.megsi.parkride.contratos.Coordenadas;
import pt.uminho.megsi.parkride.contratos.Json;
import pt.uminho.megsi.parkride.contratos.Topicos;
import pt.uminho.megsi.parkride.contratos.pipes.Combinacao;
import pt.uminho.megsi.parkride.contratos.pipes.Combinacoes;
import pt.uminho.megsi.parkride.contratos.util.Geo;
import pt.uminho.megsi.parkride.googlemaps.GoogleMapsCliente;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/**
 * F5 – Calcular tempos ({O2.3.i}, DA11): «combinações» → «combinações com tempos».
 * Pede à API Google Maps o tempo de carro (origem → parque) e a pé (paragem de saída → destino),
 * com tempo máximo; a alternativa é a estimativa pela distância (DA4).
 */
@Component
public class FiltroTempos extends RouteBuilder {
    private static final Logger log = LoggerFactory.getLogger(FiltroTempos.class);
    private final GoogleMapsCliente maps;

    public FiltroTempos(GoogleMapsCliente maps) {
        this.maps = maps;
    }

    @Override
    public void configure() {
        from("kafka:" + Topicos.COMBINACOES + "?groupId=f5-calcular-tempos&autoOffsetReset=earliest").routeId("f5-calcular-tempos")
                .process(e -> {
                    Combinacoes c = Json.ler(e.getMessage().getBody(String.class), Combinacoes.class);
                    calcular(c);
                    e.getMessage().setBody(Json.escrever(c));
                })
                .to("kafka:" + Topicos.COMBINACOES_COM_TEMPOS);
    }

    void calcular(Combinacoes c) {
        if (c.combinacoes.isEmpty()) return;
        Coordenadas origem = c.pedido.origem, destino = c.pedido.destinoCoordenadas;
        Map<String, Coordenadas> parques = new LinkedHashMap<>();
        Map<String, Coordenadas> saidas = new LinkedHashMap<>();
        c.combinacoes.forEach(k -> {
            parques.put(k.idParque, k.posicaoParque);
            saidas.put(k.paragemSaida, k.posicaoParagemSaida);
        });
        List<String> idsParques = new ArrayList<>(parques.keySet()), idsSaidas = new ArrayList<>(saidas.keySet());
        try {
            // as duas matrizes são independentes: pedem-se em paralelo, para o F5 esperar só pela mais lenta
            CompletableFuture<int[][]> fCarro = CompletableFuture.supplyAsync(() -> matriz(List.of(origem),
                    new ArrayList<>(parques.values()), GoogleMapsCliente.Modo.driving));
            CompletableFuture<int[][]> fPe = CompletableFuture.supplyAsync(() -> matriz(new ArrayList<>(saidas.values()),
                    List.of(destino), GoogleMapsCliente.Modo.walking));
            int[][] carro = esperar(fCarro), pe = esperar(fPe);
            for (Combinacao k : c.combinacoes) {
                k.tempoCarroAteParqueMin = carro[0][idsParques.indexOf(k.idParque)];
                k.tempoPeAteDestinoMin = pe[idsSaidas.indexOf(k.paragemSaida)][0];
                k.temposEstimadosPorDistancia = false;
            }
        } catch (IOException ex) {
            log.warn("F5 {}: Google Maps sem resposta ({}); estimativa pela distância (DA4)", c.idPedido, ex.getMessage());
            for (Combinacao k : c.combinacoes) {
                k.tempoCarroAteParqueMin = Geo.minutosEstimados(origem, k.posicaoParque, 30) + 2;
                k.tempoPeAteDestinoMin = Geo.minutosEstimados(k.posicaoParagemSaida, destino, 4.8);
                k.temposEstimadosPorDistancia = true;
            }
        }
    }

    private int[][] matriz(List<Coordenadas> de, List<Coordenadas> para, GoogleMapsCliente.Modo modo) {
        try {
            return maps.matrizTempos(de, para, modo);
        } catch (IOException e) {
            throw new CompletionException(e);
        }
    }

    private static int[][] esperar(CompletableFuture<int[][]> f) throws IOException {
        try {
            return f.join();
        } catch (CompletionException e) {
            if (e.getCause() instanceof IOException io) throw io;
            throw e;
        }
    }
}

package pt.uminho.megsi.parkride.pedidos;

import org.apache.kafka.streams.processor.api.FixedKeyProcessor;
import org.apache.kafka.streams.processor.api.FixedKeyProcessorContext;
import org.apache.kafka.streams.processor.api.FixedKeyRecord;
import org.apache.kafka.streams.state.KeyValueStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import pt.uminho.megsi.parkride.contratos.Topicos;
import pt.uminho.megsi.parkride.contratos.pipes.Erro;
import pt.uminho.megsi.parkride.contratos.pipes.Pedido;
import pt.uminho.megsi.parkride.contratos.streams.Saida;
import pt.uminho.megsi.parkride.contratos.streams.TabelasGlobais;
import pt.uminho.megsi.parkride.contratos.tabelas.Zona;
import pt.uminho.megsi.parkride.contratos.util.Geo;
import pt.uminho.megsi.parkride.googlemaps.GoogleMapsCliente;

import java.io.IOException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * F2 – Geocodificar destino ({O1.4.c}, DA11): «pedido validado» → «pedido geocodificado».
 * Chama a API Google Maps com tempo máximo; a alternativa é o canal «erro» com "tente mais tarde" (DA4).
 * Depois de obter as coordenadas, verifica a área de cobertura e a zona de acesso restrito
 * (SF1 do UC1.1) na tabela «zonas» materializada localmente (DA9).
 */
public class FiltroGeocodificacao implements FixedKeyProcessor<String, Pedido, Saida> {
    private static final Logger log = LoggerFactory.getLogger(FiltroGeocodificacao.class);

    private final GoogleMapsCliente maps;
    private final PedidosRepositorio repo;
    private FixedKeyProcessorContext<String, Saida> ctx;
    private KeyValueStore<String, Zona> zonas;

    public FiltroGeocodificacao(GoogleMapsCliente maps, PedidosRepositorio repo) {
        this.maps = maps;
        this.repo = repo;
    }

    @Override
    public void init(FixedKeyProcessorContext<String, Saida> ctx) {
        this.ctx = ctx;
        this.zonas = ctx.getStateStore(Topologia.STORE_ZONAS);
    }

    @Override
    public void process(FixedKeyRecord<String, Pedido> r) {
        Pedido p = r.value();
        GoogleMapsCliente.Geocodificacao g;
        if (p.destinoCoordenadas != null) {
            // destino marcado no mapa pelo Requerente: já tem coordenadas, não há nada a geocodificar
            log.info("F2 {}: destino marcado no mapa ({}, {})", p.idPedido, p.destinoCoordenadas.lat(), p.destinoCoordenadas.lon());
            g = new GoogleMapsCliente.Geocodificacao("OK", p.destinoCoordenadas, p.destino, null);
        } else try {
            g = maps.geocodificar(p.destino);
        } catch (IOException e) {
            log.warn("F2 {}: Google Maps sem resposta ({})", p.idPedido, e.getMessage());
            erro(r, "TENTE_MAIS_TARDE", "Não foi possível obter uma proposta. Tente mais tarde.", null);
            return;
        }
        if (!g.ok()) {
            String codigo = "AMBIGUOUS".equals(g.estado()) ? "DESTINO_AMBIGUO" : "DESTINO_NAO_RECONHECIDO";
            erro(r, codigo, "AMBIGUOUS".equals(g.estado()) ? "Há vários destinos com esse nome. Escolha um."
                    : "Destino não reconhecido. Escolha uma sugestão ou reformule.", g);
            return;
        }
        if (!Geo.dentroDoPentagono(g.coordenadas())) {
            erro(r, "FORA_DA_AREA", "O serviço não abrange o destino indicado (fora do Pentágono Urbano).", null);
            return;
        }
        p.destinoFormatado = g.moradaFormatada();
        p.destinoCoordenadas = g.coordenadas();
        Instant agora = Instant.now();
        Optional<Zona> zona = TabelasGlobais.todos(zonas).stream()
                .filter(z -> (z.inicio == null || !agora.isBefore(z.inicio)) && (z.fim == null || agora.isBefore(z.fim)))
                .filter(z -> Geo.dentroDoPoligono(g.coordenadas(), z.limites)).findFirst();
        p.zonaRestrita = zona.isPresent();
        p.idZona = zona.map(z -> z.idZona).orElse(null);
        zona.ifPresent(z -> p.municipio = z.municipio);
        if (zona.isEmpty() && !Boolean.TRUE.equals(p.prosseguirForaZona)) {
            erro(r, "FORA_ZONA_RESTRITA", "O destino não pertence a uma zona de acesso restrito: o Park & Ride não é "
                    + "necessário. Pode prosseguir mesmo assim.", null);
            return;
        }
        p.geocodificadoEm = agora;
        if ("novo".equals(p.origemPedido)) repo.registarGeocodificacao(p);
        else if ("edicao".equals(p.origemPedido)) {
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("destino", p.destino);
            e.put("ocupantes", p.ocupantes);
            e.put("destinoFormatado", p.destinoFormatado);
            e.put("destinoLat", p.destinoCoordenadas.lat());
            e.put("destinoLon", p.destinoCoordenadas.lon());
            e.put("idZona", p.idZona);
            repo.guardarEdicaoPendente(p.idPedido, e);
        }
        ctx.forward(r.withValue(new Saida(Topicos.PEDIDO_GEOCODIFICADO, p)));
    }

    private void erro(FixedKeyRecord<String, Pedido> r, String codigo, String msg, GoogleMapsCliente.Geocodificacao g) {
        Erro e = Erro.de(r.value().idPedido, "F2", codigo, msg);
        if (g != null) e.sugestoes = g.sugestoes();
        ctx.forward(r.withValue(new Saida(Topicos.ERRO, e)));
    }
}

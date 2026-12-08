package pt.uminho.megsi.parkride.recomendacao;

import org.apache.kafka.streams.processor.api.FixedKeyProcessor;
import org.apache.kafka.streams.processor.api.FixedKeyProcessorContext;
import org.apache.kafka.streams.processor.api.FixedKeyRecord;
import org.apache.kafka.streams.state.KeyValueStore;
import pt.uminho.megsi.parkride.contratos.pipes.Combinacao;
import pt.uminho.megsi.parkride.contratos.pipes.Combinacoes;
import pt.uminho.megsi.parkride.contratos.pipes.ParqueCandidato;
import pt.uminho.megsi.parkride.contratos.pipes.ParquesCandidatos;
import pt.uminho.megsi.parkride.contratos.streams.TabelasGlobais;
import pt.uminho.megsi.parkride.contratos.tabelas.Carreira;
import pt.uminho.megsi.parkride.contratos.tabelas.Paragem;
import pt.uminho.megsi.parkride.contratos.tabelas.Partida;
import pt.uminho.megsi.parkride.contratos.util.Geo;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.Optional;

/**
 * F4 – Combinar carreiras ({O2.2.c}): «parques candidatos» → «combinações».
 * Para cada parque, junta as carreiras que passam na paragem do parque e perto do destino,
 * com a próxima partida (tabela «horários» materializada, DA3, DA9).
 */
public class FiltroCarreiras implements FixedKeyProcessor<String, ParquesCandidatos, Combinacoes> {
    private static final int MARGEM_ESTACIONAR_MIN = 3;
    private final Parametros par;
    private FixedKeyProcessorContext<String, Combinacoes> ctx;
    private KeyValueStore<String, Carreira> horarios;

    public FiltroCarreiras(Parametros par) {
        this.par = par;
    }

    @Override
    public void init(FixedKeyProcessorContext<String, Combinacoes> ctx) {
        this.ctx = ctx;
        this.horarios = ctx.getStateStore(Topologia.STORE_HORARIOS);
    }

    @Override
    public void process(FixedKeyRecord<String, ParquesCandidatos> r) {
        ctx.forward(r.withValue(combinar(r.value(), TabelasGlobais.todos(horarios), Instant.now())));
    }

    Combinacoes combinar(ParquesCandidatos in, Collection<Carreira> carreiras, Instant agora) {
        Combinacoes out = new Combinacoes();
        out.idPedido = in.idPedido;
        out.pedido = in.pedido;
        for (ParqueCandidato pq : in.parques) {
            Instant chegadaParque = agora.plus(Duration.ofMinutes(
                    Geo.minutosEstimados(in.pedido.origem, pq.posicao, 30) + MARGEM_ESTACIONAR_MIN));
            for (Carreira c : carreiras) {
                int i = indice(c, pq.paragemAssociada);
                if (i < 0 || i == c.paragens.size() - 1) continue;
                Paragem embarque = c.paragens.get(i);
                Optional<Paragem> saida = c.paragens.subList(i + 1, c.paragens.size()).stream()
                        .min(Comparator.comparingDouble(s -> Geo.distanciaKm(s.posicao, in.pedido.destinoCoordenadas)));
                if (saida.isEmpty() || Geo.distanciaKm(saida.get().posicao, in.pedido.destinoCoordenadas) > par.distanciaMaximaParagemDestinoKm())
                    continue;
                Optional<Partida> partida = c.partidas.stream()
                        .filter(pt -> hora(pt).plus(Duration.ofMinutes(embarque.offsetMin)).compareTo(chegadaParque) >= 0)
                        .min(Comparator.comparing(ProximaPartida::hora));
                if (partida.isEmpty()) continue;
                long idade = c.horaLeitura == null ? Long.MAX_VALUE : Duration.between(c.horaLeitura, agora).toSeconds();
                Combinacao k = new Combinacao();
                k.idParque = pq.idParque;
                k.nomeParque = pq.nome;
                k.posicaoParque = pq.posicao;
                k.vagasLivres = pq.vagasLivres;
                k.carreira = c.carreira;
                k.paragemEmbarque = embarque.id;
                k.paragemSaida = saida.get().id;
                k.posicaoParagemSaida = saida.get().posicao;
                k.proximaPartida = hora(partida.get()).plus(Duration.ofMinutes(embarque.offsetMin));
                k.duracaoViagemMin = saida.get().offsetMin - embarque.offsetMin;
                k.partidaPrevista = partida.get().tempoReal == null;
                k.estimado = Boolean.TRUE.equals(pq.estimado) || idade > par.idadeMaximaDadosSeg();
                k.dentroRaioNormal = pq.dentroRaioNormal;
                out.combinacoes.add(k);
            }
        }
        return out;
    }

    private static int indice(Carreira c, String paragem) {
        for (int i = 0; i < c.paragens.size(); i++) if (c.paragens.get(i).id.equals(paragem)) return i;
        return -1;
    }

    private static Instant hora(Partida p) {
        return ProximaPartida.hora(p);
    }

    static final class ProximaPartida {
        static Instant hora(Partida p) {
            return p.tempoReal != null ? p.tempoReal : p.prevista;
        }
    }
}

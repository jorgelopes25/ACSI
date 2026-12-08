package pt.uminho.megsi.parkride.recomendacao;

import org.apache.kafka.streams.processor.api.FixedKeyProcessor;
import org.apache.kafka.streams.processor.api.FixedKeyProcessorContext;
import org.apache.kafka.streams.processor.api.FixedKeyRecord;
import org.apache.kafka.streams.state.KeyValueStore;
import pt.uminho.megsi.parkride.contratos.pipes.ParqueCandidato;
import pt.uminho.megsi.parkride.contratos.pipes.ParquesCandidatos;
import pt.uminho.megsi.parkride.contratos.pipes.Pedido;
import pt.uminho.megsi.parkride.contratos.streams.TabelasGlobais;
import pt.uminho.megsi.parkride.contratos.tabelas.Bloqueio;
import pt.uminho.megsi.parkride.contratos.tabelas.Parque;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;

/**
 * F3 – Filtrar parques ({O2.1.c}): «pedido geocodificado» → «parques candidatos».
 * Lê a ocupação e os bloqueios das tabelas materializadas (DA3, DA9) – nunca chama o MAP.
 * Inclui os parques até ao raio alargado R, marcados «fora do raio normal», para o F7.
 * Com leituras com mais de 60 s, marca os candidatos como estimados (RNF02, RNF11).
 */
public class FiltroParques implements FixedKeyProcessor<String, Pedido, ParquesCandidatos> {
    private final Parametros par;
    private FixedKeyProcessorContext<String, ParquesCandidatos> ctx;
    private KeyValueStore<String, Parque> ocupacao;
    private KeyValueStore<String, Bloqueio> bloqueios;

    public FiltroParques(Parametros par) {
        this.par = par;
    }

    @Override
    public void init(FixedKeyProcessorContext<String, ParquesCandidatos> ctx) {
        this.ctx = ctx;
        this.ocupacao = ctx.getStateStore(Topologia.STORE_OCUPACAO);
        this.bloqueios = ctx.getStateStore(Topologia.STORE_BLOQUEIOS);
    }

    @Override
    public void process(FixedKeyRecord<String, Pedido> r) {
        ctx.forward(r.withValue(filtrar(r.value(), TabelasGlobais.todos(ocupacao), TabelasGlobais.todos(bloqueios), Instant.now())));
    }

    ParquesCandidatos filtrar(Pedido p, Collection<Parque> parques, List<Bloqueio> bl, Instant agora) {
        ParquesCandidatos out = new ParquesCandidatos();
        out.idPedido = p.idPedido;
        out.pedido = p.resumo();
        for (Parque pq : parques) {
            if (pq.vagasLivres == null || pq.vagasLivres <= 0) continue;
            if (bloqueado(pq.idParque, p.horaChegadaPrevista, bl)) continue; // RN03
            double km = pt.uminho.megsi.parkride.contratos.util.Geo.distanciaKm(pq.posicao, p.destinoCoordenadas);
            if (km > par.raioAlargadoKm()) continue;
            ParqueCandidato c = new ParqueCandidato();
            c.idParque = pq.idParque;
            c.nome = pq.nome;
            c.posicao = pq.posicao;
            c.vagasLivres = pq.vagasLivres;
            c.paragemAssociada = pq.paragemAssociada;
            c.horaLeitura = pq.horaLeitura;
            c.idadeLeituraSeg = pq.horaLeitura == null ? null : Duration.between(pq.horaLeitura, agora).toSeconds();
            c.estimado = c.idadeLeituraSeg == null || c.idadeLeituraSeg > par.idadeMaximaDadosSeg();
            c.dentroRaioNormal = km <= par.raioNormalKm();
            out.parques.add(c);
        }
        return out;
    }

    static boolean bloqueado(String idParque, Instant chegada, List<Bloqueio> bloqueios) {
        Instant t = chegada == null ? Instant.now() : chegada;
        boolean bloq = false, libertado = false;
        for (Bloqueio b : bloqueios) {
            if (b.parquesAfetados == null || !b.parquesAfetados.contains(idParque) || !b.ativoEm(t)) continue;
            if ("libertar".equals(b.efeito)) libertado = true;
            else bloq = true;
        }
        return bloq && !libertado;
    }
}

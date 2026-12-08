package pt.uminho.megsi.parkride.recomendacao;

import org.apache.kafka.streams.processor.api.FixedKeyProcessor;
import org.apache.kafka.streams.processor.api.FixedKeyProcessorContext;
import org.apache.kafka.streams.processor.api.FixedKeyRecord;
import pt.uminho.megsi.parkride.contratos.Topicos;
import pt.uminho.megsi.parkride.contratos.pipes.Combinacao;
import pt.uminho.megsi.parkride.contratos.pipes.Erro;
import pt.uminho.megsi.parkride.contratos.pipes.Proposta;
import pt.uminho.megsi.parkride.contratos.pipes.SemProposta;
import pt.uminho.megsi.parkride.contratos.streams.Saida;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * F7 – Propor alternativa ({O2.4.c}, UC2.4): «sem proposta» → «propostas»; sem alternativa → «erro».
 * Relaxa os critérios por ordem: raio alargado R, partidas até T2 minutos mais tarde (tempo
 * máximo + T2) e, em último caso, combinações acima do tempo máximo, com aviso.
 * É um ramo sem volta ao motor: publica diretamente em «propostas».
 */
public class ControloAlternativas implements FixedKeyProcessor<String, SemProposta, Saida> {
    private final Parametros par;
    private FixedKeyProcessorContext<String, Saida> ctx;

    public ControloAlternativas(Parametros par) {
        this.par = par;
    }

    @Override
    public void init(FixedKeyProcessorContext<String, Saida> ctx) {
        this.ctx = ctx;
    }

    @Override
    public void process(FixedKeyRecord<String, SemProposta> r) {
        ctx.forward(r.withValue(alternativa(r.value(), Instant.now())));
    }

    Saida alternativa(SemProposta s, Instant agora) {
        List<Combinacao> todas = s.combinacoesRecebidas.stream().filter(k -> k.tempoTotalMin != null).toList();
        int max = par.tempoMaximoMin();
        Map<String, Object> criterios = new LinkedHashMap<>();
        criterios.put("raioKm", par.raioAlargadoKm());
        List<Combinacao> passo = todas.stream().filter(k -> k.tempoTotalMin <= max).toList();
        if (passo.isEmpty()) {
            criterios.put("tempoMaximoMin", max + par.atrasoT2Min());
            criterios.put("atrasoT2Min", par.atrasoT2Min());
            passo = todas.stream().filter(k -> k.tempoTotalMin <= max + par.atrasoT2Min()).toList();
        }
        if (passo.isEmpty()) {
            criterios.put("tempoMaximoMin", null);
            criterios.put("aviso", "Todas as combinações excedem o tempo máximo definido pelo município (RN06).");
            passo = todas;
        }
        if (passo.isEmpty())
            return new Saida(Topicos.ERRO, Erro.de(s.idPedido, "F7", "SEM_PROPOSTA",
                    "Não existe parque disponível que cumpra os critérios."));
        Proposta p = Calculo.proposta(s.idPedido, passo, par, agora, true);
        p.criteriosRelaxados = criterios;
        return new Saida(Topicos.PROPOSTAS, p);
    }
}

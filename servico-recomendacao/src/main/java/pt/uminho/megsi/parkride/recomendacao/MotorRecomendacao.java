package pt.uminho.megsi.parkride.recomendacao;

import org.apache.kafka.streams.processor.api.FixedKeyProcessor;
import org.apache.kafka.streams.processor.api.FixedKeyProcessorContext;
import org.apache.kafka.streams.processor.api.FixedKeyRecord;
import pt.uminho.megsi.parkride.contratos.Topicos;
import pt.uminho.megsi.parkride.contratos.pipes.Combinacao;
import pt.uminho.megsi.parkride.contratos.pipes.Combinacoes;
import pt.uminho.megsi.parkride.contratos.pipes.SemProposta;
import pt.uminho.megsi.parkride.contratos.streams.Saida;

import java.time.Instant;
import java.util.List;

/**
 * F6 – Motor de recomendação ({O2.3.c}): «combinações com tempos» → «propostas»;
 * nenhuma elegível → «sem proposta». Corta acima do tempo máximo (RN06) e ignora os parques
 * fora do raio normal (que só o F7 usa). Processamento incremental por pedido.
 */
public class MotorRecomendacao implements FixedKeyProcessor<String, Combinacoes, Saida> {
    private final Parametros par;
    private FixedKeyProcessorContext<String, Saida> ctx;

    public MotorRecomendacao(Parametros par) {
        this.par = par;
    }

    @Override
    public void init(FixedKeyProcessorContext<String, Saida> ctx) {
        this.ctx = ctx;
    }

    @Override
    public void process(FixedKeyRecord<String, Combinacoes> r) {
        ctx.forward(r.withValue(recomendar(r.value(), Instant.now())));
    }

    Saida recomendar(Combinacoes in, Instant agora) {
        List<Combinacao> alcancaveis = in.combinacoes.stream().filter(k -> Calculo.calcularTotal(k, agora)).toList();
        List<Combinacao> elegiveis = alcancaveis.stream()
                .filter(k -> Boolean.TRUE.equals(k.dentroRaioNormal) && k.tempoTotalMin <= par.tempoMaximoMin()).toList();
        if (!elegiveis.isEmpty())
            return new Saida(Topicos.PROPOSTAS, Calculo.proposta(in.idPedido, elegiveis, par, agora, false));
        SemProposta s = new SemProposta();
        s.idPedido = in.idPedido;
        s.pedido = in.pedido;
        s.tempoMaximoMin = par.tempoMaximoMin();
        s.combinacoesRecebidas.addAll(alcancaveis);
        boolean algumNoRaio = alcancaveis.stream().anyMatch(k -> Boolean.TRUE.equals(k.dentroRaioNormal));
        s.motivo = alcancaveis.isEmpty() ? "SEM_COMBINACOES" : algumNoRaio ? "ACIMA_TEMPO_MAXIMO" : "SEM_VAGAS_NO_RAIO";
        return new Saida(Topicos.SEM_PROPOSTA, s);
    }
}

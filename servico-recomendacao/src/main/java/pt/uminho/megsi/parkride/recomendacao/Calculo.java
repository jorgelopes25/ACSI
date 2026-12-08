package pt.uminho.megsi.parkride.recomendacao;

import pt.uminho.megsi.parkride.contratos.pipes.Combinacao;
import pt.uminho.megsi.parkride.contratos.pipes.OpcaoProposta;
import pt.uminho.megsi.parkride.contratos.pipes.Proposta;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Cálculo do tempo total estimado e montagem da proposta (partilhado pelo F6 e pelo F7). */
final class Calculo {
    private Calculo() {}

    /** Tempo total = carro + espera + carreira + a pé. Devolve false se a partida já não é alcançável. */
    static boolean calcularTotal(Combinacao k, Instant agora) {
        if (k.tempoCarroAteParqueMin == null || k.tempoPeAteDestinoMin == null) return false;
        Instant chegadaParque = agora.plus(Duration.ofMinutes(k.tempoCarroAteParqueMin));
        long espera = Duration.between(chegadaParque, k.proximaPartida).toMinutes();
        if (espera < 0) return false;
        k.tempoTotalMin = (int) (k.tempoCarroAteParqueMin + espera + k.duracaoViagemMin + k.tempoPeAteDestinoMin);
        return true;
    }

    static OpcaoProposta opcao(Combinacao k, Instant agora, int tempoMaximo) {
        OpcaoProposta o = new OpcaoProposta();
        o.idParque = k.idParque;
        o.nomeParque = k.nomeParque;
        o.posicaoParque = k.posicaoParque;
        o.carreira = k.carreira;
        o.paragemEmbarque = k.paragemEmbarque;
        o.paragemSaida = k.paragemSaida;
        o.proximaPartida = k.proximaPartida;
        o.tempoCarroMin = k.tempoCarroAteParqueMin;
        o.viagemMin = k.duracaoViagemMin;
        o.tempoPeMin = k.tempoPeAteDestinoMin;
        o.tempoTotalMin = k.tempoTotalMin;
        o.esperaMin = k.tempoTotalMin - k.tempoCarroAteParqueMin - k.duracaoViagemMin - k.tempoPeAteDestinoMin;
        o.chegadaEstimada = k.proximaPartida.plus(Duration.ofMinutes(k.duracaoViagemMin + k.tempoPeAteDestinoMin));
        o.vagasLivres = k.vagasLivres;
        o.estimada = estimada(k);
        o.acimaTempoMaximo = k.tempoTotalMin > tempoMaximo;
        return o;
    }

    static boolean estimada(Combinacao k) {
        return Boolean.TRUE.equals(k.estimado) || Boolean.TRUE.equals(k.temposEstimadosPorDistancia);
    }

    static Proposta proposta(String idPedido, List<Combinacao> ordenaveis, Parametros par, Instant agora, boolean alternativa) {
        List<Combinacao> ordenadas = new ArrayList<>(ordenaveis);
        ordenadas.sort(Comparator.comparingInt(k -> k.tempoTotalMin));
        Set<String> vistas = new HashSet<>();
        List<OpcaoProposta> opcoes = new ArrayList<>();
        for (Combinacao k : ordenadas) {
            if (!vistas.add(k.idParque + "|" + k.carreira)) continue;
            opcoes.add(opcao(k, agora, par.tempoMaximoMin()));
            if (opcoes.size() > par.numeroAlternativas()) break;
        }
        Proposta p = new Proposta();
        p.idPedido = idPedido;
        p.idProposta = "PRP-" + idPedido.replace("PED-", "") + "-" + Long.toString(agora.toEpochMilli(), 36).toUpperCase();
        p.proposta = opcoes.get(0);
        p.alternativas = new ArrayList<>(opcoes.subList(1, opcoes.size()));
        p.validaAte = agora.plus(Duration.ofMinutes(par.validadePropostaMin())); // RN04
        p.estimada = Boolean.TRUE.equals(p.proposta.estimada);
        Combinacao melhor = ordenadas.get(0);
        if (p.estimada) {
            if (Boolean.TRUE.equals(melhor.estimado))
                p.motivoEstimativa = "Dados do MAP com mais de " + par.idadeMaximaDadosSeg() + " s: usada a última leitura válida (RNF11)";
            else
                p.motivoEstimativa = "Tempos de percurso estimados pela distância (Google Maps sem resposta)";
        }
        p.alternativa = alternativa;
        p.geradaEm = agora;
        return p;
    }
}

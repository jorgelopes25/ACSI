package pt.uminho.megsi.parkride.recomendacao;

import org.junit.jupiter.api.Test;
import pt.uminho.megsi.parkride.contratos.Coordenadas;
import pt.uminho.megsi.parkride.contratos.Topicos;
import pt.uminho.megsi.parkride.contratos.pipes.Combinacao;
import pt.uminho.megsi.parkride.contratos.pipes.Combinacoes;
import pt.uminho.megsi.parkride.contratos.pipes.ParquesCandidatos;
import pt.uminho.megsi.parkride.contratos.pipes.Pedido;
import pt.uminho.megsi.parkride.contratos.pipes.Proposta;
import pt.uminho.megsi.parkride.contratos.pipes.SemProposta;
import pt.uminho.megsi.parkride.contratos.streams.Saida;
import pt.uminho.megsi.parkride.contratos.tabelas.Bloqueio;
import pt.uminho.megsi.parkride.contratos.tabelas.Carreira;
import pt.uminho.megsi.parkride.contratos.tabelas.Paragem;
import pt.uminho.megsi.parkride.contratos.tabelas.Parque;
import pt.uminho.megsi.parkride.contratos.tabelas.Partida;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Testa F3 → F4 → (F5 simulado) → F6 → F7 sem Kafka, com o pedido de exemplo do relatório. */
class PipelineTest {
    private final Parametros par = Parametros.omissao();
    private final Instant agora = Instant.parse("2026-11-26T07:58:12Z");

    private Pedido pedido() {
        Pedido p = new Pedido();
        p.idPedido = "PED-2026-000123";
        p.origem = new Coordenadas(41.4836, -8.3496);
        p.destinoCoordenadas = new Coordenadas(41.4433, -8.2950);
        p.ocupantes = 3;
        p.horaChegadaPrevista = agora.plus(Duration.ofMinutes(45));
        return p;
    }

    private Parque parque(String id, double lat, double lon, int vagas, String paragem, Instant leitura) {
        Parque p = new Parque();
        p.idParque = id;
        p.nome = id;
        p.posicao = new Coordenadas(lat, lon);
        p.vagasLivres = vagas;
        p.paragemAssociada = paragem;
        p.horaLeitura = leitura;
        return p;
    }

    private Carreira g51() {
        Carreira c = new Carreira();
        c.carreira = "CR-G51";
        c.horaLeitura = agora;
        c.paragens = List.of(paragem("PG-PNT-01", 41.4708, -8.3270, 0), paragem("PG-TOU-01", 41.4420, -8.2963, 18));
        for (int m = 0; m < 120; m += 15) {
            Partida pt = new Partida();
            pt.prevista = agora.plus(Duration.ofMinutes(m));
            c.partidas = new java.util.ArrayList<>(c.partidas);
            c.partidas.add(pt);
        }
        return c;
    }

    private Paragem paragem(String id, double lat, double lon, int off) {
        Paragem p = new Paragem();
        p.id = id;
        p.posicao = new Coordenadas(lat, lon);
        p.offsetMin = off;
        return p;
    }

    private Combinacoes ate5(Combinacoes c) {
        c.combinacoes.forEach(k -> {
            k.tempoCarroAteParqueMin = 8;
            k.tempoPeAteDestinoMin = 4;
            k.temposEstimadosPorDistancia = false;
        });
        return c;
    }

    @Test
    void cenarioC1PropostaNominal() {
        ParquesCandidatos pc = new FiltroParques(par).filtrar(pedido(),
                List.of(parque("PK-PNT", 41.4705, -8.3275, 42, "PG-PNT-01", agora)), List.of(), agora);
        assertEquals(1, pc.parques.size());
        assertFalse(pc.parques.get(0).estimado);
        Combinacoes c = new FiltroCarreiras(par).combinar(pc, List.of(g51()), agora);
        assertEquals(1, c.combinacoes.size());
        Saida s = new MotorRecomendacao(par).recomendar(ate5(c), agora);
        assertEquals(Topicos.PROPOSTAS, s.topico());
        Proposta p = (Proposta) s.valor();
        assertEquals("PK-PNT", p.proposta.idParque);
        assertFalse(p.estimada);
        assertEquals(agora.plus(Duration.ofMinutes(30)), p.validaAte);
    }

    @Test
    void cenarioC2LeituraAntigaDaPropostaEstimada() {
        Instant antiga = agora.minus(Duration.ofSeconds(220));
        ParquesCandidatos pc = new FiltroParques(par).filtrar(pedido(),
                List.of(parque("PK-PNT", 41.4705, -8.3275, 31, "PG-PNT-01", antiga)), List.of(), agora);
        assertTrue(pc.parques.get(0).estimado);
        assertEquals(220, pc.parques.get(0).idadeLeituraSeg);
        Proposta p = (Proposta) new MotorRecomendacao(par)
                .recomendar(ate5(new FiltroCarreiras(par).combinar(pc, List.of(g51()), agora)), agora).valor();
        assertTrue(p.estimada);
        assertNotNull(p.motivoEstimativa);
    }

    @Test
    void parqueBloqueadoPorEventoExcluido() {
        Bloqueio b = new Bloqueio();
        b.idEvento = "EV-1";
        b.parquesAfetados = List.of("PK-PNT");
        b.inicio = agora;
        b.fim = agora.plus(Duration.ofHours(5));
        b.efeito = "bloquear";
        ParquesCandidatos pc = new FiltroParques(par).filtrar(pedido(),
                List.of(parque("PK-PNT", 41.4705, -8.3275, 42, "PG-PNT-01", agora)), List.of(b), agora);
        assertTrue(pc.parques.isEmpty());
    }

    @Test
    void semProponaElegivelSegueParaF7QueRelaxaCriterios() {
        Combinacoes c = new FiltroCarreiras(par).combinar(new FiltroParques(par).filtrar(pedido(),
                List.of(parque("PK-PNT", 41.4705, -8.3275, 42, "PG-PNT-01", agora)), List.of(), agora), List.of(g51()), agora);
        c.combinacoes.forEach(k -> {
            k.tempoCarroAteParqueMin = 8;
            k.tempoPeAteDestinoMin = 30; // muito longe a pé → acima do máximo
        });
        Saida s = new MotorRecomendacao(par).recomendar(c, agora);
        assertEquals(Topicos.SEM_PROPOSTA, s.topico());
        Saida alt = new ControloAlternativas(par).alternativa((SemProposta) s.valor(), agora);
        assertEquals(Topicos.PROPOSTAS, alt.topico());
        assertTrue(((Proposta) alt.valor()).alternativa);
    }

    @Test
    void semCombinacoesDaErroSemProposta() {
        SemProposta s = new SemProposta();
        s.idPedido = "PED-X";
        assertEquals(Topicos.ERRO, new ControloAlternativas(par).alternativa(s, agora).topico());
    }

    @SuppressWarnings("unused")
    private static Combinacao vazia() {
        return new Combinacao();
    }
}

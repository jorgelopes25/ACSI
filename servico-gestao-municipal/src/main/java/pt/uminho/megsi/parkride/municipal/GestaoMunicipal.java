package pt.uminho.megsi.parkride.municipal;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import pt.uminho.megsi.parkride.contratos.Coordenadas;
import pt.uminho.megsi.parkride.contratos.Envelope;
import pt.uminho.megsi.parkride.contratos.Json;
import pt.uminho.megsi.parkride.contratos.Produtores;
import pt.uminho.megsi.parkride.contratos.Topicos;
import pt.uminho.megsi.parkride.contratos.pipes.Pedido;
import pt.uminho.megsi.parkride.contratos.tabelas.Bloqueio;
import pt.uminho.megsi.parkride.contratos.tabelas.Parque;
import pt.uminho.megsi.parkride.contratos.tabelas.Zona;
import pt.uminho.megsi.parkride.contratos.util.Geo;
import pt.uminho.megsi.parkride.contratos.util.TabelaLocal;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * UC5 (zonas) e UC6 (eventos), por mensagens: o Portal Municipal envia comandos pelo Gateway
 * de eventos e recebe a confirmação por push (DA6). As alterações são publicadas nas tabelas
 * «zonas» e «bloqueios» (DA3), e quebram assim o ciclo P3 ↔ P6.
 */
@Component
public class GestaoMunicipal {
    private static final Logger log = LoggerFactory.getLogger(GestaoMunicipal.class);

    private final MunicipalRepositorio repo;
    private final KafkaTemplate<String, String> kafka;
    private final TabelaLocal<Parque> ocupacao;

    public GestaoMunicipal(MunicipalRepositorio repo, KafkaTemplate<String, String> kafka, TabelaLocal<Parque> ocupacao) {
        this.repo = repo;
        this.kafka = kafka;
        this.ocupacao = ocupacao;
    }

    /** No arranque, publica o estado atual (idempotente: os tópicos são compactados). */
    @EventListener(ApplicationReadyEvent.class)
    public void publicarTabelas() {
        repo.zonas().forEach(z -> kafka.send(Topicos.ZONAS, z.idZona, Json.escrever(z)));
        repo.eventos().forEach(e -> kafka.send(Topicos.BLOQUEIOS, e.idEvento, Json.escrever(e)));
        log.info("Tabelas «zonas» e «bloqueios» publicadas");
    }

    @KafkaListener(topics = Topicos.COMANDOS_MUNICIPAIS, groupId = "servico-gestao-municipal")
    public void comando(String json) {
        Envelope c = Envelope.ler(json);
        JsonNode d = c.dados();
        log.info("comandos-municipais {}", c.tipo());
        try {
            switch (c.tipo()) {
                case "listarMunicipal" -> estado();
                case "criarZona", "editarZona" -> guardarZona(c.tipo(), d);
                case "eliminarZona" -> eliminarZona(d.path("idZona").asText());
                case "criarEvento", "editarEvento" -> guardarEvento(c.tipo(), d);
                case "eliminarEvento" -> eliminarEvento(d.path("idEvento").asText());
                default -> resposta(c.tipo(), false, "Comando desconhecido.", null);
            }
        } catch (IllegalArgumentException ex) {
            resposta(c.tipo(), false, ex.getMessage(), null);
        }
    }

    private void guardarZona(String tipo, JsonNode d) {
        Zona z = Json.converter(d, Zona.class);
        if ("criarZona".equals(tipo) || z.idZona == null || z.idZona.isBlank())
            z.idZona = "ZN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        if (z.nome == null || z.nome.isBlank() || z.municipio == null || z.municipio.isBlank())
            throw new IllegalArgumentException("Indique o nome e o município da zona.");
        if (z.limites == null || z.limites.size() < 3 || z.limites.stream().anyMatch(p -> p == null || p.size() != 2))
            throw new IllegalArgumentException("Polígono inválido: são precisos pelo menos 3 pontos [lat, lon].");
        String idZona = z.idZona;
        List<String> sobrepostas = repo.zonas().stream().filter(o -> !o.idZona.equals(idZona))
                .filter(o -> sobrepoe(o.limites, z.limites)).map(o -> o.nome).toList();
        if (!sobrepostas.isEmpty() && !d.path("confirmar").asBoolean(false)) {
            resposta(tipo, false, "A zona sobrepõe-se a " + sobrepostas + ". Confirme para gravar.", Map.of("pedeConfirmacao", true));
            return;
        }
        z.atualizadoEm = Instant.now();
        repo.guardarZona(z);
        kafka.send(Topicos.ZONAS, z.idZona, Json.escrever(z));
        resposta(tipo, true, "Zona «" + z.nome + "» gravada.", null);
        estado();
    }

    private void eliminarZona(String id) {
        int ativos = repo.pedidosAtivosNaZona(id);
        if (ativos > 0) throw new IllegalArgumentException("Existem " + ativos + " pedidos ativos com destino nesta zona.");
        repo.eliminarZona(id);
        kafka.send(Topicos.ZONAS, id, null); // tombstone
        resposta("eliminarZona", true, "Zona eliminada.", null);
        estado();
    }

    private void guardarEvento(String tipo, JsonNode d) {
        Bloqueio e = Json.converter(d, Bloqueio.class);
        if ("criarEvento".equals(tipo) || e.idEvento == null || e.idEvento.isBlank())
            e.idEvento = "EV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        if (e.nome == null || e.nome.isBlank()) throw new IllegalArgumentException("Indique o nome do evento.");
        if (e.inicio == null || e.fim == null || !e.fim.isAfter(e.inicio))
            throw new IllegalArgumentException("A data de fim tem de ser posterior à de início.");
        if (e.parquesAfetados == null || e.parquesAfetados.isEmpty()) throw new IllegalArgumentException("Escolha os parques afetados.");
        if (e.efeito == null) e.efeito = "bloquear";
        List<Map<String, Object>> afetados = repo.pedidosAfetados(e);
        if (!afetados.isEmpty() && !d.path("confirmar").asBoolean(false)) {
            resposta(tipo, false, "O evento bloqueia o parque de " + afetados.size() + " pedido(s) aceite(s). Confirme para gravar e notificar.",
                    Map.of("pedeConfirmacao", true, "pedidosAfetados", afetados.size()));
            return;
        }
        e.atualizadoEm = Instant.now();
        repo.guardarEvento(e);
        kafka.send(Topicos.BLOQUEIOS, e.idEvento, Json.escrever(e)); // RN03
        notificarAfetados(e, afetados);
        resposta(tipo, true, "Evento «" + e.nome + "» gravado" + (afetados.isEmpty() ? "." : "; " + afetados.size() + " pedido(s) notificados."), null);
        estado();
    }

    /** {O6.5.c} UC6.5: republica cada pedido afetado no pipe «pedido» e notifica o Requerente. */
    private void notificarAfetados(Bloqueio e, List<Map<String, Object>> afetados) {
        for (Map<String, Object> r : afetados) {
            String id = (String) r.get("id_pedido");
            Pedido p = new Pedido();
            p.idPedido = id;
            p.idRequerente = (String) r.get("id_requerente");
            if (r.get("origem_lat") != null)
                p.origem = new Coordenadas((Double) r.get("origem_lat"), (Double) r.get("origem_lon"));
            p.destino = (String) r.get("destino");
            p.ocupantes = (Integer) r.get("ocupantes");
            p.horaChegadaPrevista = ((Timestamp) r.get("hora_chegada")).toInstant();
            p.origemPedido = "recalculo";
            p.prosseguirForaZona = true;
            kafka.send(Topicos.NOTIFICACOES, id, Envelope.de("pedidoAfetadoPorEvento", id, Produtores.O6_5_C,
                    Map.of("evento", e.nome, "parque", r.get("nome_parque"), "inicio", e.inicio.toString(), "fim", e.fim.toString(),
                            "mensagem", "O parque do seu pedido fica bloqueado pelo evento «" + e.nome + "». A calcular uma alternativa…")).json());
            if (p.origem != null) kafka.send(Topicos.PEDIDO, id, Json.escrever(p));
        }
    }

    private void eliminarEvento(String id) {
        repo.eliminarEvento(id);
        kafka.send(Topicos.BLOQUEIOS, id, null); // tombstone
        resposta("eliminarEvento", true, "Evento eliminado; os parques voltam ao normal para novos pedidos.", null);
        estado();
    }

    private void estado() {
        Map<String, Object> d = new HashMap<>();
        d.put("canal", "municipal");
        d.put("zonas", repo.zonas());
        d.put("eventos", repo.eventos());
        List<Parque> parques = new ArrayList<>(ocupacao.todos());
        parques.sort(Comparator.comparing(p -> p.idParque));
        d.put("parques", parques);
        municipal("estadoMunicipal", d);
    }

    private void resposta(String operacao, boolean ok, String mensagem, Map<String, Object> extra) {
        Map<String, Object> d = new HashMap<>();
        d.put("canal", "municipal");
        d.put("operacao", operacao);
        d.put("ok", ok);
        d.put("mensagem", mensagem);
        if (extra != null) d.putAll(extra);
        municipal("operacaoMunicipal", d);
    }

    private void municipal(String tipo, Map<String, Object> d) {
        kafka.send(Topicos.NOTIFICACOES, "municipal", Envelope.de(tipo, null, Produtores.P6, d).json());
    }

    /** Aproximação: algum vértice de um polígono dentro do outro. */
    static boolean sobrepoe(List<List<Double>> a, List<List<Double>> b) {
        if (a == null || b == null) return false;
        return a.stream().anyMatch(p -> Geo.dentroDoPoligono(new Coordenadas(p.get(0), p.get(1)), b))
                || b.stream().anyMatch(p -> Geo.dentroDoPoligono(new Coordenadas(p.get(0), p.get(1)), a));
    }
}

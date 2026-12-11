package pt.uminho.megsi.parkride.gateway;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import pt.uminho.megsi.parkride.contratos.Coordenadas;
import pt.uminho.megsi.parkride.contratos.Envelope;
import pt.uminho.megsi.parkride.contratos.Json;
import pt.uminho.megsi.parkride.contratos.Produtores;
import pt.uminho.megsi.parkride.contratos.Topicos;
import pt.uminho.megsi.parkride.contratos.pipes.Pedido;
import pt.uminho.megsi.parkride.contratos.tabelas.Zona;
import pt.uminho.megsi.parkride.contratos.util.TabelaLocal;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.Year;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Protocolo da fronteira: {"acao": "...", "idPedido": "...", "dados": {...}}.
 * Cada ação é publicada num tópico; o Gateway não espera resposta (DA1).
 */
@Component
public class GatewayHandler extends TextWebSocketHandler {
    private static final Logger log = LoggerFactory.getLogger(GatewayHandler.class);
    private static final Set<String> COMANDOS_PEDIDO = Set.of("aceitar", "editar", "eliminar", "consultar", "localizacao");
    private static final Set<String> COMANDOS_COMPRA = Set.of("comprarTitulos", "confirmarPagamento", "lerQR", "cancelarCompra");
    private static final Set<String> COMANDOS_MUNICIPAIS = Set.of("listarMunicipal", "criarZona", "editarZona", "eliminarZona",
            "criarEvento", "editarEvento", "eliminarEvento");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final Sessoes sessoes;
    private final KafkaTemplate<String, String> kafka;
    private final String tokenMunicipal;
    /** Tabela «zonas» materializada no Gateway (DA9), só para desenhar as zonas no mapa da App. */
    private final TabelaLocal<Zona> zonas;

    public GatewayHandler(Sessoes sessoes, KafkaTemplate<String, String> kafka,
                          @Value("${parkride.gateway.token-municipal}") String tokenMunicipal,
                          @Value("${spring.kafka.bootstrap-servers}") String bootstrap) {
        this.sessoes = sessoes;
        this.kafka = kafka;
        this.tokenMunicipal = tokenMunicipal;
        this.zonas = new TabelaLocal<>(bootstrap, Topicos.ZONAS, Zona.class);
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession s) {
        sessoes.registar(s);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession s, CloseStatus status) {
        sessoes.remover(s);
    }

    @Override
    protected void handleTextMessage(WebSocketSession raw, TextMessage msg) {
        WebSocketSession s = sessoes.decorada(raw);
        JsonNode m;
        try {
            m = Json.arvore(msg.getPayload());
        } catch (IllegalArgumentException e) {
            responder(s, "erroGateway", null, Map.of("motivo", "JSON inválido"));
            return;
        }
        String acao = m.path("acao").asText();
        String idPedido = m.hasNonNull("idPedido") ? m.get("idPedido").asText() : null;
        JsonNode dados = m.path("dados");
        if (idPedido != null) sessoes.subscrever(s, idPedido);

        if ("subscrever".equals(acao)) {
            dados.path("idsPedido").forEach(n -> sessoes.subscrever(s, n.asText()));
            responder(s, "subscrito", null, Map.of());
        } else if ("entrarMunicipal".equals(acao)) {
            boolean ok = tokenMunicipal.equals(dados.path("token").asText()); // RNF13
            if (ok) sessoes.tornarMunicipal(s);
            responder(s, "entradaMunicipal", null, Map.of("ok", ok));
        } else if ("sairMunicipal".equals(acao)) {
            sessoes.deixarMunicipal(s); // a ligação continua aberta, mas perde o perfil municipal
            responder(s, "saidaMunicipal", null, Map.of());
        } else if ("listarZonas".equals(acao)) {
            // leitura pública: só o nome e os limites, para o Requerente ver onde o Park&Ride se aplica
            List<Map<String, Object>> lista = zonas.todos().stream().map(z -> {
                Map<String, Object> o = new LinkedHashMap<>();
                o.put("nome", z.nome);
                o.put("municipio", z.municipio);
                o.put("limites", z.limites);
                return o;
            }).toList();
            responder(s, "zonas", null, Map.of("zonas", lista));
        } else if ("criarPedido".equals(acao)) {
            criarPedido(s, dados);
        } else if (COMANDOS_PEDIDO.contains(acao) && idPedido != null) {
            String produtor = "localizacao".equals(acao) ? Produtores.O1_4_I : Produtores.O1_1_I;
            publicar(Topicos.COMANDOS_PEDIDO, idPedido, Envelope.de(acao, idPedido, produtor, dados));
        } else if (COMANDOS_COMPRA.contains(acao) && idPedido != null) {
            String produtor = "lerQR".equals(acao) ? Produtores.O4_2_I : Produtores.O3_1_I;
            publicar(Topicos.COMANDOS_COMPRA, idPedido, Envelope.de(acao, idPedido, produtor, dados));
        } else if (COMANDOS_MUNICIPAIS.contains(acao)) {
            if (!sessoes.municipal(s)) { // RNF13
                responder(s, "operacaoMunicipal", null, Map.of("ok", false, "mensagem", "Acesso reservado ao perfil municipal."));
                return;
            }
            String chave = dados.hasNonNull("idZona") ? dados.get("idZona").asText()
                    : dados.hasNonNull("idEvento") ? dados.get("idEvento").asText() : "municipal";
            publicar(Topicos.COMANDOS_MUNICIPAIS, chave, Envelope.de(acao, null, Produtores.O5_1_I, dados));
        } else {
            responder(s, "erroGateway", idPedido, Map.of("motivo", "Ação desconhecida: " + acao));
        }
    }

    /** Pipe «pedido» (mensagem 2 do C1): o idPedido é atribuído na fronteira e propaga-se por todo o pipeline (DA2). */
    private void criarPedido(WebSocketSession s, JsonNode d) {
        Pedido p = new Pedido();
        p.idPedido = "PED-" + Year.now().getValue() + "-" + String.format("%06d", RANDOM.nextInt(1_000_000));
        p.idRequerente = d.path("idRequerente").asText(null);
        if (d.has("origem") && d.get("origem").has("lat"))
            p.origem = new Coordenadas(d.get("origem").get("lat").asDouble(), d.get("origem").get("lon").asDouble());
        p.destino = d.path("destino").asText(null);
        // destino marcado no mapa: as coordenadas vêm do cliente e o F2 não precisa de geocodificar
        if (d.has("destinoCoordenadas") && d.get("destinoCoordenadas").has("lat"))
            p.destinoCoordenadas = new Coordenadas(d.get("destinoCoordenadas").get("lat").asDouble(),
                    d.get("destinoCoordenadas").get("lon").asDouble());
        p.ocupantes = d.hasNonNull("ocupantes") ? d.get("ocupantes").asInt() : null;
        if (d.hasNonNull("horaChegadaPrevista")) p.horaChegadaPrevista = Instant.parse(d.get("horaChegadaPrevista").asText());
        p.dataHoraPedido = Instant.now();
        p.origemPedido = "novo";
        p.prosseguirForaZona = d.path("prosseguirForaZona").asBoolean(false);
        sessoes.subscrever(s, p.idPedido);
        kafka.send(Topicos.PEDIDO, p.idPedido, Json.escrever(p));
        responder(s, "pedidoSubmetido", p.idPedido, Map.of("estado", "a calcular"));
    }

    private void publicar(String topico, String chave, Envelope e) {
        log.info("{} → {} ({})", e.tipo(), topico, chave);
        kafka.send(topico, chave, e.json());
    }

    private void responder(WebSocketSession s, String tipo, String idPedido, Map<String, Object> dados) {
        ObjectNode o = Json.objeto();
        o.put("tipo", tipo);
        if (idPedido != null) o.put("idPedido", idPedido);
        o.set("dados", Json.MAPPER.valueToTree(dados));
        sessoes.enviar(s, o.toString());
    }
}

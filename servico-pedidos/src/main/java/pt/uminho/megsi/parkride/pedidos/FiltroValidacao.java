package pt.uminho.megsi.parkride.pedidos;

import org.apache.kafka.streams.processor.api.FixedKeyProcessor;
import org.apache.kafka.streams.processor.api.FixedKeyProcessorContext;
import org.apache.kafka.streams.processor.api.FixedKeyRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import pt.uminho.megsi.parkride.contratos.Envelope;
import pt.uminho.megsi.parkride.contratos.Produtores;
import pt.uminho.megsi.parkride.contratos.Topicos;
import pt.uminho.megsi.parkride.contratos.pipes.Erro;
import pt.uminho.megsi.parkride.contratos.pipes.Pedido;
import pt.uminho.megsi.parkride.contratos.streams.Saida;
import pt.uminho.megsi.parkride.contratos.util.Geo;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * F1 – Validar pedido ({O1.1.c}): «pedido» → «pedido validado»; inválido → «erro» (DA5).
 * Valida ocupantes (RN01), campos obrigatórios e município de destino, regista o pedido em
 * {O1.1.d} como Submetido e confirma a receção por push antes do cálculo (RNF01).
 */
public class FiltroValidacao implements FixedKeyProcessor<String, Pedido, Saida> {
    private static final Logger log = LoggerFactory.getLogger(FiltroValidacao.class);
    private static final List<String> MUNICIPIOS = List.of("Guimarães", "Braga", "Barcelos",
            "Vila Nova de Famalicão", "Viana do Castelo");

    private final PedidosRepositorio repo;
    private FixedKeyProcessorContext<String, Saida> ctx;

    public FiltroValidacao(PedidosRepositorio repo) {
        this.repo = repo;
    }

    @Override
    public void init(FixedKeyProcessorContext<String, Saida> ctx) {
        this.ctx = ctx;
    }

    @Override
    public void process(FixedKeyRecord<String, Pedido> r) {
        Pedido p = r.value();
        if (p == null) return;
        if (p.origemPedido == null) p.origemPedido = "novo";
        String erro = validar(p);
        if (erro != null) {
            log.info("F1 {}: inválido ({})", p.idPedido, erro);
            ctx.forward(r.withValue(new Saida(Topicos.ERRO, Erro.de(p.idPedido, "F1", erro, mensagem(erro)))));
            return;
        }
        p.municipio = MUNICIPIOS.stream().filter(m -> Geo.normalizar(p.destino).contains(Geo.normalizar(m)))
                .findFirst().orElse(null);
        p.validadoEm = Instant.now();
        if ("novo".equals(p.origemPedido)) {
            repo.registarNovo(p, Estados.SUBMETIDO);
            ctx.forward(r.withValue(new Saida(Topicos.NOTIFICACOES,
                    Envelope.de("pedidoRecebido", p.idPedido, Produtores.O1_1_C, Map.of("estado", Estados.SUBMETIDO)))));
        } else if ("edicao".equals(p.origemPedido)) {
            ctx.forward(r.withValue(new Saida(Topicos.NOTIFICACOES,
                    Envelope.de("edicaoRecebida", p.idPedido, Produtores.O1_2_C, Map.of("estado", Estados.ACEITE)))));
        }
        ctx.forward(r.withValue(new Saida(Topicos.PEDIDO_VALIDADO, p)));
    }

    private String validar(Pedido p) {
        if (p.idPedido == null || p.idPedido.isBlank()) return "PEDIDO_INVALIDO";
        if (p.ocupantes == null || p.ocupantes < 1 || p.ocupantes > 9) return "OCUPANTES_INVALIDOS";
        if (p.destino == null || p.destino.isBlank()) return "DESTINO_EM_FALTA";
        if (p.origem == null) return "ORIGEM_EM_FALTA";
        if (p.horaChegadaPrevista == null) p.horaChegadaPrevista = Instant.now().plus(Duration.ofMinutes(45));
        if (p.horaChegadaPrevista.isBefore(Instant.now().minus(Duration.ofMinutes(5)))) return "HORA_INVALIDA";
        return null;
    }

    static String mensagem(String codigo) {
        return switch (codigo) {
            case "OCUPANTES_INVALIDOS" -> "O número de ocupantes deve estar entre 1 e 9, incluindo o condutor (RN01).";
            case "DESTINO_EM_FALTA" -> "Indique o destino.";
            case "ORIGEM_EM_FALTA" -> "Indique a origem ou autorize o acesso à localização.";
            case "HORA_INVALIDA" -> "A hora prevista de chegada já passou.";
            default -> "Pedido inválido.";
        };
    }
}

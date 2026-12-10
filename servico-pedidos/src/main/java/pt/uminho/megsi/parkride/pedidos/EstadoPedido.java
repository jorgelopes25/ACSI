package pt.uminho.megsi.parkride.pedidos;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import pt.uminho.megsi.parkride.contratos.Envelope;
import pt.uminho.megsi.parkride.contratos.Json;
import pt.uminho.megsi.parkride.contratos.Topicos;
import pt.uminho.megsi.parkride.contratos.pipes.Erro;
import pt.uminho.megsi.parkride.contratos.pipes.Proposta;

/**
 * Mantém o estado do pedido em {O1.1.d} a partir das mensagens dos outros componentes.
 * É assim que se quebra o ciclo P3 ↔ P5 (secção 10.11.2.2): a compra publica em
 * «eventos-compra» e o Serviço de Pedidos regista o estado, sem chamadas entre serviços.
 */
@Component
public class EstadoPedido {
    private final PedidosRepositorio repo;

    public EstadoPedido(PedidosRepositorio repo) {
        this.repo = repo;
    }

    @KafkaListener(topics = Topicos.EVENTOS_COMPRA, groupId = "servico-pedidos-eventos")
    public void eventoCompra(String json) {
        Envelope e = Envelope.ler(json);
        switch (e.tipo()) {
            case "presencaConfirmada" -> repo.registarPresenca(e.idPedido(), e.texto("metodo"));
            case "codigoAssociado" -> repo.registarCodigo(e.idPedido(), e.texto("codigo"));
            case "titulosEmitidos" -> {
                JsonNode ids = e.dados().path("idsTitulos");
                repo.encerrar(e.idPedido(), Estados.CONCLUIDO, ids.isMissingNode() ? null : ids.toString());
            }
            case "pagamentoConfirmado" -> repo.registarPagamento(e.idPedido(), true);
            case "compraAnulada" -> {
                repo.registarPagamento(e.idPedido(), false);
                repo.definirEstado(e.idPedido(), Estados.COMPRA_ANULADA);
            }
            default -> { }
        }
    }

    @KafkaListener(topics = Topicos.PROPOSTAS, groupId = "servico-pedidos-propostas")
    public void proposta(String json) {
        Proposta p = Json.ler(json, Proposta.class);
        repo.guardarUltimaProposta(p.idPedido, json);
        repo.definirEstadoSe(p.idPedido, Estados.PROPOSTA_APRESENTADA, Estados.SUBMETIDO, Estados.SEM_PROPOSTA);
    }

    @KafkaListener(topics = Topicos.ERRO, groupId = "servico-pedidos-erros")
    public void erro(String json) {
        Erro e = Json.ler(json, Erro.class);
        repo.registarErro(e.idPedido, e.codigoErro);
        repo.definirEstadoSe(e.idPedido, Estados.SEM_PROPOSTA, Estados.SUBMETIDO);
    }
}

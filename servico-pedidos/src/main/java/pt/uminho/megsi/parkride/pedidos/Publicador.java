package pt.uminho.megsi.parkride.pedidos;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import pt.uminho.megsi.parkride.contratos.Envelope;
import pt.uminho.megsi.parkride.contratos.Json;
import pt.uminho.megsi.parkride.contratos.Topicos;

@Component
public class Publicador {
    private final KafkaTemplate<String, String> kafka;

    public Publicador(KafkaTemplate<String, String> kafka) {
        this.kafka = kafka;
    }

    public void notificar(String tipo, String idPedido, String produtor, Object dados) {
        enviar(Topicos.NOTIFICACOES, Envelope.de(tipo, idPedido, produtor, dados));
    }

    public void enviar(String topico, Envelope e) {
        kafka.send(topico, e.idPedido(), e.json());
    }

    public void pipe(String topico, String chave, Object valor) {
        kafka.send(topico, chave, Json.escrever(valor));
    }
}

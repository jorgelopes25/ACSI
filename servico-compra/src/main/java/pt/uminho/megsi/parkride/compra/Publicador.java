package pt.uminho.megsi.parkride.compra;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import pt.uminho.megsi.parkride.contratos.Envelope;
import pt.uminho.megsi.parkride.contratos.Topicos;

@Component
public class Publicador {
    private final KafkaTemplate<String, String> kafka;

    public Publicador(KafkaTemplate<String, String> kafka) {
        this.kafka = kafka;
    }

    public void enviar(String topico, String tipo, String idPedido, String produtor, Object dados) {
        Envelope e = Envelope.de(tipo, idPedido, produtor, dados);
        kafka.send(topico, idPedido, e.json());
    }

    public void notificar(String tipo, String idPedido, String produtor, Object dados) {
        enviar(Topicos.NOTIFICACOES, tipo, idPedido, produtor, dados);
    }
}

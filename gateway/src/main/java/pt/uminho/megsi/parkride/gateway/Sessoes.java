package pt.uminho.megsi.parkride.gateway;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Sessões ligadas a esta réplica: idPedido → sessões, e sessões com perfil municipal. */
@Component
public class Sessoes {
    private static final Logger log = LoggerFactory.getLogger(Sessoes.class);

    private final Map<String, WebSocketSession> porId = new ConcurrentHashMap<>();
    private final Map<String, Set<String>> porPedido = new ConcurrentHashMap<>();
    private final Set<String> municipais = ConcurrentHashMap.newKeySet();

    public WebSocketSession registar(WebSocketSession s) {
        WebSocketSession d = new ConcurrentWebSocketSessionDecorator(s, 5_000, 512 * 1024);
        porId.put(s.getId(), d);
        return d;
    }

    public void remover(WebSocketSession s) {
        porId.remove(s.getId());
        municipais.remove(s.getId());
        porPedido.values().forEach(ids -> ids.remove(s.getId()));
    }

    public void subscrever(WebSocketSession s, String idPedido) {
        porPedido.computeIfAbsent(idPedido, k -> ConcurrentHashMap.newKeySet()).add(s.getId());
    }

    public void tornarMunicipal(WebSocketSession s) {
        municipais.add(s.getId());
    }

    public void deixarMunicipal(WebSocketSession s) {
        municipais.remove(s.getId());
    }

    public boolean municipal(WebSocketSession s) {
        return municipais.contains(s.getId());
    }

    public void enviarPedido(String idPedido, String json) {
        Set<String> ids = porPedido.get(idPedido);
        if (ids != null) ids.forEach(id -> enviar(porId.get(id), json));
    }

    public void enviarMunicipais(String json) {
        municipais.forEach(id -> enviar(porId.get(id), json));
    }

    public void enviar(WebSocketSession s, String json) {
        if (s == null || !s.isOpen()) return;
        try {
            s.sendMessage(new TextMessage(json));
        } catch (IOException | IllegalStateException e) {
            log.debug("Falha a enviar para {}: {}", s.getId(), e.getMessage());
        }
    }

    public WebSocketSession decorada(WebSocketSession s) {
        return porId.getOrDefault(s.getId(), s);
    }
}

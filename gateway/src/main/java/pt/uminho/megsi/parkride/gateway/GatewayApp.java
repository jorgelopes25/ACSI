package pt.uminho.megsi.parkride.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Gateway de eventos (DA6): componente de infraestrutura, sem objetos do 4SRS e sem regras de
 * negócio. Recebe os comandos da App PWA e do Portal Municipal por WebSocket, publica-os no
 * canal de mensagens e entrega por push as respostas e notificações.
 */
@SpringBootApplication
public class GatewayApp {
    public static void main(String[] args) {
        SpringApplication.run(GatewayApp.class, args);
    }
}

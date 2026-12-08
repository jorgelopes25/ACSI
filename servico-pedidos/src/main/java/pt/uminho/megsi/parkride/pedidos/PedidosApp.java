package pt.uminho.megsi.parkride.pedidos;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.EnableKafkaStreams;
import pt.uminho.megsi.parkride.googlemaps.GoogleMapsCliente;

import java.time.Duration;

/** Serviço de Pedidos (P3): F1 {O1.1.c}, F2 {O1.4.c}, {O1.2.c}, {O1.3.c} e {O1.1.d} Pedidos. */
@SpringBootApplication
@EnableKafkaStreams
public class PedidosApp {
    public static void main(String[] args) {
        SpringApplication.run(PedidosApp.class, args);
    }

    /** Biblioteca cliente do Conector Google Maps (limitação assumida na DA4 e DA11). */
    @Bean
    GoogleMapsCliente googleMapsCliente(@Value("${parkride.google-maps.url}") String url,
                                        @Value("${parkride.google-maps.tempo-maximo-ms:2000}") long tempoMaximoMs) {
        return new GoogleMapsCliente(url, Duration.ofMillis(tempoMaximoMs));
    }
}

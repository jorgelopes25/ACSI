package pt.uminho.megsi.parkride.integracao;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import pt.uminho.megsi.parkride.googlemaps.GoogleMapsCliente;

import java.time.Duration;

/** Servidor de Integração (P2): Conector MAP {O2.1.i}, Conector Google Maps {O2.3.i} (F5) e Conector Bilhética {O3.3.i}. */
@SpringBootApplication
public class IntegracaoApp {
    public static void main(String[] args) {
        SpringApplication.run(IntegracaoApp.class, args);
    }

    @Bean
    GoogleMapsCliente googleMapsCliente(Parametros p) {
        return new GoogleMapsCliente(p.googleMapsUrl(), Duration.ofMillis(p.tempoMaximoGoogleMs()));
    }
}

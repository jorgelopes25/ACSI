package pt.uminho.megsi.parkride.simuladores;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Simuladores dos três sistemas externos (nós externos da Figura 23). Os parques, carreiras
 * e paragens são inventados; os locais são reais (Guimarães e Braga).
 */
@SpringBootApplication
public class SimuladoresApp {
    public static void main(String[] args) {
        SpringApplication.run(SimuladoresApp.class, args);
    }
}

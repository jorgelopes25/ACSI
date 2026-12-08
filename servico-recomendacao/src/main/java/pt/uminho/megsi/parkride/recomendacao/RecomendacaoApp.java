package pt.uminho.megsi.parkride.recomendacao;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.kafka.annotation.EnableKafkaStreams;

/** Pipeline de Recomendação (P4): F3 {O2.1.c}, F4 {O2.2.c}, F6 {O2.3.c}, F7 {O2.4.c} e data sink {O2.3.d}. */
@SpringBootApplication
@EnableKafkaStreams
public class RecomendacaoApp {
    public static void main(String[] args) {
        SpringApplication.run(RecomendacaoApp.class, args);
    }
}

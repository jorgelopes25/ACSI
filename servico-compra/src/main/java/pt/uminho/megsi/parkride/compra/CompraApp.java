package pt.uminho.megsi.parkride.compra;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import pt.uminho.megsi.parkride.contratos.Topicos;
import pt.uminho.megsi.parkride.contratos.tabelas.Parque;
import pt.uminho.megsi.parkride.contratos.util.TabelaLocal;

/**
 * Serviço de Compra e Presença (P5): {O3.1.c}–{O3.4.c}, {O3.3.d}, {O4.1.c}, {O4.2.c}, {O4.2.d}.
 * A compra é uma saga por mensagens com compensação (RNF07, RNF08).
 */
@SpringBootApplication
public class CompraApp {
    public static void main(String[] args) {
        SpringApplication.run(CompraApp.class, args);
    }

    /** Tabela «ocupação» materializada localmente (DA9): posição dos parques para o raio D. */
    @Bean(destroyMethod = "close")
    TabelaLocal<Parque> ocupacao(@Value("${spring.kafka.bootstrap-servers}") String bootstrap) {
        return new TabelaLocal<>(bootstrap, Topicos.OCUPACAO, Parque.class);
    }
}

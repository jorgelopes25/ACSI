package pt.uminho.megsi.parkride.municipal;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import pt.uminho.megsi.parkride.contratos.Topicos;
import pt.uminho.megsi.parkride.contratos.tabelas.Parque;
import pt.uminho.megsi.parkride.contratos.util.TabelaLocal;

/** Serviço de Gestão Municipal e Notificações (P6): {O5.1.c}–{O5.4.c}, {O6.1.c}–{O6.5.c}, {O5.1.d}, {O6.1.d}. */
@SpringBootApplication
public class MunicipalApp {
    public static void main(String[] args) {
        SpringApplication.run(MunicipalApp.class, args);
    }

    /** Lista de parques para o portal (tabela «ocupação» materializada, DA9). */
    @Bean(destroyMethod = "close")
    TabelaLocal<Parque> ocupacao(@Value("${spring.kafka.bootstrap-servers}") String bootstrap) {
        return new TabelaLocal<>(bootstrap, Topicos.OCUPACAO, Parque.class);
    }
}

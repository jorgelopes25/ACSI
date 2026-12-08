package pt.uminho.megsi.parkride.recomendacao;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {O2.4.d} Parâmetros de configuração: só de leitura, carregados no arranque e alterados
 * fora do sistema (DA12). Alterar um valor obriga a reiniciar as instâncias.
 */
@ConfigurationProperties(prefix = "parkride.parametros")
public record Parametros(
        double raioNormalKm,
        double raioAlargadoKm,
        int tempoMaximoMin,
        int atrasoT2Min,
        int validadePropostaMin,
        int idadeMaximaDadosSeg,
        int numeroAlternativas,
        double distanciaMaximaParagemDestinoKm) {

    public static Parametros omissao() {
        return new Parametros(6, 10, 45, 15, 30, 60, 3, 1.5);
    }
}

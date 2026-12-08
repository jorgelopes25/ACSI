package pt.uminho.megsi.parkride.integracao;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Parâmetros só de leitura, carregados no arranque (DA12). */
@Component
public class Parametros {
    @Value("${parkride.map.url}") private String mapUrl;
    @Value("${parkride.map.periodo-ms:30000}") private long periodoMapMs;
    @Value("${parkride.map.tempo-maximo-ms:3000}") private long tempoMaximoMapMs;
    @Value("${parkride.google-maps.url}") private String googleMapsUrl;
    @Value("${parkride.google-maps.tempo-maximo-ms:2000}") private long tempoMaximoGoogleMs;
    @Value("${parkride.bilhetica.url}") private String bilheticaUrl;
    @Value("${parkride.bilhetica.tempo-maximo-ms:3000}") private long tempoMaximoBilheticaMs;
    @Value("${parkride.bilhetica.tentativas:3}") private int tentativasBilhetica;

    public String mapUrl() { return mapUrl; }
    public long periodoMapMs() { return periodoMapMs; }
    public long tempoMaximoMapMs() { return tempoMaximoMapMs; }
    public String googleMapsUrl() { return googleMapsUrl; }
    public long tempoMaximoGoogleMs() { return tempoMaximoGoogleMs; }
    public String bilheticaUrl() { return bilheticaUrl; }
    public long tempoMaximoBilheticaMs() { return tempoMaximoBilheticaMs; }
    public int tentativasBilhetica() { return tentativasBilhetica; }
}

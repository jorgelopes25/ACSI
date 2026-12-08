package pt.uminho.megsi.parkride.contratos.pipes;

import pt.uminho.megsi.parkride.contratos.Coordenadas;

import java.time.Instant;

/** Elemento dos pipes «combinações» e «combinações com tempos» (o F5 acrescenta os tempos). */
public class Combinacao {
    public String idParque;
    public String nomeParque;
    public Coordenadas posicaoParque;
    public Integer vagasLivres;
    public String carreira;
    public String paragemEmbarque;
    public String paragemSaida;
    public Coordenadas posicaoParagemSaida;
    public Instant proximaPartida;
    public Integer duracaoViagemMin;
    public Boolean partidaPrevista;
    public Boolean estimado;
    public Boolean dentroRaioNormal;

    // + F5
    public Integer tempoCarroAteParqueMin;
    public Integer tempoPeAteDestinoMin;
    public Boolean temposEstimadosPorDistancia;

    // calculado pelo F6/F7 (não publicado nas combinações)
    public Integer tempoTotalMin;
}
